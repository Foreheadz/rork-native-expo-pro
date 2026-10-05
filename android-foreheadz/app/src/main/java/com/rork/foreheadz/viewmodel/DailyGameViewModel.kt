package com.rork.foreheadz.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.rork.foreheadz.model.AnswerFlash
import com.rork.foreheadz.model.Celebrity
import com.rork.foreheadz.model.DailyFace
import com.rork.foreheadz.model.DailyRecord
import com.rork.foreheadz.model.FlashKind
import com.rork.foreheadz.model.Round
import com.rork.foreheadz.services.CelebrityCatalog
import com.rork.foreheadz.services.DailyRule
import com.rork.foreheadz.services.DailyService
import com.rork.foreheadz.services.DailyStore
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
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max

enum class DailyPhase { Loading, Ready, Countdown, Playing, Resolving, Result }

data class DailyUiState(
    val phase: DailyPhase = DailyPhase.Loading,
    val face: DailyFace? = null,
    val round: Round? = null,
    val timeLeft: Int = 7,
    val selectedOption: String? = null,
    val result: DailyRecord? = null,
    val confettiTrigger: Int = 0,
    val isUnavailable: Boolean = false,
    val flash: AnswerFlash? = null,
    val countdown: Int = 3,
)

/** One shared face, seven seconds, one attempt a day. */
class DailyGameViewModel : ViewModel() {
    companion object {
        const val ROUND_SECONDS = 7

        fun reactionText(seconds: Double): String =
            String.format(Locale.US, "%.1fs", seconds.coerceIn(0.0, 9.9))

        fun nextFaceCountdownText(): String {
            val remaining = DailyRule.secondsUntilNextFace().coerceAtLeast(0)
            val hours = (remaining / 3600).toInt()
            val minutes = (remaining % 3600 / 60).toInt()
            return if (hours > 0) "${hours}h ${minutes}m" else "${minutes}m"
        }
    }

    private val _state = MutableStateFlow(DailyUiState())
    val state: StateFlow<DailyUiState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var startedAt: Long = 0L

    /** Loads today's face and preloads the round. Days already played land straight on the result. */
    fun prepare() {
        if (_state.value.face != null) return
        _state.update { it.copy(phase = DailyPhase.Loading) }
        viewModelScope.launch {
            val today = DailyService.todaysFace()
            if (today == null) {
                _state.update { it.copy(isUnavailable = true, phase = DailyPhase.Ready) }
                return@launch
            }
            // The round is built even for played days so the result can reveal the face.
            val round = buildRound(today)
            val played = DailyStore.hasPlayed(today.date)
            _state.update {
                it.copy(
                    face = today,
                    round = round,
                    result = if (played) DailyStore.recordFor(today.date) else null,
                    isUnavailable = round == null && !played,
                    phase = if (played) DailyPhase.Result else DailyPhase.Ready,
                )
            }
        }
    }

    /** Ready-screen retry: refreshes the roster and the face fetch. */
    fun retry() {
        CelebrityCatalog.refresh()
        _state.update { it.copy(face = null, round = null, isUnavailable = false, phase = DailyPhase.Loading) }
        prepare()
    }

    private suspend fun buildRound(face: DailyFace): Round? {
        val celebrity = DailyService.celebrityFor(face) ?: return null
        val portrait = PortraitService.portrait(celebrity)
        val look = DailyRule.lookFor(face.date, celebrity.name)
        return Round(celebrity, look, emptyList(), optionsFor(celebrity, CelebrityCatalog.celebrities.value), portrait)
    }

