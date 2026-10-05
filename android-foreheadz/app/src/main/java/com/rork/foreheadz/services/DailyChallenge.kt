package com.rork.foreheadz.services

import android.content.Context
import android.util.Log
import com.rork.foreheadz.Config
import com.rork.foreheadz.model.Celebrity
import com.rork.foreheadz.model.DailyFace
import com.rork.foreheadz.model.ForeheadLook
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * The pure date rule the server and the apps share, so an offline phone computes the
 * exact same face: FNV-1a 32-bit hash of the UTC day key, modulo the alphabetically
 * sorted roster. Day 1 = 2026-01-01 UTC. Keep in sync with `functions/catalog.ts`.
 */
object DailyRule {
    /** Days from 1970-01-01 UTC to 2026-01-01 UTC. */
    private const val EPOCH_DAYS = 20_454L

    fun dayKey(atMillis: Long = System.currentTimeMillis()): String {
        val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        calendar.timeInMillis = atMillis
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun dayNumber(atMillis: Long = System.currentTimeMillis()): Int =
        (atMillis / 86_400_000L - EPOCH_DAYS + 1).toInt()

    /** FNV-1a 32-bit; Int arithmetic wraps, which matches the other platforms' unsigned wrap. */
    fun hash(key: String): Int {
        var value = 0x811C9DC5.toInt()
        for (byte in key.toByteArray(Charsets.UTF_8)) {
            value = (value xor (byte.toInt() and 0xFF)) * 0x01000193
        }
        return value
    }

    fun indexFor(key: String, count: Int): Int =
        ((hash(key).toLong() and 0xFFFF_FFFFL) % count.toLong()).toInt()

    /** Offline pick from the local roster — the same rule the server runs. */
    fun pickFaceName(names: List<String>, dayKey: String): String? {
        val sorted = names.map { it.trim().lowercase() }.distinct().sorted()
        if (sorted.isEmpty()) return null
        return sorted[indexFor(dayKey, sorted.size)]
    }

    /** Deterministic daily look so every player faces the same version of the face. */
    fun lookFor(dayKey: String, name: String): ForeheadLook =
        ForeheadLook.entries[indexFor("$dayKey|${name.lowercase()}", ForeheadLook.entries.size)]

    /** Seconds until the next face lands (UTC midnight). */
    fun secondsUntilNextFace(atMillis: Long = System.currentTimeMillis()): Long {
        val intoDay = atMillis % 86_400_000L
        return (86_400_000L - intoDay) / 1000
    }
}

/**
 * Loads today's face: the server's pick first, this morning's cached copy next,
 * and the local date rule as the last resort (offline or cold roster).
 */
object DailyService {
    private const val FALLBACK_BACKEND = "https://native-expo-pro-backend.rork.app"
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _face = MutableStateFlow<DailyFace?>(null)
    val face: StateFlow<DailyFace?> = _face.asStateFlow()

    private var cacheDir: File? = null
    private var loadedDayKey: String? = null

    private val dailyUrl: String
        get() {
            val base = Config.EXPO_PUBLIC_RORK_FUNCTIONS_URL.ifBlank { FALLBACK_BACKEND }
            return if (base.endsWith("/")) "${base}daily" else "$base/daily"
        }

    fun init(context: Context) {
        cacheDir = context.cacheDir
    }

    /** Today's face, ready to play. A cached server answer from earlier today shows instantly. */
    suspend fun todaysFace(): DailyFace? {
        val today = DailyRule.dayKey()
        if (loadedDayKey == today) return _face.value
        readCache()?.takeIf { it.date == today }?.let {
            _face.value = it
            loadedDayKey = today
        }
        refresh()
        return _face.value
    }

    /** Fetches today's face from the server; falls back to the cache, then the local rule. */
    suspend fun refresh() {
        val today = DailyRule.dayKey()
        if (loadedDayKey == today) return
        val fetched = withContext(Dispatchers.IO) {
            runCatching {
                val response = Http.get(dailyUrl, timeoutMs = 10_000)
                if (response.code == 200 && response.body != null) {
                    json.decodeFromString(DailyFace.serializer(), response.body.decodeToString())
                } else null
            }.onFailure { Log.i("Daily", "Face fetch failed; using the local rule") }.getOrNull()
        }
        if (fetched != null) {
            _face.value = fetched
            loadedDayKey = today
            writeCache(fetched)
            return
        }
        if (_face.value?.date != today) {
            val cached = readCache()?.takeIf { it.date == today }
            _face.value = cached ?: DailyFace(
                date = today,
                day = DailyRule.dayNumber(),
                name = DailyRule.pickFaceName(CelebrityCatalog.celebrities.value.map { it.name }, today),
            )
        }
        loadedDayKey = today
    }

    /** The playable celebrity for a face — the whole roster counts, packs included. */
    fun celebrityFor(face: DailyFace): Celebrity? {
        val roster = CelebrityCatalog.celebrities.value
        face.name?.let { name ->
            roster.firstOrNull { it.name.equals(name, ignoreCase = true) }?.let { return it }
        }
        // The server picked a face this copy doesn't know yet: fall back to the local rule.
        val localName = DailyRule.pickFaceName(roster.map { it.name }, face.date) ?: return null
        return roster.firstOrNull { it.name.equals(localName, ignoreCase = true) }
    }

    private fun readCache(): DailyFace? {
        val dir = cacheDir ?: return null
        return runCatching {
            File(dir, "daily-face.json").takeIf { it.exists() }?.readBytes()
        }.getOrNull()?.let { data ->
            runCatching { json.decodeFromString(DailyFace.serializer(), data.decodeToString()) }.getOrNull()
        }
    }

    private fun writeCache(face: DailyFace) {
        val dir = cacheDir ?: return
        scope.launch(Dispatchers.IO) {
            runCatching {
                File(dir, "daily-face.json").writeBytes(json.encodeToString(DailyFace.serializer(), face).toByteArray())
            }
        }
    }
}
