import Foundation
import Observation

/// One shared face, seven seconds, one attempt a day.
@Observable
final class DailyGameViewModel {
    enum Phase: Equatable { case loading, ready, countdown(Int), playing, resolving, result }

    static let roundSeconds = 7

    private(set) var phase: Phase = .loading
    private(set) var face: DailyFace?
    private(set) var round: Round?
    private(set) var timeLeft: Int = 7
    private(set) var selected: String?
    private(set) var result: DailyRecord?
    private(set) var confettiTrigger = 0
    private(set) var isUnavailable = false

    var flash: AnswerFlash?

    private var timerTask: Task<Void, Never>?
    private var startedAt: Date?

    // MARK: - Lifecycle

    /// Loads today's face and preloads the round. Days already played land straight on the result.
    func prepare() async {
        guard face == nil else { return }
        guard let today = await DailyChallengeService.shared.todaysFace() else {
            isUnavailable = true
            phase = .ready
            return
        }
        face = today
        // The round is built even for played days so the result can reveal the face.
        if let celebrity = DailyChallengeService.shared.celebrity(for: today) {
            let portrait = await PortraitService.shared.portrait(for: celebrity)
            let look = DailyRule.look(for: today.date, name: celebrity.name)
            round = Round(
                celebrity: celebrity,
                look: look,
                hints: [],
                options: Self.options(for: celebrity, roster: CelebrityCatalog.shared.celebrities),
                portrait: portrait
            )
        }
        if DailyStore.shared.hasPlayed(today.date) {
            result = DailyStore.shared.record(for: today.date)
            phase = .result
            return
        }
        isUnavailable = round == nil
        phase = .ready
    }

    /// Ready-screen retry: refreshes the roster and the face fetch.
    func retry() async {
        CelebrityCatalog.shared.refresh()
        face = nil
        round = nil
        isUnavailable = false
        phase = .loading
        await prepare()
    }

    /// Burns today's attempt and rolls the countdown into the round.
    func start() {
        guard phase == .ready, !isUnavailable, let face else { return }
        guard DailyStore.shared.consumeAttempt(dayKey: face.date) else {
            // Already spent in this session: show the outcome instead.
            result = DailyStore.shared.record(for: face.date)
            phase = .result
            return
        }
        SoundEngine.shared.warmUp()
        SoundEngine.shared.tick(urgency: 0.3)
        Haptics.tick(heavy: false)
        phase = .countdown(3)
        timerTask?.cancel()
        timerTask = Task { [weak self] in
            for count in [2, 1] {
                try? await Task.sleep(for: .seconds(0.8))
                guard let self, !Task.isCancelled, self.phase == .countdown(count + 1) else { return }
                self.phase = .countdown(count)
                SoundEngine.shared.tick(urgency: count == 1 ? 0.7 : 0.5)
                Haptics.tick(heavy: false)
            }
            try? await Task.sleep(for: .seconds(0.8))
            guard let self, !Task.isCancelled, self.phase == .countdown(1) else { return }
            self.beginPlay()
        }
    }

    func stop() {
        timerTask?.cancel()
        timerTask = nil
    }

    /// Leaving after Start still spends the day: an unanswered round records a zero.
    func abandonIfUnfinished() {
        switch phase {
        case .countdown, .playing, .resolving: break
        default: return
        }
        timerTask?.cancel()
        guard let face, DailyStore.shared.record(for: face.date) == nil else {
            phase = .result
            return
        }
        let record = DailyRecord(
            dayKey: face.date,
            day: face.day,
            faceName: face.name ?? "",
            score: 0,
            solved: false,
            reactionSeconds: Double(Self.roundSeconds),
            playedAt: .now
        )
        DailyStore.shared.record(record)
        result = record
        phase = .result
    }

    // MARK: - The round

