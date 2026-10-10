package com.rork.foreheadz.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rork.foreheadz.model.AnswerFlash
import com.rork.foreheadz.model.BackgroundMood
import com.rork.foreheadz.model.FlashKind
import com.rork.foreheadz.model.GameMode
import com.rork.foreheadz.model.Round
import com.rork.foreheadz.model.ScoreEntry
import com.rork.foreheadz.model.StreakMilestone
import com.rork.foreheadz.services.AdsService
import com.rork.foreheadz.services.CoinEconomy
import com.rork.foreheadz.services.CoinService
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.RoundProvider
import com.rork.foreheadz.services.ScoreStore
import com.rork.foreheadz.services.SoundEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

enum class SoloPhase { Loading, Playing, Resolving, ContinueOffer, GameOver }

data class SoloUiState(
    val phase: SoloPhase = SoloPhase.Loading,
    val round: Round? = null,
    val roundNumber: Int = 0,
    val score: Int = 0,
    val streak: Int = 0,
    val bestStreak: Int = 0,
    val lives: Int = 3,
    val timeLeft: Int = 0,
    val elapsed: Int = 0,
    val correctCount: Int = 0,
    val isNewHighScore: Boolean = false,
    val flash: AnswerFlash? = null,
    val milestone: StreakMilestone? = null,
    val showHighScoreBanner: Boolean = false,
    val confettiTrigger: Int = 0,
    val selectedOption: String? = null,
    val offerSecondsLeft: Int = 0,
    val isWatchingAd: Boolean = false,
    /** Coins earned this game, shown with a count-up on the game-over screen. */
    val coinsEarned: Int = 0,
    /** Round number the +3s boost was used in — once per round. */
    val timeBoostRound: Int = 0,
)

/** Single-player rules, a straight port of the iOS game. */
class SoloGameViewModel(val mode: GameMode, val playerName: String) : ViewModel() {
    companion object {
        /** Seconds the extra-life offer stays up before auto-declining. */
        const val OFFER_DURATION = 10
        /** Seconds added in Beat the Clock when the reward is earned. */
        const val BONUS_SECONDS = 15
    }

    private val _state = MutableStateFlow(SoloUiState(timeLeft = mode.roundTime))
    val state: StateFlow<SoloUiState> = _state.asStateFlow()

    private var previousHighScore = ScoreStore.highScore.value
    private var timerJob: Job? = null
    private var offerJob: Job? = null
    private val pending = mutableListOf<Job>()

    val totalTime: Int get() = mode.roundTime

    init {
        RoundProvider.beginSession()
        loadNext()
    }

    fun revealedHints(s: SoloUiState): Int = when (mode) {
        GameMode.BeatTheClock -> 4
        GameMode.Gauntlet -> 0
        GameMode.Infinite -> listOf(2, 4, 6, 8).count { s.elapsed >= it }
    }

    fun isUrgent(s: SoloUiState): Boolean = s.phase == SoloPhase.Playing && s.timeLeft <= mode.urgentThreshold && s.timeLeft > 0
    fun showVignette(s: SoloUiState): Boolean =
        s.phase == SoloPhase.Playing && s.timeLeft <= (if (mode == GameMode.BeatTheClock) 10 else 5)
    fun mood(s: SoloUiState): BackgroundMood = BackgroundMood.from(isUrgent(s), s.streak)

    fun restart() {
        stop()
        previousHighScore = ScoreStore.highScore.value
        _state.value = SoloUiState(timeLeft = mode.roundTime, confettiTrigger = _state.value.confettiTrigger)
        RoundProvider.beginSession()
        loadNext()
    }

    fun stop() {
        timerJob?.cancel()
        timerJob = null
        offerJob?.cancel()
        offerJob = null
        pending.forEach { it.cancel() }
        pending.clear()
    }

    fun canBuyTime(s: SoloUiState): Boolean =
        s.phase == SoloPhase.Playing && s.timeBoostRound != s.roundNumber
            && CoinService.canAfford(CoinEconomy.TIME_BOOST_COST)

    fun dismissMilestone() = _state.update { it.copy(milestone = null) }
    fun dismissHighScoreBanner() = _state.update { it.copy(showHighScoreBanner = false) }

