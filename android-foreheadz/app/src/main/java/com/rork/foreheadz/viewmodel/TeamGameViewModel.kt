package com.rork.foreheadz.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rork.foreheadz.model.AnswerFlash
import com.rork.foreheadz.model.BackgroundMood
import com.rork.foreheadz.model.FlashKind
import com.rork.foreheadz.model.Round
import com.rork.foreheadz.model.StreakMilestone
import com.rork.foreheadz.model.TurnResult
import com.rork.foreheadz.services.AdsService
import com.rork.foreheadz.services.Haptics
import com.rork.foreheadz.services.RoundProvider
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

enum class TeamPhase { Preparing, Handoff, Playing, TurnResult, GameOver }

data class TeamUiState(
    val phase: TeamPhase = TeamPhase.Preparing,
    val activeTeam: Int = 0,
    val currentRound: Int = 1,
    val scores: List<Int> = listOf(0, 0),
    val timeLeft: Int = TeamGameViewModel.TURN_TIME,
    val elapsed: Int = 0,
    val round: Round? = null,
    val turnScore: Int = 0,
    val turnResults: List<TurnResult> = emptyList(),
    val streak: Int = 0,
    val confettiTrigger: Int = 0,
    val isAdvancing: Boolean = false,
    val flash: AnswerFlash? = null,
    val milestone: StreakMilestone? = null,
) {
    val revealedHints: Int get() = listOf(2, 4, 6, 8).count { elapsed >= it }
    val isUrgent: Boolean get() = phase == TeamPhase.Playing && timeLeft in 1..5
    val mood: BackgroundMood get() = BackgroundMood.from(isUrgent, streak)
    val winnerIndex: Int? get() = if (scores[0] == scores[1]) null else if (scores[0] > scores[1]) 0 else 1
}

/** Head-to-head: each team gets 30 seconds per round to guess as many foreheads as possible. */
class TeamGameViewModel(team1: String, team2: String, val totalRounds: Int) : ViewModel() {
    companion object {
        const val TURN_TIME = 30
    }

    val teams: List<String> = listOf(team1, team2)
    private val _state = MutableStateFlow(TeamUiState())
    val state: StateFlow<TeamUiState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private val pending = mutableListOf<Job>()

    init {
        RoundProvider.beginSession()
        RoundProvider.prefetch(4)
        _state.update { it.copy(phase = TeamPhase.Handoff) }
    }

    fun startTurn() {
        if (_state.value.phase != TeamPhase.Handoff) return
        _state.update {
            it.copy(turnScore = 0, turnResults = emptyList(), streak = 0, timeLeft = TURN_TIME, phase = TeamPhase.Playing, round = null)
        }
        Haptics.thump()
        SoundEngine.whoosh()
        startTimer()
        showNextCeleb()
    }

    private fun showNextCeleb() {
        _state.update { it.copy(isAdvancing = true) }
        track(viewModelScope.launch {
            val next = RoundProvider.next()
            if (_state.value.phase != TeamPhase.Playing) return@launch
            _state.update { it.copy(round = next ?: it.round, elapsed = 0, isAdvancing = false) }
        })
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                if (_state.value.phase != TeamPhase.Playing) return@launch
                tick()
            }
        }
    }

    private fun tick() {
        val left = max(0, _state.value.timeLeft - 1)
        _state.update { it.copy(timeLeft = left, elapsed = if (!it.isAdvancing) it.elapsed + 1 else it.elapsed) }
        if (left > 0) {
            SoundEngine.tick(1 - left.toDouble() / TURN_TIME)
            if (left <= 5) Haptics.tick(left == 1)
        } else {
            endTurn()
        }
    }

    fun answer(option: String) {
        val s = _state.value
        val round = s.round
        if (s.phase != TeamPhase.Playing || s.flash != null || s.isAdvancing || round == null) return
        val target = round.celebrity.name
        val isCorrect = option.equals(target, ignoreCase = true)
        val team = s.activeTeam
        val points: Int
        if (isCorrect) {
            val newStreak = s.streak + 1
            val bonus = StreakMilestone.BONUSES[newStreak] ?: 0
            points = max(10, ceil(s.timeLeft.toDouble() / TURN_TIME * 100).toInt()) + bonus
            _state.update { st ->
                st.copy(
                    scores = st.scores.mapIndexed { i, v -> if (i == team) v + points else v },
                    streak = newStreak,
                    confettiTrigger = st.confettiTrigger + 1,
                )
            }
            SoundEngine.correct()
            Haptics.success()
            if (bonus > 0) {
                schedule(350) {
                    _state.update { it.copy(milestone = StreakMilestone(newStreak, bonus)) }
                    SoundEngine.milestone()
                }
            }
        } else {
            points = -10
            _state.update { st ->
                st.copy(scores = st.scores.mapIndexed { i, v -> if (i == team) max(0, v - 10) else v }, streak = 0)
            }
            SoundEngine.wrong()
            Haptics.error()
        }
        _state.update {
            it.copy(
                turnScore = it.turnScore + points,
                turnResults = it.turnResults + TurnResult(target, isCorrect),
                flash = AnswerFlash(if (isCorrect) FlashKind.Correct else FlashKind.Wrong, target, round.portrait?.image, points),
                isAdvancing = true,
            )
        }
        schedule(if (isCorrect) 700 else 900) {
            _state.update { it.copy(flash = null) }
            if (_state.value.phase == TeamPhase.Playing) showNextCeleb()
        }
    }

    fun dismissMilestone() = _state.update { it.copy(milestone = null) }

    private fun endTurn() {
        timerJob?.cancel()
        _state.update { it.copy(flash = null, isAdvancing = false, phase = TeamPhase.TurnResult) }
        SoundEngine.highScore()
        Haptics.warning()
    }

    fun nextTurn() {
        val s = _state.value
        if (s.phase != TeamPhase.TurnResult) return
        when {
            s.activeTeam == 0 -> _state.update { it.copy(activeTeam = 1, phase = TeamPhase.Handoff) }
            s.currentRound >= totalRounds -> {
                _state.update { it.copy(phase = TeamPhase.GameOver) }
                Haptics.success()
                AdsService.registerGameOver()
            }
            else -> _state.update { it.copy(currentRound = it.currentRound + 1, activeTeam = 0, phase = TeamPhase.Handoff) }
        }
        RoundProvider.prefetch(4)
    }

    fun rematch() {
        stop()
        _state.value = TeamUiState(phase = TeamPhase.Handoff, confettiTrigger = _state.value.confettiTrigger)
        RoundProvider.beginSession()
    }

    fun stop() {
        timerJob?.cancel()
        timerJob = null
        pending.forEach { it.cancel() }
        pending.clear()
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