    func answer(_ option: String) {
        guard phase == .playing, let round else { return }
        timerTask?.cancel()
        selected = option
        let reaction = startedAt.map { Date().timeIntervalSince($0) } ?? Double(Self.roundSeconds)
        let target = round.celebrity.name
        if option.caseInsensitiveCompare(target) == .orderedSame {
            let points = max(1, Int((Double(timeLeft) / Double(Self.roundSeconds) * 100).rounded(.up)))
            SoundEngine.shared.correct()
            Haptics.success()
            confettiTrigger += 1
            flash = AnswerFlash(kind: .correct, name: target, points: points)
            finish(solved: true, points: points, reaction: reaction)
        } else {
            SoundEngine.shared.wrong()
            Haptics.error()
            flash = AnswerFlash(kind: .wrong, name: target, points: 0)
            finish(solved: false, points: 0, reaction: reaction)
        }
    }

    private func beginPlay() {
        guard round != nil else { finishWithoutAnswer(); return }
        timeLeft = Self.roundSeconds
        selected = nil
        startedAt = .now
        phase = .playing
        SoundEngine.shared.tick(urgency: 0.2)
        timerTask?.cancel()
        timerTask = Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(1))
                guard let self, !Task.isCancelled, self.phase == .playing else { return }
                self.tick()
            }
        }
    }

    private func tick() {
        timeLeft = max(0, timeLeft - 1)
        if timeLeft > 0 {
            SoundEngine.shared.tick(urgency: 1 - Double(timeLeft) / Double(Self.roundSeconds))
            if timeLeft <= 3 { Haptics.tick(heavy: timeLeft == 1) }
        } else {
            timedOut()
        }
    }

    private func timedOut() {
        timerTask?.cancel()
        guard let round else { return }
        SoundEngine.shared.wrong()
        Haptics.error()
        flash = AnswerFlash(kind: .timeout, name: round.celebrity.name, points: 0)
        finish(solved: false, points: 0, reaction: Double(Self.roundSeconds))
    }

    private func finish(solved: Bool, points: Int, reaction: Double) {
        phase = .resolving
        guard let face else { return }
        let record = DailyRecord(
            dayKey: face.date,
            day: face.day,
            faceName: face.name ?? "",
            score: points,
            solved: solved,
            reactionSeconds: reaction,
            playedAt: .now
        )
        DailyStore.shared.record(record)
        timerTask?.cancel()
        timerTask = Task { [weak self] in
            try? await Task.sleep(for: .seconds(1.5))
            guard let self, !Task.isCancelled, self.phase == .resolving else { return }
            self.result = record
            self.flash = nil
            self.phase = .result
        }
    }

    private func finishWithoutAnswer() {
        guard let face else { return }
        let record = DailyRecord(
            dayKey: face.date,
            day: face.day,
            faceName: face.name ?? "",
            score: 0,
            solved: false,
            reactionSeconds: Double(Self.roundSeconds),
            playedAt: .now
        )
        DailyStore.shared.record(record)
        result = record
        phase = .result
    }

    // MARK: - Helpers

    /// Wrong options prefer same gender + category, then same gender, then anyone — same as solo.
    private static func options(for target: Celebrity, roster: [Celebrity]) -> [String] {
        let others = roster.filter { $0.name != target.name }
        let sameBoth = others.filter { $0.gender == target.gender && $0.category == target.category }.shuffled()
        let sameGender = others.filter { $0.gender == target.gender && $0.category != target.category }.shuffled()
        let rest = others.filter { $0.gender != target.gender }.shuffled()
        let wrong = (sameBoth + sameGender + rest).prefix(3).map(\.name)
        return ([target.name] + wrong).shuffled()
    }

    var shareText: String? {
        guard let result else { return nil }
        if result.solved {
            return "Foreheadz Daily #\(result.day) — got it in \(Self.reactionText(result.reactionSeconds)) (\(result.score) pts). Can you name today's face?"
        }
        return "Foreheadz Daily #\(result.day) — stumped me today. Think you can do better?"
    }

    static func reactionText(_ seconds: Double) -> String {
        String(format: "%.1fs", min(max(seconds, 0), 9.9))
    }

    static func nextFaceCountdownText(at date: Date = .now) -> String {
        let remaining = max(0, DailyRule.secondsUntilNextFace(at: date))
        let hours = Int(remaining) / 3600
        let minutes = (Int(remaining) % 3600) / 60
        return hours > 0 ? "\(hours)h \(minutes)m" : "\(minutes)m"
    }
}
