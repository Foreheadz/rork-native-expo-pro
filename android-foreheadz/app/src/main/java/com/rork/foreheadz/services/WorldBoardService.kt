package com.rork.foreheadz.services

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.rork.foreheadz.Config
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.io.IOException
import java.util.UUID

/** Your place on one Daily, as the server reports it right after a submit. */
@Serializable
data class WorldStanding(
    val daily: Int,
    val total: Int,
    val solved: Int,
    val solvedPercent: Int,
    val rank: Int? = null,
    val percentBeaten: Int? = null,
    val correct: Boolean? = null,
    val streak: Int = 0,
    val bestStreak: Int = 0,
)

@Serializable
data class WorldBoardEntry(
    val rank: Int,
    val name: String,
    val country: String? = null,
    val points: Int,
    val seconds: Double,
    val correct: Boolean,
    val me: Boolean,
)

@Serializable
data class WorldDailyBoard(
    val daily: Int,
    val total: Int,
    val solved: Int,
    val solvedPercent: Int,
    val top: List<WorldBoardEntry>,
    val me: WorldBoardEntry? = null,
    val percentBeaten: Int? = null,
)

@Serializable
data class WorldStreakEntry(
    val rank: Int,
    val name: String,
    val country: String? = null,
    val streak: Int,
    val best: Int,
    val me: Boolean,
)

@Serializable
data class WorldStreakBoard(
    val today: Int,
    val top: List<WorldStreakEntry>,
    val me: WorldStreakEntry? = null,
)

@Serializable
data class WorldSoloEntry(
    val rank: Int,
    val name: String,
    val country: String? = null,
    val score: Int,
    val correct: Int,
    val me: Boolean,
)

@Serializable
data class WorldSoloBoard(
    val mode: String,
    val total: Int,
    val top: List<WorldSoloEntry>,
    val me: WorldSoloEntry? = null,
)

/** A Single Player best waiting to reach the server (one per mode). */
@Serializable
data class PendingSoloScore(val score: Int, val correct: Int)

/** A finished Daily waiting to reach the server (sent again until it does). */
@Serializable
data class PendingWorldScore(val daily: Int, val correct: Boolean, val points: Int, val seconds: Double)

/**
 * Worldwide Daily board, shared with iPhone: sends each finished Daily once, queues it while
 * offline and loads the shared Daily and Streak boards. Anonymous: a random id per install.
 */
