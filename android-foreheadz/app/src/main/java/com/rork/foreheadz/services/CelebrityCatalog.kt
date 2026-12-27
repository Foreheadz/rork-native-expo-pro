package com.rork.foreheadz.services

import android.content.Context
import android.util.Log
import com.rork.foreheadz.Config
import com.rork.foreheadz.model.Celebrity
import com.rork.foreheadz.model.CelebrityRecord
import com.rork.foreheadz.model.PackCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The celebrity roster, merged from the bundled snapshot, the live Base44 table, and the
 * Foreheadz Admin feed. Admin versions win over same-named local copies and the feed's
 * `hidden` list removes deleted or switched-off celebrities from every source.
 */
object CelebrityCatalog {
    private const val BASE44_APP_ID = "69a4a6e103289c5333a9aeab"
    private const val BASE44_URL = "https://base44.app/api/apps/$BASE44_APP_ID/entities/Celebrity?limit=5000"
    private const val FALLBACK_BACKEND = "https://native-expo-pro-backend.rork.app"

    private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

    /** Dedup/hide key: some roster names carry a leading "*" ("* Pikachu"); the feed's
     *  hidden list does not, so keys must ignore it or hidden names leak back in. */
    private fun nameKeyOf(name: String): String =
        name.trim().trimStart('*').trim().lowercase()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _celebrities = MutableStateFlow<List<Celebrity>>(emptyList())
    val celebrities: StateFlow<List<Celebrity>> = _celebrities.asStateFlow()

    private var baseList: List<Celebrity> = emptyList()
    private var adminList: List<Celebrity> = emptyList()
    private var hiddenNames: Set<String> = emptySet()
    private var refreshJob: Job? = null
    private var cacheDir: File? = null

    private val adminFeedUrl: String
        get() {
            val base = Config.EXPO_PUBLIC_RORK_FUNCTIONS_URL.ifBlank { FALLBACK_BACKEND }
            return if (base.endsWith("/")) "${base}feed" else "$base/feed"
        }

    @Serializable
    private data class FeedEnvelope(
        val celebrities: List<CelebrityRecord>? = null,
        val hidden: List<String>? = null,
    )

    private class Parsed(val list: List<Celebrity>, val hidden: Set<String>)

    /** Loads cached/bundled rosters synchronously so the very first round has faces. */
    fun init(context: Context) {
        cacheDir = context.cacheDir
        val cachedBase = readCache("celebrities-live.json")?.let { parse(it, 4) }
        val bundled = if (cachedBase == null) {
            runCatching { context.assets.open("celebrities.json").use { it.readBytes() } }.getOrNull()?.let { parse(it, 4) }
        } else null
        val cachedAdmin = readCache("celebrities-admin.json")?.let { parse(it, 0) }
        baseList = cachedBase?.list ?: bundled?.list ?: emptyList()
        adminList = cachedAdmin?.list ?: emptyList()
        hiddenNames = cachedAdmin?.hidden ?: emptySet()
        _celebrities.value = merge(baseList, adminList, hiddenNames)
    }

    /** Pulls the latest Base44 roster and admin feed once per launch. */
    fun refresh() {
        if (refreshJob != null) return
        refreshJob = scope.launch {
            val base = async(Dispatchers.IO) { fetch(BASE44_URL, mapOf("X-App-Id" to BASE44_APP_ID), 4) }
            val admin = async(Dispatchers.IO) { fetch(adminFeedUrl, emptyMap(), 0) }
            val freshBase = base.await()
            val freshAdmin = admin.await()
            if (freshBase != null) {
                baseList = freshBase.first.list
                writeCache("celebrities-live.json", freshBase.second)
            }
            if (freshAdmin != null) {
                adminList = freshAdmin.first.list
                hiddenNames = freshAdmin.first.hidden
                writeCache("celebrities-admin.json", freshAdmin.second)
            }
            _celebrities.value = merge(baseList, adminList, hiddenNames)
        }
    }

    /** Live per-pack member count. Feed pack data wins; bundled name matching is the fallback. */
    fun memberCount(packId: String, list: List<Celebrity> = _celebrities.value): Int = list.count { celebrity ->
        val pack = celebrity.pack
        if (!pack.isNullOrEmpty()) pack == packId else PackCatalog.packContaining(celebrity.name)?.id == packId
    }

    private suspend fun fetch(url: String, headers: Map<String, String>, minimum: Int): Pair<Parsed, ByteArray>? = try {
        var response = Http.get(url, headers)
        // A cold backend can answer a brief 503 before it's ready; one retry covers it.
        if (response.code == 503) {
            delay(1500)
            response = Http.get(url, headers)
        }
        val body = response.body
        val parsed = body?.let { parse(it, minimum) }
        if (response.code == 200 && body != null && parsed != null) parsed to body else null
    } catch (e: Exception) {
        Log.i("Catalog", "Roster refresh failed; using local copy")
        null
    }

    private fun parse(data: ByteArray, minimum: Int): Parsed? = runCatching {
        val text = data.decodeToString()
        val trimmed = text.trimStart()
        val records: List<CelebrityRecord>
        val hidden: Set<String>
        when {
            trimmed.startsWith("{") -> {
                val envelope = json.decodeFromString(FeedEnvelope.serializer(), text)
                records = envelope.celebrities.orEmpty()
                hidden = envelope.hidden.orEmpty().map { nameKeyOf(it) }.toSet()
            }
            trimmed.startsWith("[") -> {
                records = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(CelebrityRecord.serializer()), text)
                hidden = emptySet()
            }
            else -> return null
        }
        val seen = HashSet<String>()
        val result = records.mapNotNull { it.toCelebrity() }.filter { seen.add(nameKeyOf(it.name)) }
        if (result.size < minimum) null else Parsed(result, hidden)
    }.getOrNull()

    private fun merge(base: List<Celebrity>, admin: List<Celebrity>, hidden: Set<String>): List<Celebrity> {
        val adminByName = admin.associateBy { nameKeyOf(it.name) }.toMutableMap()
        val seen = HashSet<String>()
        val result = ArrayList<Celebrity>(base.size + admin.size)
        for (celebrity in base) {
            val key = nameKeyOf(celebrity.name)
            if (key in hidden || !seen.add(key)) continue
            result.add(adminByName.remove(key) ?: celebrity)
        }
        for (celebrity in admin) {
            val key = nameKeyOf(celebrity.name)
            if (key in hidden || !seen.add(key)) continue
            result.add(celebrity)
        }
        return result
    }

    private fun readCache(name: String): ByteArray? =
        cacheDir?.let { dir -> runCatching { File(dir, name).takeIf { it.exists() }?.readBytes() }.getOrNull() }

    private suspend fun writeCache(name: String, data: ByteArray) = withContext(Dispatchers.IO) {
        cacheDir?.let { dir -> runCatching { File(dir, name).writeBytes(data) } }
    }
}
