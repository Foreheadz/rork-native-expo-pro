import Foundation
import Observation

/// Single-player rules ported from the web `Game.jsx`.
@Observable
final class SoloGameViewModel {
    enum Phase: Equatable { case loading, playing, resolving, continueOffer, gameOver }

    /// Seconds the "watch a video for an extra life" offer stays up before auto-declining.
    static let offerDuration = 10
    /// Seconds added in Beat the Clock when the reward is earned.
    static let bonusSeconds = 15

    let mode: GameMode
    let playerName: String

    private(set) var phase: Phase = .loading
    private(set) var round: Round?
    private(set) var roundNumber: Int = 0
    private(set) var score: Int = 0
    private(set) var streak: Int = 0
    private(set) var bestStreak: Int = 0
    private(set) var lives: Int = 3
    private(set) var timeLeft: Int
    private(set) var elapsed: Int = 0
    private(set) var correctCount: Int = 0
    private(set) var isNewHighScore: Bool = false
    /// Coins earned this game, shown with a count-up on the game-over screen.
    private(set) var coinsEarned: Int = 0
    /// Round number the +3s boost was used in — once per round.
    private(set) var timeBoostRound: Int = 0

    var flash: AnswerFlash?
    var milestone: StreakMilestone?
    var showHighScoreBanner: Bool = false
    private(set) var confettiTrigger: Int = 0
    private(set) var selectedOption: String?
    private(set) var offerSecondsLeft: Int = 0
    private(set) var isWatchingAd: Bool = false
    private var offerTask: Task<Void, Never>?

    private var store: ScoreStore?
    private var previousHighScore: Int = 0
    private var timerTask: Task<Void, Never>?
    private var pendingTasks: [Task<Void, Never>] = []

    init(mode: GameMode, playerName: String) {
        self.mode = mode
        self.playerName = playerName
        self.timeLeft = mode.roundTime
    }

    var totalTime: Int { mode.roundTime }

    var revealedHints: Int {
        switch mode {
        case .beatTheClock: 4
        case .gauntlet: 0
        case .infinite: [2, 4, 6, 8].filter { elapsed >= $0 }.count
        }
    }

    /// True while a +3s coin boost is available for the current round.
    var canBuyTime: Bool {
        phase == .playing && timeBoostRound != roundNumber
            && CoinService.shared.canAfford(CoinEconomy.timeBoostCost)
    }

    var isUrgent: Bool { phase == .playing && timeLeft <= mode.urgentThreshold && timeLeft > 0 }
    var showVignette: Bool { phase == .playing && timeLeft <= (mode == .beatTheClock ? 10 : 5) }

    var mood: BackgroundMood {
        if isUrgent { return .urgent }
        if streak >= 7 { return .streak7 }
        if streak >= 5 { return .streak5 }
        if streak >= 3 { return .streak3 }
        return .normal
    }

    func start(store: ScoreStore) {
        guard self.store == nil else { return }
        self.store = store
        previousHighScore = store.highScore
        SoundEngine.shared.warmUp()
        RoundProvider.shared.beginSession()
        loadNext()
    }

    func restart() {
        stop()
        score = 0; streak = 0; bestStreak = 0; lives = 3; roundNumber = 0; correctCount = 0
        coinsEarned = 0; timeBoostRound = 0
        isNewHighScore = false
        timeLeft = mode.roundTime
        isWatchingAd = false
        flash = nil; milestone = nil; showHighScoreBanner = false
        previousHighScore = store?.highScore ?? 0
        RoundProvider.shared.beginSession()
        loadNext()
    }

    func stop() {
        timerTask?.cancel()
        timerTask = nil
        offerTask?.cancel()
        offerTask = nil
        pendingTasks.forEach { $0.cancel() }
        pendingTasks.removeAll()
    }

