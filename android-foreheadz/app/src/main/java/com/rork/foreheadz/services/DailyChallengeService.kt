package com.rork.foreheadz.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import com.rork.foreheadz.model.Celebrity
import com.rork.foreheadz.model.ForeheadLook
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

/** One finished Daily Challenge attempt. */
@Serializable
data class DailyResult(
    val dayKey: String,
    val number: Int,
    val celebrityId: String,
    val celebrityName: String,
    val correct: Boolean,
    val points: Int,
    val seconds: Double,
    val dateMillis: Long,
)

/** Everything the Daily Challenge needs for one round. */
data class DailyPuzzle(
    val dayKey: String,
    val number: Int,
    val celebrity: Celebrity,
    val look: ForeheadLook,
    val hints: List<String>,
    val options: List<String>,
)

/** Snapshot of daily state shown by the Home button and Leaderboard. */
data class DailyState(
    val dayKey: String = "",
    val number: Int = 1,
    val hasPlayedToday: Boolean = false,
    val todayResult: DailyResult? = null,
    val history: List<DailyResult> = emptyList(),
    val remindersEnabled: Boolean = false,
)

/** SplitMix64 — a tiny deterministic PRNG so both platforms deal identical rounds. */
private class SplitMix64(var state: ULong) {
    fun next(): ULong {
        state += 0x9E3779B97F4A7C15UL
        var z = state
        z = (z xor (z shr 30)) * 0xBF58476D1CE4E5B9UL
        z = (z xor (z shr 27)) * 0x94D049BB133111EBUL
        return z xor (z shr 31)
    }
}

private fun <T> MutableList<T>.shuffleSeeded(rng: SplitMix64) {
    for (index in size - 1 downTo 1) {
        val swap = (rng.next() % (index.toULong() + 1UL)).toInt()
        val tmp = this[index]
        this[index] = this[swap]
        this[swap] = tmp
    }
}

/**
 * State and bookkeeping for the Daily Challenge: today's try, results,
 * history and the noon reminder.
 */
object DailyChallengeService {
    const val ROUND_SECONDS = 8
    const val CHANNEL_ID = "daily"
    private const val REMINDER_REQUEST_CODE = 2001
    private const val NOTIFICATION_ID = 3001

    private const val KEY_PLAYED = "daily.playedDayKey"
    private const val KEY_PENDING = "daily.pending"
    private const val KEY_HISTORY = "daily.history"
    private const val KEY_REMINDERS = "daily.reminders"
    private const val KEY_NOTIF_ASKED = "daily.notifAsked"

    private val json = Json { ignoreUnknownKeys = true }
    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private var appContext: Context? = null
    private var prefs: SharedPreferences? = null

