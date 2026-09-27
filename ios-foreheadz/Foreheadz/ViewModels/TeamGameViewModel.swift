import Foundation
import Observation

/// Head-to-head rules ported from the web `TeamBattleGame.jsx`:
/// each team gets 30 seconds per round to guess as many foreheads as possible.
@Observable
final class TeamGameViewModel {
    enum Phase: Equatable { case preparing, handoff, playing, turnResult, gameOver }

    static let turnTime = 30

    let teams: [String]
    let totalRounds: Int

    private(set) var phase: Phase = .preparing
    private(set) var activeTeam: Int = 0
    private(set) var currentRound: Int = 1
    private(set) var scores: [Int] = [0, 0]
    private(set) var timeLeft: Int = TeamGameViewModel.turnTime
    private(set) var elapsed: Int = 0
    private(set) var round: Round?
    private(set) var turnScore: Int = 0
    private(set) var turnResults: [(name: String, correct: Bool)] = []
    private(set) var streak: Int = 0
    private(set) var confettiTrigger: Int = 0
    private(set) var isAdvancing: Bool = false

    var flash: AnswerFlash?
    var milestone: StreakMilestone?

    private var timerTask: Task<Void, Never>?
    private var pendingTasks: [Task<Void, Never>] = []

    init(team1: String, team2: String, rounds: Int) {
        teams = [team1, team2]
        totalRounds = rounds
    }

    var revealedHints: Int { [2, 4, 6, 8].filter { elapsed >= $0 }.count }
    var isUrgent: Bool { phase == .playing && timeLeft <= 5 && timeLeft > 0 }

    var mood: BackgroundMood {
        if isUrgent { return .urgent }
        if streak >= 7 { return .streak7 }
        if streak >= 5 { return .streak5 }
        if streak >= 3 { return .streak3 }
        return .normal
    }

    var winnerIndex: Int? {
        if scores[0] == scores[1] { return nil }
        return scores[0] > scores[1] ? 0 : 1
    }

    func prepare() {
        guard phase == .preparing else { return }
        SoundEngine.shared.warmUp()
        RoundProvider.shared.beginSession()
        RoundProvider.shared.prefetch(target: 4)
        phase = .handoff
    }

    func startTurn() {
        guard phase == .handoff else { return }
        turnScore = 0
        turnResults = []
        streak = 0
        timeLeft = Self.turnTime
        Haptics.thump()
        SoundEngine.shared.whoosh()
        phase = .playing
        startTimer()
        showNextCeleb()
    }

    private func showNextCeleb() {
        isAdvancing = true
        let task = Task { [weak self] in
            let next = await RoundProvider.shared.next()
            guard let self, !Task.isCancelled, self.phase == .playing else { return }
            self.round = next
            self.elapsed = 0
            self.isAdvancing = false
        }
        pendingTasks.append(task)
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
        if !isAdvancing { elapsed += 1 }
        if timeLeft > 0 {
            SoundEngine.shared.tick(urgency: 1 - Double(timeLeft) / Double(Self.turnTime))
            if timeLeft <= 5 { Haptics.tick(heavy: timeLeft == 1) }
        } else {
            endTurn()
        }
    }

    func answer(_ option: String) {
        guard phase == .playing, flash == nil, !isAdvancing, let round else { return }
        let target = round.celebrity.name
        let isCorrect = option.lowercased() == target.lowercased()
        let points: Int
        if isCorrect {
            let newStreak = streak + 1
            let bonus = StreakMilestone.bonuses[newStreak] ?? 0
            points = max(10, Int((Double(timeLeft) / Double(Self.turnTime) * 100).rounded(.up))) + bonus
            scores[activeTeam] += points
            streak = newStreak
            confettiTrigger += 1
            SoundEngine.shared.correct()
            Haptics.success()
            if bonus > 0 {
                schedule(after: 0.35) { [weak self] in
                    self?.milestone = StreakMilestone(streak: newStreak, bonus: bonus)
                    SoundEngine.shared.milestone()
                }
            }
        } else {
            points = -10
            scores[activeTeam] = max(0, scores[activeTeam] - 10)
            streak = 0
            SoundEngine.shared.wrong()
            Haptics.error()
        }
        turnScore += points
        turnResults.append((target, isCorrect))
        flash = AnswerFlash(kind: isCorrect ? .correct : .wrong, name: target, image: round.portrait?.image, points: points)
        isAdvancing = true
        schedule(after: isCorrect ? 0.7 : 0.9) { [weak self] in
            guard let self else { return }
            self.flash = nil
            if self.phase == .playing { self.showNextCeleb() }
        }
    }

    private func endTurn() {
        timerTask?.cancel()
        flash = nil
        isAdvancing = false
        SoundEngine.shared.highScore()
        Haptics.warning()
        phase = .turnResult
    }

    func nextTurn() {
        guard phase == .turnResult else { return }
        if activeTeam == 0 {
            activeTeam = 1
            phase = .handoff
        } else if currentRound >= totalRounds {
            phase = .gameOver
            Haptics.success()
        } else {
            currentRound += 1
            activeTeam = 0
            phase = .handoff
        }
        RoundProvider.shared.prefetch(target: 4)
    }

    func rematch() {
        stop()
        scores = [0, 0]
        currentRound = 1
        activeTeam = 0
        RoundProvider.shared.beginSession()
        phase = .handoff
    }

    func stop() {
        timerTask?.cancel()
        timerTask = nil
        pendingTasks.forEach { $0.cancel() }
        pendingTasks.removeAll()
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
