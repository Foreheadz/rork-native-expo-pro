package com.rork.foreheadz.services

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.core.content.FileProvider
import com.rork.foreheadz.model.CustomForehead
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Packages one of the player's Foreheadz into a single `.foreheadz` file, byte-compatible
 * with the iPhone app's ForeheadShare, so faces travel both ways over Mail, WhatsApp,
 * Drive or Quick Share. No server: the file carries the photo, name and clues together.
 */
object ForeheadShare {
    const val FILE_EXTENSION = "foreheadz"
    private const val FORMAT_VERSION = 1
    private const val MAX_PHOTO_SIDE = 1000
    private const val JPEG_QUALITY = 80
    /** Shared files are small JSON; anything far larger is not ours. */
    private const val MAX_FILE_BYTES = 15L * 1024 * 1024
    private val unsafeFilenameChars = "/\\?%*|\"<>:".toSet()

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = true
        encodeDefaults = true
    }

    /** Same keys as the iOS Payload; `photoData` is base64 JPEG, as Swift's JSONEncoder writes Data. */
    @Serializable
    private data class Payload(
        val format: Int,
        val name: String,
        val clues: List<String>,
        val visibleFraction: Double,
        val cropOffset: Double,
        val cropX: Double = 0.5,
        val zoom: Double = 1.0,
        val gender: String? = null,
        val photoData: String,
    )

    /** Writes the share file into cache/share/ and returns it, or null when the photo is missing. */
    suspend fun file(context: Context, item: CustomForehead): File? = withContext(Dispatchers.IO) {
        runCatching {
            val photo = CustomForeheadStore.photoFile(item.id)
            if (!photo.exists()) return@runCatching null
            val bitmap = BitmapFactory.decodeFile(photo.absolutePath) ?: return@runCatching null
            val scaled = CustomForehead.downscale(bitmap, MAX_PHOTO_SIDE)
            val jpeg = ByteArrayOutputStream().use {
                scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
                it.toByteArray()
            }
            val payload = Payload(
                format = FORMAT_VERSION,
                name = item.name,
                clues = item.clues,
                visibleFraction = item.visibleFraction,
                cropOffset = item.cropOffset,
                cropX = item.cropX,
                zoom = item.zoom,
                gender = item.gender,
                photoData = Base64.encodeToString(jpeg, Base64.NO_WRAP),
            )
            val dir = File(context.cacheDir, "share").apply {
                deleteRecursively()
                mkdirs()
            }
            val file = File(dir, "${safeFilename(item.name)}.$FILE_EXTENSION")
            file.writeText(json.encodeToString(Payload.serializer(), payload))
            file
        }.onFailure { Log.i("ForeheadShare", "Share write failed: ${it.message}") }.getOrNull()
    }

    /** Opens the Android share sheet with the forehead's file. */
    suspend fun share(context: Context, item: CustomForehead): Boolean {
        val file = file(context, item) ?: return false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/octet-stream"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${item.name} — a Foreheadz face")
            putExtra(
                Intent.EXTRA_TEXT,
                "Open this in Foreheadz to add ${item.name} to your games.",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, "Share ${item.name}").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(chooser) }.isSuccess
    }

    /**
     * Reads a shared file. The forehead comes back with a fresh id, so importing never
     * overwrites one of the recipient's own Foreheadz.
     */
    fun read(bytes: ByteArray): Pair<CustomForehead, Bitmap>? = runCatching {
        val payload = json.decodeFromString(Payload.serializer(), bytes.decodeToString())
        if (payload.format != FORMAT_VERSION) return@runCatching null
        val name = payload.name.trim()
        if (name.isEmpty()) return@runCatching null
        val jpeg = Base64.decode(payload.photoData, Base64.DEFAULT)
        val photo = BitmapFactory.decodeByteArray(jpeg, 0, jpeg.size) ?: return@runCatching null
        val item = CustomForehead(
            id = UUID.randomUUID().toString().uppercase(),
            name = name.take(24),
            clues = payload.clues,
            visibleFraction = payload.visibleFraction.coerceIn(CustomForehead.VISIBLE_RANGE),
            cropOffset = payload.cropOffset.coerceIn(0.0, 1.0),
            updatedAt = System.currentTimeMillis(),
            cropX = payload.cropX.coerceIn(0.0, 1.0),
            zoom = payload.zoom.coerceIn(CustomForehead.ZOOM_RANGE),
            gender = payload.gender?.takeIf { it == "male" || it == "female" },
        )
        item to photo
    }.onFailure { Log.i("ForeheadShare", "Not a Foreheadz file: ${it.message}") }.getOrNull()

    /** Reads a content:// or file:// URI another app handed us. */
    fun read(context: Context, uri: Uri): Pair<CustomForehead, Bitmap>? = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(64 * 1024)
            var total = 0L
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                total += n
                if (total > MAX_FILE_BYTES) return@runCatching null
                out.write(buffer, 0, n)
            }
            out.toByteArray()
        } ?: return@runCatching null
        read(bytes)
    }.getOrNull()

    private fun safeFilename(name: String): String {
        val replaced = name.map { if (it in unsafeFilenameChars) '-' else it }.joinToString("")
        val safe = replaced.take(32).trim()
        return safe.ifEmpty { "Forehead" }
    }
}

/**
 * Bridges "a .foreheadz file was opened" intents to the UI: the activity hands over the URI,
 * this reads it off the main thread, and the nav graph shows the import confirmation.
 */
object ForeheadImport {
    data class Incoming(val item: CustomForehead, val photo: Bitmap)

    enum class Notice { Added, Invalid }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _pending = MutableStateFlow<Incoming?>(null)
    /** A forehead awaiting the player's confirmation. */
    val pending: StateFlow<Incoming?> = _pending.asStateFlow()

    private val _notice = MutableStateFlow<Notice?>(null)
    /** A short banner after an import (added, or the file couldn't be read). */
    val notice: StateFlow<Notice?> = _notice.asStateFlow()

    private val _openRequests = MutableStateFlow(0)
    /** Bumps when My Foreheadz should open to show a newly added face. */
    val openRequests: StateFlow<Int> = _openRequests.asStateFlow()
    private var handledOpens = 0

    fun receive(context: Context, uri: Uri) {
        val app = context.applicationContext
        scope.launch {
            val shared = withContext(Dispatchers.IO) { ForeheadShare.read(app, uri) }
            if (shared == null) {
                _notice.value = Notice.Invalid
            } else {
                _pending.value = Incoming(shared.first, shared.second)
            }
        }
    }

    fun confirm() {
        val incoming = _pending.value ?: return
        _pending.value = null
        scope.launch {
            val ok = CustomForeheadStore.save(incoming.item, incoming.photo)
            if (ok) {
                RoundProvider.refreshCustoms()
                Haptics.success()
                _notice.value = Notice.Added
                _openRequests.value += 1
            } else {
                _notice.value = Notice.Invalid
            }
        }
    }

    fun cancel() {
        _pending.value = null
    }

    fun clearNotice() {
        _notice.value = null
    }

    /** True once per outstanding "open My Foreheadz" request. */
    @Synchronized
    fun consumeOpen(): Boolean {
        val current = _openRequests.value
        if (current <= handledOpens) return false
        handledOpens = current
        return true
    }
}