    private val _state = MutableStateFlow(DailyState())
    val state: StateFlow<DailyState> = _state.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = context.getSharedPreferences("foreheadz", Context.MODE_PRIVATE)
        resolveAbandonedAttempt()
        refresh()
        scheduleReminder()
    }

    /**
     * Launch only: a still-pending attempt means the app was closed mid-round,
     * so that burned try counts as a miss. Never runs during a live round.
     */
    private fun resolveAbandonedAttempt() {
        var history = currentHistory()
        val pending = readPending()
        if (pending != null) {
            if (history.none { it.dayKey == pending.dayKey }) {
                val miss = DailyResult(
                    dayKey = pending.dayKey,
                    number = pending.number,
                    celebrityId = pending.celebrityId,
                    celebrityName = pending.celebrityName,
                    correct = false,
                    points = 0,
                    seconds = 0.0,
                    dateMillis = System.currentTimeMillis(),
                )
                history = history + miss
                saveHistory(history)
                WorldBoardService.enqueue(miss)
            }
            prefs?.edit()?.remove(KEY_PENDING)?.apply()
        }
    }

    /** Recomputes the active period and today's stored result. */
    fun refresh() {
        val key = dayKey()
        val history = currentHistory()
        _state.value = DailyState(
            dayKey = key,
            number = dailyNumber(key),
            hasPlayedToday = prefs?.getString(KEY_PLAYED, null) == key,
            todayResult = history.firstOrNull { it.dayKey == key },
            history = history,
            remindersEnabled = prefs?.getBoolean(KEY_REMINDERS, false) == true,
        )
    }

    /** Builds today's round from the whole roster — locked packs included. */
    fun makePuzzle(): DailyPuzzle? {
        refresh()
        return DailyFacePicker.puzzle(CelebrityCatalog.celebrities.value, _state.value.dayKey)
    }

    /** Burns today's try the moment the round starts. */
    fun beginAttempt(puzzle: DailyPuzzle) {
        prefs?.edit()
            ?.putString(KEY_PLAYED, puzzle.dayKey)
            ?.putString(
                KEY_PENDING,
                json.encodeToString(
                    DailyPending.serializer(),
                    DailyPending(puzzle.dayKey, puzzle.number, puzzle.celebrity.id, puzzle.celebrity.name),
                ),
            )
            ?.apply()
        refresh()
    }

    /** Stores the outcome. Idempotent per day, so quitting during the reveal never double-counts. */
    fun record(puzzle: DailyPuzzle, correct: Boolean, points: Int, seconds: Double) {
        val history = currentHistory()
        if (history.none { it.dayKey == puzzle.dayKey }) {
            val result = DailyResult(
                dayKey = puzzle.dayKey,
                number = puzzle.number,
                celebrityId = puzzle.celebrity.id,
                celebrityName = puzzle.celebrity.name,
                correct = correct,
                points = points,
                seconds = seconds,
                dateMillis = System.currentTimeMillis(),
            )
            saveHistory(history + result)
            WorldBoardService.enqueue(result)
        }
        prefs?.edit()?.remove(KEY_PENDING)?.apply()
        refresh()
    }

    /** After the first Daily finishes, quietly ask for the noon reminder. */
    fun shouldAskNotificationPermission(): Boolean =
        _state.value.history.size == 1 && prefs?.getBoolean(KEY_NOTIF_ASKED, false) != true

    fun markNotificationPermissionAsked() {
        prefs?.edit()?.putBoolean(KEY_NOTIF_ASKED, true)?.apply()
    }

    // MARK: Reminders

    fun setReminders(context: Context, enabled: Boolean) {
        prefs?.edit()?.putBoolean(KEY_REMINDERS, enabled)?.apply()
        refresh()
        scheduleReminder(context)
    }

    /** Schedules (or cancels) the one-shot noon alarm; re-scheduled after every fire. */
    fun scheduleReminder(context: Context? = appContext) {
        val manager = context?.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REMINDER_REQUEST_CODE,
            Intent(context, DailyReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.cancel(pendingIntent)
        if (_state.value.remindersEnabled) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextNoonMillis(), pendingIntent)
        }
    }

    fun notificationId(): Int = NOTIFICATION_ID

    // MARK: Noon-to-noon date math

    /** The active period is keyed by the calendar date 12 hours ago, so each challenge runs noon → noon. */
    fun dayKey(now: Long = System.currentTimeMillis()): String = dayFormat.format(Date(now - 12 * 3_600_000L))

    /** Daily #1 is the first period starting after 2026-01-01. */
    fun dailyNumber(dayKey: String): Int {
        val parts = dayKey.split("-").mapNotNull { it.toIntOrNull() }
        if (parts.size != 3) return 1
        val days = ((utcMillis(parts[0], parts[1], parts[2]) - utcMillis(2026, 1, 1)) / 86_400_000L).toInt()
        return max(1, days + 1)
    }

    /** The next noon: when the current challenge ends and the next unlocks. */
    fun nextNoonMillis(now: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance()
        cal.timeInMillis = now
        cal.add(Calendar.HOUR, -12)
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return if (cal.timeInMillis > now) {
            cal.timeInMillis
        } else {
            (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
        }
    }

    /** "3h 12m" style countdown to the next challenge. */
    fun countdownText(): String {
        val remaining = ((nextNoonMillis() - System.currentTimeMillis()).coerceAtLeast(0L)) / 1000
        val hours = (remaining / 3600).toInt()
        val minutes = ((remaining % 3600) / 60).toInt()
        return if (hours > 0) "${hours}h ${minutes}m" else "${max(1, minutes)}m"
    }

    private fun currentHistory(): List<DailyResult> =
        prefs?.getString(KEY_HISTORY, null)
            ?.let { runCatching { json.decodeFromString(ListSerializer(DailyResult.serializer()), it) }.getOrNull() }
            .orEmpty()

    private fun saveHistory(history: List<DailyResult>) {
        prefs?.edit()
            ?.putString(KEY_HISTORY, json.encodeToString(ListSerializer(DailyResult.serializer()), history.takeLast(60)))
            ?.apply()
    }

    @Serializable
    private data class DailyPending(
        val dayKey: String,
        val number: Int,
        val celebrityId: String,
        val celebrityName: String,
    )

    private fun readPending(): DailyPending? =
        prefs?.getString(KEY_PENDING, null)
            ?.let { runCatching { json.decodeFromString(DailyPending.serializer(), it) }.getOrNull() }

    /** UTC-noon millis for a calendar date — DST-proof day counting, same as iOS. */
    private fun utcMillis(year: Int, month: Int, day: Int): Long =
        (Calendar.getInstance(TimeZone.getTimeZone("UTC")).clone() as Calendar).apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }.timeInMillis
}