object WorldBoardService {
    private const val FALLBACK_BACKEND = "https://native-expo-pro-backend.rork.app"
    private const val KEY_DEVICE = "board.deviceID"
    private const val KEY_STANDINGS = "board.standings"
    private const val KEY_PENDING = "board.pending"
    private const val KEY_SOLO = "board.pendingSolo"
    private val soloSerializer = MapSerializer(String.serializer(), PendingSoloScore.serializer())

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; explicitNulls = false }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val flushLock = Mutex()
    private val standingsSerializer = MapSerializer(Int.serializer(), WorldStanding.serializer())
    private val pendingSerializer = ListSerializer(PendingWorldScore.serializer())

    private var prefs: SharedPreferences? = null
    var deviceId: String = ""
        private set

    private val _standings = MutableStateFlow<Map<Int, WorldStanding>>(emptyMap())
    val standings: StateFlow<Map<Int, WorldStanding>> = _standings.asStateFlow()

    private val _pending = MutableStateFlow<List<PendingWorldScore>>(emptyList())
    val pending: StateFlow<List<PendingWorldScore>> = _pending.asStateFlow()

    private val _sending = MutableStateFlow<Set<Int>>(emptySet())
    val sending: StateFlow<Set<Int>> = _sending.asStateFlow()

    private val _pendingSolo = MutableStateFlow<Map<String, PendingSoloScore>>(emptyMap())
    val pendingSolo: StateFlow<Map<String, PendingSoloScore>> = _pendingSolo.asStateFlow()

    fun init(context: Context) {
        val p = context.getSharedPreferences("foreheadz", Context.MODE_PRIVATE)
        prefs = p
        deviceId = p.getString(KEY_DEVICE, null) ?: UUID.randomUUID().toString().also {
            p.edit().putString(KEY_DEVICE, it).apply()
        }
        _standings.value = p.getString(KEY_STANDINGS, null)
            ?.let { runCatching { json.decodeFromString(standingsSerializer, it) }.getOrNull() }
            .orEmpty()
        _pending.value = p.getString(KEY_PENDING, null)
            ?.let { runCatching { json.decodeFromString(pendingSerializer, it) }.getOrNull() }
            .orEmpty()
        _pendingSolo.value = p.getString(KEY_SOLO, null)
            ?.let { runCatching { json.decodeFromString(soloSerializer, it) }.getOrNull() }
            .orEmpty()
    }

    private fun url(path: String, query: Map<String, String> = emptyMap()): String {
        val raw = Config.EXPO_PUBLIC_RORK_FUNCTIONS_URL.ifBlank { FALLBACK_BACKEND }.trimEnd('/')
        val builder = Uri.parse(raw + path).buildUpon()
        query.forEach { (k, v) -> builder.appendQueryParameter(k, v) }
        return builder.build().toString()
    }

    private val playerName: String get() = prefs?.getString("playerName", "").orEmpty()

    fun isPending(daily: Int): Boolean = _pending.value.any { it.daily == daily }

    /** Queues a finished Daily and tries to send it right away. */
    fun enqueue(result: DailyResult) {
        if (_standings.value.containsKey(result.number) || isPending(result.number)) return
        _pending.value = _pending.value + PendingWorldScore(
            daily = result.number,
            correct = result.correct,
            points = if (result.correct) result.points else 0,
            seconds = if (result.correct) result.seconds else DailyChallengeService.ROUND_SECONDS.toDouble(),
        )
        savePending()
        flushAsync()
    }

    /** Queues a finished Single Player game; only the best unsent score per mode is kept. */
    fun enqueueSolo(mode: String, score: Int, correct: Int) {
        if (score <= 0 || correct <= 0) return
        if (score <= (_pendingSolo.value[mode]?.score ?: 0)) return
        _pendingSolo.value = _pendingSolo.value + (mode to PendingSoloScore(score, correct))
        saveSolo()
        flushAsync()
    }

    private suspend fun flushSolo() {
        for ((mode, score) in _pendingSolo.value) {
            val code = withContext(Dispatchers.IO) {
                val body = buildJsonObject {
                    put("device", JsonPrimitive(deviceId))
                    put("mode", JsonPrimitive(mode))
                    put("name", JsonPrimitive(playerName))
                    put("score", JsonPrimitive(score.score))
                    put("correct", JsonPrimitive(score.correct))
                }.toString()
                runCatching { Http.postJson(url("/board/solo"), body).code }.getOrNull()
            }
            // Sent, or refused for good. Anything else is retried later.
            val done = code != null && (code in 200..299 || code == 400 || code == 422)
            if (done && _pendingSolo.value[mode] == score) {
                _pendingSolo.value = _pendingSolo.value - mode
                saveSolo()
            }
        }
    }

    private fun saveSolo() {
        prefs?.edit()?.putString(KEY_SOLO, json.encodeToString(soloSerializer, _pendingSolo.value))?.apply()
    }

    suspend fun loadSolo(mode: String): WorldSoloBoard = withContext(Dispatchers.IO) {
        val response = Http.get(url("/board/solo", mapOf("mode" to mode, "device" to deviceId)), timeoutMs = 12_000)
        val bytes = response.body ?: throw IOException("HTTP ${response.code}")
        json.decodeFromString(WorldSoloBoard.serializer(), bytes.toString(Charsets.UTF_8))
    }

    fun flushAsync() {
        scope.launch { flush() }
    }

    /** Sends everything still queued. Safe to call often (launch, resume, result screen). */
    suspend fun flush() {
        if ((_pending.value.isEmpty() && _pendingSolo.value.isEmpty()) || !flushLock.tryLock()) return
        try {
            flushSolo()
            for (score in _pending.value.toList()) {
                _sending.value = _sending.value + score.daily
                val outcome = send(score)
                _sending.value = _sending.value - score.daily
                when (outcome) {
                    is Outcome.Stored -> {
                        _standings.value = _standings.value + (score.daily to outcome.standing)
                        _pending.value = _pending.value.filterNot { it.daily == score.daily }
                    }
                    // The server will never take it (too old, or invalid): stop retrying.
                    Outcome.Rejected -> _pending.value = _pending.value.filterNot { it.daily == score.daily }
                    Outcome.Offline -> {
                        saveAll()
                        return
                    }
                }
            }
            saveAll()
        } finally {
            flushLock.unlock()
        }
    }

    private sealed interface Outcome {
        data class Stored(val standing: WorldStanding) : Outcome
        data object Rejected : Outcome
        data object Offline : Outcome
    }

    private suspend fun send(score: PendingWorldScore): Outcome = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("device", JsonPrimitive(deviceId))
            put("daily", JsonPrimitive(score.daily))
            put("name", JsonPrimitive(playerName))
            put("correct", JsonPrimitive(score.correct))
            put("points", JsonPrimitive(score.points))
            put("seconds", JsonPrimitive(score.seconds))
        }.toString()
        try {
            val response = Http.postJson(url("/board/submit"), body)
            val standing = response.body?.let {
                runCatching { json.decodeFromString(WorldStanding.serializer(), it.toString(Charsets.UTF_8)) }.getOrNull()
            }
            when {
                response.code in 200..299 && standing != null -> Outcome.Stored(standing)
                // Only a real refusal drops the score; "busy" and other errors retry later.
                response.code == 400 || response.code == 422 -> Outcome.Rejected
                else -> Outcome.Offline
            }
        } catch (_: IOException) {
            Outcome.Offline
        } catch (_: Exception) {
            Outcome.Offline
        }
    }

    suspend fun loadDaily(daily: Int): WorldDailyBoard = withContext(Dispatchers.IO) {
        val response = Http.get(url("/board/daily", mapOf("daily" to "$daily", "device" to deviceId)), timeoutMs = 12_000)
        val bytes = response.body ?: throw IOException("HTTP ${response.code}")
        json.decodeFromString(WorldDailyBoard.serializer(), bytes.toString(Charsets.UTF_8))
    }

    suspend fun loadStreaks(): WorldStreakBoard = withContext(Dispatchers.IO) {
        val response = Http.get(url("/board/streaks", mapOf("device" to deviceId)), timeoutMs = 12_000)
        val bytes = response.body ?: throw IOException("HTTP ${response.code}")
        json.decodeFromString(WorldStreakBoard.serializer(), bytes.toString(Charsets.UTF_8))
    }

    /** Updates the name shown on the board (also used for future scores). */
    suspend fun rename(name: String) {
        ScoreStore.setPlayerName(name)
        withContext(Dispatchers.IO) {
            val body = buildJsonObject {
                put("device", JsonPrimitive(deviceId))
                put("name", JsonPrimitive(name))
            }.toString()
            runCatching { Http.postJson(url("/board/name"), body) }
        }
    }

    private fun savePending() {
        prefs?.edit()?.putString(KEY_PENDING, json.encodeToString(pendingSerializer, _pending.value))?.apply()
    }

    private fun saveAll() {
        savePending()
        // Keep the 30 most recent standings.
        val recent = _standings.value.keys.sorted().takeLast(30).toSet()
        _standings.value = _standings.value.filterKeys { it in recent }
        prefs?.edit()?.putString(KEY_STANDINGS, json.encodeToString(standingsSerializer, _standings.value))?.apply()
    }
}

object CountryFlag {
    /** "US" → 🇺🇸; unknown → 🌍. */
    fun emoji(code: String?): String {
        if (code == null || code.length != 2 || !code.all { it.isLetter() }) return "🌍"
        val upper = code.uppercase()
        val first = Character.toChars(0x1F1E6 + (upper[0] - 'A'))
        val second = Character.toChars(0x1F1E6 + (upper[1] - 'A'))
        return String(first) + String(second)
    }
}