    private func loadNext() {
        phase = .loading
        selectedOption = nil
        let task = Task { [weak self] in
            let next = await RoundProvider.shared.next()
            guard let self, let next, !Task.isCancelled else { return }
            self.round = next
            self.roundNumber += 1
            self.elapsed = 0
            if self.mode != .beatTheClock { self.timeLeft = self.mode.roundTime }
            self.phase = .playing
            self.startTimer()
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
        elapsed += 1
        let urgency = 1 - Double(timeLeft) / Double(mode.roundTime)
        if timeLeft > 0 {
            SoundEngine.shared.tick(urgency: urgency)
            if timeLeft <= mode.hapticThreshold { Haptics.tick(heavy: timeLeft == 1) }
        } else {
            timedOut()
        }
    }

    private func timedOut() {
        timerTask?.cancel()
        guard let round else { return }
        phase = .resolving
        streak = 0
        SoundEngine.shared.wrong()
        Haptics.error()
        flash = AnswerFlash(kind: .timeout, name: round.celebrity.name, points: 0)

        if mode == .beatTheClock {
            outOfLivesAfter(1.3)
            return
        }
        lives -= 1
        if lives <= 0 { outOfLivesAfter(1.3) } else { advanceAfter(1.3) }
    }

    func answer(_ option: String) {
        guard phase == .playing, let round else { return }
        timerTask?.cancel()
        phase = .resolving
        selectedOption = option
        let target = round.celebrity.name
        let isCorrect = option.lowercased() == target.lowercased()

        if isCorrect {
            let timeBonus = mode == .beatTheClock ? 50 : Int((Double(timeLeft) / Double(mode.roundTime) * 100).rounded(.up))
            let streakBonus = streak * 10
            let newStreak = streak + 1
            let milestoneBonus = StreakMilestone.bonuses[newStreak] ?? 0
            let points = timeBonus + streakBonus + milestoneBonus
            score += points
            streak = newStreak
            bestStreak = max(bestStreak, newStreak)
            correctCount += 1
            let coinGain = CoinEconomy.perCorrect + (CoinEconomy.milestoneCoins[newStreak] ?? 0)
            if coinGain > 0 {
                CoinService.shared.earn(coinGain)
                coinsEarned += coinGain
            }
            if mode == .beatTheClock { timeLeft = min(timeLeft + 3, 99) }
            SoundEngine.shared.correct()
            Haptics.success()
            confettiTrigger += 1
            flash = AnswerFlash(kind: .correct, name: target, points: points)
            if milestoneBonus > 0 {
                schedule(after: 0.9) { [weak self] in
                    self?.milestone = StreakMilestone(streak: newStreak, bonus: milestoneBonus)
                    SoundEngine.shared.milestone()
                    Haptics.thump()
                }
            }
            checkHighScore()
            advanceAfter(0.9)
        } else {
            score = max(0, score - 10)
            streak = 0
            SoundEngine.shared.wrong()
            Haptics.error()
            flash = AnswerFlash(kind: .wrong, name: target, points: -10)
            if mode == .beatTheClock {
                timeLeft = max(0, timeLeft - 5)
                if timeLeft <= 0 { outOfLivesAfter(1.3); return }
            } else {
                lives -= 1
                if lives <= 0 { outOfLivesAfter(1.3); return }
            }
            advanceAfter(1.2)
        }
    }

    private func checkHighScore() {
        guard let store, score > store.highScore else { return }
        store.highScore = score
        if !isNewHighScore {
            isNewHighScore = true
            if previousHighScore > 0 {
                let delay = milestone == nil && StreakMilestone.bonuses[streak] == nil ? 1.0 : 3.2
                schedule(after: delay) { [weak self] in
                    self?.showHighScoreBanner = true
                    SoundEngine.shared.highScore()
                }
            }
        }
    }

    private func advanceAfter(_ seconds: Double) {
        schedule(after: seconds) { [weak self] in
            guard let self else { return }
            self.flash = nil
            if let max = self.mode.maxRounds, self.roundNumber >= max {
                self.finish()
            } else {
                self.loadNext()
            }
        }
    }

    /// Out of lives (or time): offer a rewarded video for one more life when available, else end the game.
    private func outOfLivesAfter(_ seconds: Double) {
        schedule(after: seconds) { [weak self] in
            guard let self else { return }
            self.flash = nil
            let ads = AdsService.shared
            ads.refreshDailyCount()
            let isLastRound = self.mode.maxRounds.map { self.roundNumber >= $0 } ?? false
            // Coins buy a life even after the free video lives are used up.
            let canContinue = ads.canOfferExtraLife || CoinService.shared.canAfford(CoinEconomy.extraLifeCost)
            if canContinue && !isLastRound {
                self.presentOffer()
            } else {
                self.finish()
            }
        }
    }

    private func presentOffer() {
        offerSecondsLeft = Self.offerDuration
        phase = .continueOffer
        startOfferCountdown()
    }

    private func startOfferCountdown() {
        offerTask?.cancel()
        offerTask = Task { [weak self] in
            while !Task.isCancelled {
                try? await Task.sleep(for: .seconds(1))
                guard let self, !Task.isCancelled, self.phase == .continueOffer, !self.isWatchingAd else { return }
                self.offerSecondsLeft -= 1
                if self.offerSecondsLeft <= 0 {
                    self.declineExtraLife()
                    return
                }
                Haptics.tick(heavy: self.offerSecondsLeft <= 3)
            }
        }
    }

    /// Plays the rewarded video; on success the player continues with 1 life (or +15s in Beat the Clock).
    func acceptExtraLife() {
        guard phase == .continueOffer, !isWatchingAd else { return }
        isWatchingAd = true
        offerTask?.cancel()
        AdsService.shared.showRewardedForExtraLife { [weak self] earned in
            guard let self else { return }
            self.isWatchingAd = false
            guard self.phase == .continueOffer else { return }
            if earned {
                if self.mode == .beatTheClock {
                    self.timeLeft = Self.bonusSeconds
                } else {
                    self.lives = 1
                }
                SoundEngine.shared.milestone()
                Haptics.success()
                self.loadNext()
            } else if AdsService.shared.canOfferExtraLife {
                // Closed the video early: keep the offer up so they can try again.
                self.startOfferCountdown()
            } else {
                self.finish()
            }
        }
    }

    /// Buys +3 seconds with coins. Once per round, playable phases only.
    func buyTime() {
        guard canBuyTime else { return }
        guard CoinService.shared.spend(CoinEconomy.timeBoostCost) else { return }
        timeBoostRound = roundNumber
        timeLeft += CoinEconomy.timeBoostSeconds
        SoundEngine.shared.milestone()
        Haptics.success()
    }

    /// Buys the extra life with coins — works even when the free video lives are gone.
    func acceptExtraLifeWithCoins() {
        guard phase == .continueOffer, !isWatchingAd else { return }
        offerTask?.cancel()
        guard CoinService.shared.spend(CoinEconomy.extraLifeCost) else { return }
        if mode == .beatTheClock {
            timeLeft = Self.bonusSeconds
        } else {
            lives = 1
        }
        SoundEngine.shared.milestone()
        Haptics.success()
        loadNext()
    }

    func declineExtraLife() {
        guard phase == .continueOffer, !isWatchingAd else { return }
        finish()
    }

    private func finish() {
        stop()
        phase = .gameOver
        if score > 0 { isNewHighScore = isNewHighScore || score >= (store?.highScore ?? 0) }
        store?.record(ScoreEntry(playerName: playerName, score: score, correct: correctCount, mode: mode, date: .now))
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
