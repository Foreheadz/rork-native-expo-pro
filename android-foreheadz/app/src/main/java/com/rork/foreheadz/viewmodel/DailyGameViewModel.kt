package com.rork.foreheadz.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rork.foreheadz.model.AnswerFlash
import com.rork.foreheadz.model.BackgroundMood
import com.rork.foreheadz.model.FlashKind
import com.rork.foreheadz.model.Portrait
import com.rork.foreheadz.model.Round
import com.rork.foreheadz.services.DailyChallengeService
import com.rork.foreheadz.services.DailyPuzzle
import com.rork.foreheadz.services.DailyResult
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.PortraitService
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
import kotlin.math.roundToInt

enum class DailyPhase { Loading, Playing, Resolving, Result }

data class DailyUiState(
    val phase: DailyPhase = DailyPhase.Loading,
    val puzzle: DailyPuzzle? = null,
    val round: Round? = null,
    val timeLeft: Int = DailyChallengeService.ROUND_SECONDS,
    val elapsed: Int = 0,
    val selectedOption: String? = null,
    val flash: AnswerFlash? = null,
    val confettiTrigger: Int = 0,
    val result: DailyResult? = null,
)

/** One forehead, 5 seconds, one try. Same loop as Single Player, no lives, streaks or ads. */
class DailyGameViewModel : ViewModel() {
    private val _state = MutableStateFlow(DailyUiState())
    val state: StateFlow<DailyUiState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var questionStartNanos = 0L
    private var revealedPortrait: Portrait? = null

    val totalTime: Int get() = DailyChallengeService.ROUND_SECONDS

    init {
        viewModelScope.launch {
            val puzzle = DailyChallengeService.makePuzzle() ?: return@launch
            val portrait = PortraitService.portrait(puzzle.celebrity)
            val round = Round(puzzle.celebrity, puzzle.look, puzzle.hints, puzzle.options, portrait)
            // The try is burned the moment the round starts, so quitting or closing
            // the app mid-round can never bank a retry.
            DailyChallengeService.beginAttempt(puzzle)
            questionStartNanos = System.nanoTime()
            _state.value = DailyUiState(phase = DailyPhase.Playing, puzzle = puzzle, round = round)
            startTimer()
        }
    }

    fun revealedHints(s: DailyUiState): Int = listOf(1, 2, 3, 4).count { s.elapsed >= it }
    fun isUrgent(s: DailyUiState): Boolean = s.phase == DailyPhase.Playing && s.timeLeft <= 2 && s.timeLeft > 0
    fun showVignette(s: DailyUiState): Boolean = s.phase == DailyPhase.Playing && s.timeLeft <= 2
    fun mood(s: DailyUiState): BackgroundMood = BackgroundMood.from(isUrgent(s), 0)
    fun revealedPortrait(): Portrait? = revealedPortrait

    fun stop() {
        timerJob?.cancel()
        timerJob = null
    }

    /** Leaving mid-round: the burned try resolves as a miss. */
    fun abandon() {
        val puzzle = _state.value.puzzle ?: return
        if (_state.value.phase == DailyPhase.Result) return
        stop()
        DailyChallengeService.record(puzzle, correct = false, points = 0, seconds = 0.0)
    }

    fun answer(option: String) {
        val s = _state.value
        val puzzle = s.puzzle ?: return
        if (s.phase != DailyPhase.Playing) return
        timerJob?.cancel()
        val target = puzzle.celebrity.name
        val seconds = ((System.nanoTime() - questionStartNanos) / 1e9 * 10).roundToInt() / 10.0

        if (option.equals(target, ignoreCase = true)) {
            val points = ceil((1 - seconds / totalTime) * 100).toInt().coerceIn(1, 100)
            SoundEngine.correct()
            Haptics.success()
            _state.update {
                it.copy(
                    phase = DailyPhase.Resolving,
                    selectedOption = option,
                    confettiTrigger = it.confettiTrigger + 1,
                    flash = AnswerFlash(FlashKind.Correct, target, points),
                )
            }
            finish(puzzle, correct = true, points = points, seconds = seconds)
        } else {
            SoundEngine.wrong()
            Haptics.error()
            _state.update {
                it.copy(
                    phase = DailyPhase.Resolving,
                    selectedOption = option,
                    flash = AnswerFlash(FlashKind.Wrong, target, 0),
                )
            }
            finish(puzzle, correct = false, points = 0, seconds = seconds)
        }
    }

    private fun finish(puzzle: DailyPuzzle, correct: Boolean, points: Int, seconds: Double) {
        viewModelScope.launch {
            delay(1100)
            DailyChallengeService.record(puzzle, correct, points, seconds)
            revealedPortrait = PortraitService.portrait(puzzle.celebrity)?.let { Portrait(it.image, 1.0, it.blurred) }
            _state.update {
                it.copy(
                    phase = DailyPhase.Result,
                    flash = null,
                    result = DailyChallengeService.state.value.todayResult,
                )
            }
        }
    }

    private fun startTimer() {
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                if (_state.value.phase != DailyPhase.Playing) return@launch
                tick()
            }
        }
    }

    private fun tick() {
        val left = max(0, _state.value.timeLeft - 1)
        _state.update { it.copy(timeLeft = left, elapsed = it.elapsed + 1) }
        if (left > 0) {
            SoundEngine.tick(1 - left.toDouble() / totalTime)
            Haptics.tick(left == 1)
        } else {
            timedOut()
        }
    }

    private fun timedOut() {
        timerJob?.cancel()
        val puzzle = _state.value.puzzle ?: return
        SoundEngine.wrong()
        Haptics.error()
        _state.update { it.copy(phase = DailyPhase.Resolving, flash = AnswerFlash(FlashKind.Timeout, puzzle.celebrity.name, 0)) }
        finish(puzzle, correct = false, points = 0, seconds = totalTime.toDouble())
    }

    override fun onCleared() {
        stop()
        super.onCleared()
    }
}
