package com.rork.foreheadz.services

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import com.rork.foreheadz.model.Celebrity
import com.rork.foreheadz.model.CustomForehead
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The player's own Foreheadz, kept in filesDir so they survive relaunches. Each one is a
 * JSON entry plus a downscaled photo file. Nothing leaves the phone.
 */
object CustomForeheadStore {
    /** At most this many custom faces are mixed into one game. */
    const val GAMES_PER_CUSTOM = 3
    private const val KEY_WAIT = "custom.gamesSinceShown"
    private const val MIX_IN_KEY = "customForeheadzMixIn"

    private val json = Json { ignoreUnknownKeys = true }
    private lateinit var dir: File

    private val _items = MutableStateFlow<List<CustomForehead>>(emptyList())

    /** The player's faces, newest first. */
    val items: StateFlow<List<CustomForehead>> = _items.asStateFlow()

    private val _mixIn = MutableStateFlow(true)

    /** When on, custom faces are mixed into Single Player and Head to Head. */
    val mixIn: StateFlow<Boolean> = _mixIn.asStateFlow()

    private lateinit var prefs: SharedPreferences

    /** Games started since one of your own faces was last shown. */
    fun countGame() = prefs.edit().putInt(KEY_WAIT, prefs.getInt(KEY_WAIT, 0) + 1).apply()
    fun markShown() = prefs.edit().putInt(KEY_WAIT, 0).apply()
    val isDue: Boolean get() = prefs.getInt(KEY_WAIT, 0) >= GAMES_PER_CUSTOM

    fun init(context: Context) {
        if (::dir.isInitialized) return
        prefs = context.getSharedPreferences("foreheadz", Context.MODE_PRIVATE)
        dir = File(context.filesDir, "custom_foreheadz").apply { mkdirs() }
        val mix = context.getSharedPreferences("foreheadz", Context.MODE_PRIVATE)
            .getBoolean(MIX_IN_KEY, true)
        _mixIn.value = mix
        _items.value = runCatching {
            val index = File(dir, "foreheadz.json")
            if (!index.exists()) return@runCatching emptyList()
            json.decodeFromString(ListSerializer(CustomForehead.serializer()), index.readText())
                .filter { photoFile(it.id).exists() }
        }.getOrDefault(emptyList())
    }

    fun photoFile(id: String): File = File(dir, "$id.jpg")

    /** Faces the round picker may use right now (empty when the toggle is off). */
    val playable: List<Celebrity>
        get() = if (_mixIn.value) _items.value.map { it.toCelebrity(photoFile(it.id).absolutePath) } else emptyList()

    fun setMixIn(context: Context, value: Boolean) {
        _mixIn.value = value
        context.getSharedPreferences("foreheadz", Context.MODE_PRIVATE)
            .edit().putBoolean(MIX_IN_KEY, value).apply()
        RoundProvider.refreshCustoms()
    }

    /** Decodes the stored photo, sized for a [side] square preview. */
    fun photo(id: String, side: Int = 720): Bitmap? = runCatching {
        val file = photoFile(id) ?: return@runCatching null
        if (!file.exists()) return@runCatching null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= side) sample *= 2
        BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    }.getOrNull()

    /** Adds or updates a face. Pass [photo] when it is new or was replaced. */
    suspend fun save(item: CustomForehead, photo: Bitmap?): Boolean = withContext(Dispatchers.IO) {
        if (photo != null) {
            val scaled = CustomForehead.downscale(photo)
            val ok = runCatching {
                photoFile(item.id).outputStream().use { scaled.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            }.isSuccess
            if (!ok) {
                Log.i("CustomForeheadz", "Photo save failed for ${item.id}")
                return@withContext false
            }
        }
        val current = _items.value.toMutableList()
        val index = current.indexOfFirst { it.id == item.id }
        if (index >= 0) current[index] = item else current.add(0, item)
        _items.value = current
        persist()
        PortraitService.forget("custom-${item.id}")
        true
    }

    suspend fun delete(item: CustomForehead) = withContext(Dispatchers.IO) {
        _items.value = _items.value.filterNot { it.id == item.id }
        runCatching { photoFile(item.id).delete() }
        persist()
        PortraitService.forget("custom-${item.id}")
    }

    private fun persist() {
        runCatching {
            File(dir, "foreheadz.json").writeText(
                json.encodeToString(ListSerializer(CustomForehead.serializer()), _items.value),
            )
        }.onFailure { Log.i("CustomForeheadz", "Index save failed: ${it.message}") }
    }
}
