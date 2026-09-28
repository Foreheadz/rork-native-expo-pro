package com.rork.foreheadz.services

import android.content.Context
import android.content.SharedPreferences
import com.rork.foreheadz.model.GameMode
import com.rork.foreheadz.model.ScoreEntry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** Local persistence for high score, player/team names and leaderboard. */
object ScoreStore {
    private lateinit var prefs: SharedPreferences
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = ListSerializer(ScoreEntry.serializer())

    private val _highScore = MutableStateFlow(0)
    val highScore: StateFlow<Int> = _highScore.asStateFlow()
    private val _playerName = MutableStateFlow("")
    val playerName: StateFlow<String> = _playerName.asStateFlow()
    private val _team1 = MutableStateFlow("")
    val team1: StateFlow<String> = _team1.asStateFlow()
    private val _team2 = MutableStateFlow("")
    val team2: StateFlow<String> = _team2.asStateFlow()
    private val _entries = MutableStateFlow<List<ScoreEntry>>(emptyList())
    val entries: StateFlow<List<ScoreEntry>> = _entries.asStateFlow()

    fun init(context: Context) {
        prefs = context.getSharedPreferences("foreheadz", Context.MODE_PRIVATE)
        _highScore.value = prefs.getInt("forehead_highscore", 0)
        _playerName.value = prefs.getString("playerName", "").orEmpty()
        _team1.value = prefs.getString("h2h_team1", "").orEmpty()
        _team2.value = prefs.getString("h2h_team2", "").orEmpty()
        _entries.value = prefs.getString("leaderboard", null)
            ?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }
            .orEmpty()
    }

    fun setHighScore(value: Int) {
        _highScore.value = value
        prefs.edit().putInt("forehead_highscore", value).apply()
    }

    fun setPlayerName(value: String) {
        _playerName.value = value
        prefs.edit().putString("playerName", value).apply()
    }

    fun setTeams(first: String, second: String) {
        _team1.value = first
        _team2.value = second
        prefs.edit().putString("h2h_team1", first).putString("h2h_team2", second).apply()
    }

    fun record(entry: ScoreEntry) {
        if (entry.score <= 0) return
        val updated = (_entries.value + entry).sortedByDescending { it.score }.take(50)
        _entries.value = updated
        prefs.edit().putString("leaderboard", json.encodeToString(serializer, updated)).apply()
    }

    /** Top 20 for a mode (or all modes when null). */
    fun top(entries: List<ScoreEntry>, mode: GameMode?): List<ScoreEntry> =
        (if (mode == null) entries else entries.filter { it.gameMode == mode }).take(20)
}