    private fun loadNext() {
        _state.update { it.copy(phase = SoloPhase.Loading, selectedOption = null) }
        track(viewModelScope.launch {
            val next = RoundProvider.next()
            if (next == null) {
                finish()
                return@launch
            }
            _state.update {
                it.copy(
                    round = next,
                    roundNumber = it.roundNumber + 1,
                    elapsed = 0,
                    timeLeft = if (mode != GameMode.BeatTheClock) mode.roundTime else it.timeLeft,
                    phase = SoloPhase.Playing,
                )
            }
            startTimer()
        })
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                if (_state.value.phase != SoloPhase.Playing) return@launch
                tick()
            }
        }
    }

    private fun tick() {
        val left = max(0, _state.value.timeLeft - 1)
        _state.update { it.copy(timeLeft = left, elapsed = it.elapsed + 1) }
        if (left > 0) {
            SoundEngine.tick(1 - left.toDouble() / mode.roundTime)
            if (left <= mode.hapticThreshold) Haptics.tick(left == 1)
        } else {
            timedOut()
        }
    }

    private fun timedOut() {
        timerJob?.cancel()
        val s = _state.value
        val round = s.round ?: return
        SoundEngine.wrong()
        Haptics.error()
        val flash = AnswerFlash(FlashKind.Timeout, round.celebrity.name, 0)
        if (mode == GameMode.BeatTheClock) {
            _state.update { it.copy(phase = SoloPhase.Resolving, streak = 0, flash = flash) }
            outOfLivesAfter(1300)
            return
        }
        val lives = s.lives - 1
        _state.update { it.copy(phase = SoloPhase.Resolving, streak = 0, flash = flash, lives = lives) }
        if (lives <= 0) outOfLivesAfter(1300) else advanceAfter(1300)
    }

    fun answer(option: String) {
        val s = _state.value
        val round = s.round
        if (s.phase != SoloPhase.Playing || round == null) return
        timerJob?.cancel()
        val target = round.celebrity.name

        if (option.equals(target, ignoreCase = true)) {
            val timeBonus = if (mode == GameMode.BeatTheClock) 50 else ceil(s.timeLeft.toDouble() / mode.roundTime * 100).toInt()
            val streakBonus = s.streak * 10
            val newStreak = s.streak + 1
            val milestoneBonus = StreakMilestone.BONUSES[newStreak] ?: 0
            val points = timeBonus + streakBonus + milestoneBonus
            val score = s.score + points
            val coinGain = CoinEconomy.PER_CORRECT + (CoinEconomy.MILESTONE_COINS[newStreak] ?: 0)
            if (coinGain > 0) {
                CoinService.earn(coinGain)
            }
            _state.update {
                it.copy(
                    phase = SoloPhase.Resolving,
                    selectedOption = option,
                    score = score,
                    streak = newStreak,
                    bestStreak = max(it.bestStreak, newStreak),
                    correctCount = it.correctCount + 1,
                    coinsEarned = it.coinsEarned + coinGain,
                    timeLeft = if (mode == GameMode.BeatTheClock) min(it.timeLeft + 3, 99) else it.timeLeft,
                    confettiTrigger = it.confettiTrigger + 1,
                    flash = AnswerFlash(FlashKind.Correct, target, points),
                )
            }
            SoundEngine.correct()
            Haptics.success()
            if (milestoneBonus > 0) {
                schedule(900) {
                    _state.update { it.copy(milestone = StreakMilestone(newStreak, milestoneBonus)) }
                    SoundEngine.milestone()
                    Haptics.thump()
                }
            }
            checkHighScore(score, milestoneBonus > 0)
            advanceAfter(900)
        } else {
            SoundEngine.wrong()
            Haptics.error()
            val flash = AnswerFlash(FlashKind.Wrong, target, -10)
            _state.update {
                it.copy(
                    phase = SoloPhase.Resolving,
                    selectedOption = option,
                    score = max(0, it.score - 10),
                    streak = 0,
                    flash = flash,
                )
            }
            if (mode == GameMode.BeatTheClock) {
                val left = max(0, s.timeLeft - 5)
                _state.update { it.copy(timeLeft = left) }
                if (left <= 0) {
                    outOfLivesAfter(1300)
                    return
                }
            } else {
                val lives = s.lives - 1
                _state.update { it.copy(lives = lives) }
                if (lives <= 0) {
                    outOfLivesAfter(1300)
                    return
                }
            }
            advanceAfter(1200)
        }
    }

    private fun checkHighScore(score: Int, hasMilestone: Boolean) {
        if (score <= ScoreStore.highScore.value) return
        ScoreStore.setHighScore(score)
        if (_state.value.isNewHighScore) return
        _state.update { it.copy(isNewHighScore = true) }
        if (previousHighScore > 0) {
            schedule(if (hasMilestone) 3200 else 1000) {
                _state.update { it.copy(showHighScoreBanner = true) }
                SoundEngine.highScore()
            }
        }
    }

    private fun advanceAfter(ms: Long) = schedule(ms) {
        _state.update { it.copy(flash = null) }
        val max = mode.maxRounds
        if (max != null && _state.value.roundNumber >= max) finish() else loadNext()
    }

    /** Out of lives (or time): offer a rewarded video — or coins — for one more life, else end. */
    private fun outOfLivesAfter(ms: Long) = schedule(ms) {
        _state.update { it.copy(flash = null) }
        AdsService.refreshDailyCount()
        val isLastRound = mode.maxRounds?.let { _state.value.roundNumber >= it } ?: false
        // Coins buy a life even after the free video lives are used up.
        val canContinue = AdsService.canOfferExtraLife || CoinService.canAfford(CoinEconomy.EXTRA_LIFE_COST)
        if (canContinue && !isLastRound) presentOffer() else finish()
    }

    private fun presentOffer() {
        _state.update { it.copy(offerSecondsLeft = OFFER_DURATION, phase = SoloPhase.ContinueOffer) }
        Haptics.warning()
        startOfferCountdown()
    }

    private fun startOfferCountdown() {
        offerJob?.cancel()
        offerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                val s = _state.value
                if (s.phase != SoloPhase.ContinueOffer || s.isWatchingAd) return@launch
                val left = s.offerSecondsLeft - 1
                _state.update { it.copy(offerSecondsLeft = left) }
                if (left <= 0) {
                    declineExtraLife()
                    return@launch
                }
                Haptics.tick(left <= 3)
            }
        }
    }

    /** Plays the rewarded video; on success the player continues with 1 life (or +15s). */
    fun acceptExtraLife() {
        val s = _state.value
        if (s.phase != SoloPhase.ContinueOffer || s.isWatchingAd) return
        Haptics.thump()
        _state.update { it.copy(isWatchingAd = true) }
        offerJob?.cancel()
        AdsService.showRewardedForExtraLife { earned ->
            _state.update { it.copy(isWatchingAd = false) }
            if (_state.value.phase != SoloPhase.ContinueOffer) return@showRewardedForExtraLife
            when {
                earned -> {
                    _state.update {
                        if (mode == GameMode.BeatTheClock) it.copy(timeLeft = BONUS_SECONDS) else it.copy(lives = 1)
                    }
                    SoundEngine.milestone()
                    Haptics.success()
                    loadNext()
                }
                AdsService.canOfferExtraLife -> startOfferCountdown()
                else -> finish()
            }
        }
    }

    /** Buys +3 seconds with coins. Once per round, playable phases only. */
    fun buyTime() {
        val s = _state.value
        if (!canBuyTime(s)) return
        if (!CoinService.spend(CoinEconomy.TIME_BOOST_COST)) return
        _state.update {
            it.copy(timeBoostRound = it.roundNumber, timeLeft = it.timeLeft + CoinEconomy.TIME_BOOST_SECONDS)
        }
        SoundEngine.milestone()
        Haptics.success()
    }

    /** Buys the extra life with coins — works even when the free video lives are gone. */
    fun acceptExtraLifeWithCoins() {
        val s = _state.value
        if (s.phase != SoloPhase.ContinueOffer || s.isWatchingAd) return
        offerJob?.cancel()
        if (!CoinService.spend(CoinEconomy.EXTRA_LIFE_COST)) return
        _state.update {
            if (mode == GameMode.BeatTheClock) it.copy(timeLeft = BONUS_SECONDS) else it.copy(lives = 1)
        }
        SoundEngine.milestone()
        Haptics.success()
        loadNext()
    }

    fun declineExtraLife() {
        val s = _state.value
        if (s.phase != SoloPhase.ContinueOffer || s.isWatchingAd) return
        finish()
    }

    private fun finish() {
        stop()
        val s = _state.value
        val isNew = s.isNewHighScore || (s.score > 0 && s.score >= ScoreStore.highScore.value)
        _state.update { it.copy(phase = SoloPhase.GameOver, isNewHighScore = isNew, flash = null) }
        ScoreStore.record(
            ScoreEntry(
                playerName = playerName,
                score = s.score,
                correct = s.correctCount,
                mode = mode.raw,
                dateMillis = System.currentTimeMillis(),
            )
        )
        AdsService.registerGameOver()
    }

    private fun schedule(ms: Long, action: () -> Unit) {
        track(viewModelScope.launch {
            delay(ms)
            action()
        })
    }

    private fun track(job: Job) {
        pending.removeAll { it.isCompleted }
        pending.add(job)
    }

    override fun onCleared() {
        stop()
        super.onCleared()
    }
}
