package com.rork.foreheadz.services

import android.content.Context
import android.content.SharedPreferences
import com.rork.foreheadz.model.DailyRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Local persistence for the Daily Challenge: one attempt per UTC day, the history
 * behind the Leaderboard's Daily section, and the reminder preference.
 */
object DailyStore {
    private lateinit var prefs: SharedPreferences
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(DailyRecord.serializer())

    private val _playedDayKey = MutableStateFlow<String?>(null)
    val playedDayKey: StateFlow<String?> = _playedDayKey.asStateFlow()
    private val _history = MutableStateFlow<List<DailyRecord>>(emptyList())
    val history: StateFlow<List<DailyRecord>> = _history.asStateFlow()
    private val _remindersEnabled = MutableStateFlow(false)
    val remindersEnabled: StateFlow<Boolean> = _remindersEnabled.asStateFlow()
    private val _remindersAsked = MutableStateFlow(false)
    val remindersAsked: StateFlow<Boolean> = _remindersAsked.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences("foreheadz", Context.MODE_PRIVATE)
        _playedDayKey.value = prefs.getString("daily_played_day_key", null)
        _history.value = prefs.getString("daily_history", null)
            ?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }
            .orEmpty()
        _remindersEnabled.value = prefs.getBoolean("daily_reminders_enabled", false)
        _remindersAsked.value = prefs.getBoolean("daily_reminders_asked", false)
    }

    fun hasPlayed(dayKey: String): Boolean = _playedDayKey.value == dayKey

    fun recordFor(dayKey: String): DailyRecord? = _history.value.firstOrNull { it.dayKey == dayKey }

    /** Consumes today's single attempt. Returns false when today is already spent. */
    fun consumeAttempt(dayKey: String): Boolean {
        if (_playedDayKey.value == dayKey) return false
        _playedDayKey.value = dayKey
        prefs.edit().putString("daily_played_day_key", dayKey).apply()
        return true
    }

    fun record(entry: DailyRecord) {
        val updated = (_history.value.filter { it.dayKey != entry.dayKey } + entry)
            .sortedByDescending { it.dayKey }
            .take(90)
        _history.value = updated
        prefs.edit().putString("daily_history", json.encodeToString(serializer, updated)).apply()
    }

    fun setRemindersAsked() {
        if (_remindersAsked.value) return
        _remindersAsked.value = true
        prefs.edit().putBoolean("daily_reminders_asked", true).apply()
    }

    fun setRemindersEnabled(enabled: Boolean) {
        if (_remindersEnabled.value == enabled) return
        _remindersEnabled.value = enabled
        prefs.edit().putBoolean("daily_reminders_enabled", enabled).apply()
    }
}