    /** Burns today's attempt and rolls the countdown into the round. */
    fun start() {
        val s = _state.value
        val face = s.face
        if (s.phase != DailyPhase.Ready || s.isUnavailable || face == null) return
        if (!DailyStore.consumeAttempt(face.date)) {
            // Already spent in this session: show the outcome instead.
            _state.update { it.copy(result = DailyStore.recordFor(face.date), phase = DailyPhase.Result) }
            return
        }
        SoundEngine.tick(0.3)
        Haptics.tick(false)
        _state.update { it.copy(phase = DailyPhase.Countdown, countdown = 3) }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            for (count in listOf(2, 1)) {
                delay(800)
                if (_state.value.phase != DailyPhase.Countdown) return@launch
                _state.update { it.copy(countdown = count) }
                SoundEngine.tick(if (count == 1) 0.7 else 0.5)
                Haptics.tick(false)
            }
            delay(800)
            if (_state.value.phase != DailyPhase.Countdown) return@launch
            beginPlay()
        }
    }

    fun stop() {
        timerJob?.cancel()
        timerJob = null
    }

    /** Leaving after Start still spends the day: an unanswered round records a zero. */
    fun abandonIfUnfinished() {
        val s = _state.value
        if (s.phase != DailyPhase.Countdown && s.phase != DailyPhase.Playing && s.phase != DailyPhase.Resolving) return
        timerJob?.cancel()
        val face = s.face
        if (face == null || DailyStore.recordFor(face.date) != null) {
            _state.update { it.copy(phase = DailyPhase.Result) }
            return
        }
        val record = DailyRecord(face.date, face.day, face.name.orEmpty(), 0, false, ROUND_SECONDS.toDouble(), System.currentTimeMillis())
        DailyStore.record(record)
        _state.update { it.copy(result = record, phase = DailyPhase.Result) }
    }

    fun answer(option: String) {
        val s = _state.value
        val round = s.round
        if (s.phase != DailyPhase.Playing || round == null) return
        timerJob?.cancel()
        val reaction = if (startedAt > 0) (System.currentTimeMillis() - startedAt) / 1000.0 else ROUND_SECONDS.toDouble()
        val target = round.celebrity.name
        if (option.equals(target, ignoreCase = true)) {
            val points = max(1, ceil(s.timeLeft.toDouble() / ROUND_SECONDS * 100).toInt())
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
            finish(solved = true, points = points, reaction = reaction)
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
            finish(solved = false, points = 0, reaction = reaction)
        }
    }

    private fun beginPlay() {
        if (_state.value.round == null) {
            finishWithoutAnswer()
            return
        }
        startedAt = System.currentTimeMillis()
        _state.update { it.copy(timeLeft = ROUND_SECONDS, selectedOption = null, phase = DailyPhase.Playing) }
        SoundEngine.tick(0.2)
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000)
                if (_state.value.phase != DailyPhase.Playing) return@launch
                tick()
            }
        }
    }

    private fun tick() {
        val left = (_state.value.timeLeft - 1).coerceAtLeast(0)
        _state.update { it.copy(timeLeft = left) }
        if (left > 0) {
            SoundEngine.tick(1 - left.toDouble() / ROUND_SECONDS)
            if (left <= 3) Haptics.tick(left == 1)
        } else {
            timedOut()
        }
    }

    private fun timedOut() {
        timerJob?.cancel()
        val round = _state.value.round ?: return
        SoundEngine.wrong()
        Haptics.error()
        _state.update { it.copy(flash = AnswerFlash(FlashKind.Timeout, round.celebrity.name, 0)) }
        finish(solved = false, points = 0, reaction = ROUND_SECONDS.toDouble())
    }

    private fun finish(solved: Boolean, points: Int, reaction: Double) {
        val face = _state.value.face ?: return
        val record = DailyRecord(face.date, face.day, face.name.orEmpty(), points, solved, reaction, System.currentTimeMillis())
        DailyStore.record(record)
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            delay(1500)
            if (_state.value.phase != DailyPhase.Resolving) return@launch
            _state.update { it.copy(result = record, flash = null, phase = DailyPhase.Result) }
        }
    }

    private fun finishWithoutAnswer() {
        val face = _state.value.face ?: return
        val record = DailyRecord(face.date, face.day, face.name.orEmpty(), 0, false, ROUND_SECONDS.toDouble(), System.currentTimeMillis())
        DailyStore.record(record)
        _state.update { it.copy(result = record, phase = DailyPhase.Result) }
    }

    /** Wrong options prefer same gender + category, then same gender, then anyone — same as solo. */
    private fun optionsFor(target: Celebrity, roster: List<Celebrity>): List<String> {
        val others = roster.filter { it.name != target.name }
        val sameBoth = others.filter { it.gender == target.gender && it.category == target.category }.shuffled()
        val sameGender = others.filter { it.gender == target.gender && it.category != target.category }.shuffled()
        val rest = others.filter { it.gender != target.gender }.shuffled()
        val wrong = (sameBoth + sameGender + rest).take(3).map { it.name }
        return (listOf(target.name) + wrong).shuffled()
    }

    fun shareText(state: DailyUiState): String? {
        val record = state.result ?: return null
        return if (record.solved) {
            "Foreheadz Daily #${record.day} — got it in ${reactionText(record.reactionSeconds)} (${record.score} pts). Can you name today's face?"
        } else {
            "Foreheadz Daily #${record.day} — stumped me today. Think you can do better?"
        }
    }

    override fun onCleared() {
        stop()
        super.onCleared()
    }
}
