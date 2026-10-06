import Foundation
import Observation

/// One forehead, 5 seconds, one try. A trimmed-down port of the single-player loop:
/// same timer, hints, answers and feedback, but no lives, streaks or ads.
@Observable
final class DailyGameViewModel {
    enum Phase { case loading, playing, resolving, result }

    private(set) var phase: Phase = .loading
    private(set) var puzzle: DailyPuzzle?
    private(set) var round: Round?
    private(set) var timeLeft: Int = DailyChallengeService.roundSeconds
    private(set) var elapsed: Int = 0
    private(set) var selectedOption: String?
    private(set) var confettiTrigger: Int = 0
    private(set) var result: DailyResult?
    private(set) var revealedPortrait: Portrait?
    var flash: AnswerFlash?

    private var timerTask: Task<Void, Never>?
    private var pendingTasks: [Task<Void, Never>] = []
    private var questionStart: Date = .distantPast

    var totalTime: Int { DailyChallengeService.roundSeconds }
    var isUrgent: Bool { phase == .playing && timeLeft <= 2 && timeLeft > 0 }
    var showVignette: Bool { phase == .playing && timeLeft <= 2 }
    var mood: BackgroundMood { isUrgent ? .urgent : .normal }
    var revealedHints: Int { [1, 2, 3, 4].filter { elapsed >= $0 }.count }

    func start() {
        guard round == nil else { return }
        SoundEngine.shared.warmUp()
        let task = Task { [weak self] in
            guard let puzzle = DailyChallengeService.shared.makePuzzle() else { return }
            guard let self, !Task.isCancelled else { return }
            self.puzzle = puzzle
            let portrait = await PortraitService.shared.portrait(for: puzzle.celebrity)
            guard !Task.isCancelled else { return }
            self.round = Round(
                celebrity: puzzle.celebrity,
                look: puzzle.look,
                hints: puzzle.hints,
                options: puzzle.options,
                portrait: portrait
            )
            // The try is burned the moment the round starts, so quitting or
            // closing the app mid-round can never bank a retry.
            DailyChallengeService.shared.beginAttempt(for: puzzle)
            self.questionStart = .now
            self.phase = .playing
            self.startTimer()
        }
        pendingTasks.append(task)
    }

    func stop() {
        timerTask?.cancel()
        timerTask = nil
        pendingTasks.forEach { $0.cancel() }
        pendingTasks.removeAll()
    }

    /// Leaving mid-round: the burned try resolves as a miss.
    func abandon() {
        guard phase != .result, let puzzle else { return }
        stop()
        DailyChallengeService.shared.record(puzzle: puzzle, correct: false, points: 0, seconds: 0)
    }

    func answer(_ option: String) {
        guard phase == .playing, let puzzle else { return }
        timerTask?.cancel()
        phase = .resolving
        selectedOption = option
        let target = puzzle.celebrity.name
        let isCorrect = option.lowercased() == target.lowercased()
        let seconds = (Date().timeIntervalSince(questionStart) * 10).rounded() / 10

        if isCorrect {
            let points = max(1, Int(((1 - seconds / Double(totalTime)) * 100).rounded(.up)))
            SoundEngine.shared.correct()
            Haptics.success()
            confettiTrigger += 1
            flash = AnswerFlash(kind: .correct, name: target, points: points)
            finish(puzzle: puzzle, correct: true, points: points, seconds: seconds)
        } else {
            SoundEngine.shared.wrong()
            Haptics.error()
            flash = AnswerFlash(kind: .wrong, name: target, points: 0)
            finish(puzzle: puzzle, correct: false, points: 0, seconds: seconds)
        }
    }

    private func timedOut() {
        timerTask?.cancel()
        guard phase == .playing, let puzzle else { return }
        phase = .resolving
        SoundEngine.shared.wrong()
        Haptics.error()
        flash = AnswerFlash(kind: .timeout, name: puzzle.celebrity.name, points: 0)
        finish(puzzle: puzzle, correct: false, points: 0, seconds: Double(totalTime))
    }

    private func finish(puzzle: DailyPuzzle, correct: Bool, points: Int, seconds: Double) {
        schedule(after: 1.1) { [weak self] in
            guard let self else { return }
            self.flash = nil
            DailyChallengeService.shared.record(puzzle: puzzle, correct: correct, points: points, seconds: seconds)
            self.result = DailyChallengeService.shared.todayResult
            self.loadRevealedPortrait(for: puzzle.celebrity)
            self.phase = .result
        }
    }

    /// Full (unmasked) portrait for the result reveal.
    private func loadRevealedPortrait(for celebrity: Celebrity) {
        Task { [weak self] in
            let portrait = await PortraitService.shared.portrait(for: celebrity)
            guard let self, let portrait else { return }
            self.revealedPortrait = Portrait(image: portrait.image, visibleFraction: 1.0)
        }
    }

    private func startTimer() {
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
        elapsed += 1
        if timeLeft > 0 {
            SoundEngine.shared.tick(urgency: 1 - Double(timeLeft) / Double(totalTime))
            Haptics.tick(heavy: timeLeft == 1)
        } else {
            timedOut()
        }
    }

    private func schedule(after seconds: Double, _ action: @escaping @MainActor () -> Void) {
        let task = Task {
            try? await Task.sleep(for: .seconds(seconds))
            guard !Task.isCancelled else { return }
            action()
        }
        pendingTasks.append(task)
    }
}