/**
 * Picks today's face with a fixed date rule: everyone worldwide, offline included,
 * sees the same forehead — from the whole roster, locked packs included.
 */
object DailyFacePicker {
    fun puzzle(celebrities: List<Celebrity>, dayKey: String): DailyPuzzle? {
        if (celebrities.isEmpty()) return null
        // Sorted by id so feed order never changes the draw.
        val roster = celebrities.sortedBy { it.id }
        val digest = MessageDigest.getInstance("SHA-256").digest("foreheadz-daily-$dayKey".toByteArray(Charsets.UTF_8))
        val faceSeed = readULong(digest, 0)
        val lookSeed = readULong(digest, 8)
        val hintSeed = readULong(digest, 16)
        val rng = SplitMix64(readULong(digest, 24))

        val celebrity = roster[(faceSeed % roster.size.toULong()).toInt()]
        val look = ForeheadLook.entries[(lookSeed % 4UL).toInt()]

        val pool = celebrity.hintPool
        val hints = if (pool.size >= 4) {
            val start = (hintSeed % (pool.size - 3).toULong()).toInt()
            pool.subList(start, start + 4)
        } else {
            celebrity.hints
        }

        val others = roster.filter { it.name != celebrity.name }
        val sameBoth = others.filter { it.gender == celebrity.gender && it.category == celebrity.category }
        val sameGender = others.filter { it.gender == celebrity.gender && it.category != celebrity.category }
        val rest = others.filter { it.gender != celebrity.gender }
        val wrong = (sameBoth + sameGender + rest).map { it.name }.toMutableList()
        wrong.shuffleSeeded(rng)
        val options = (listOf(celebrity.name) + wrong.take(3)).toMutableList()
        options.shuffleSeeded(rng)

        return DailyPuzzle(
            dayKey = dayKey,
            number = DailyChallengeService.dailyNumber(dayKey),
            celebrity = celebrity,
            look = look,
            hints = hints,
            options = options,
        )
    }

    private fun readULong(bytes: ByteArray, offset: Int): ULong {
        var result = 0UL
        for (index in 0 until 8) result = (result shl 8) or (bytes[offset + index].toULong() and 0xFFUL)
        return result
    }
}
