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
 * with the iPhone app's ForeheadShare, so foreheads travel both ways over Mail, WhatsApp,
 * Drive or Quick Share. No server: the file carries the finished forehead card, name and
 * clues together. Only the forehead as it appears in the game is sent — never the full
 * photo — so the crop values in the file are reset to show that card as-is.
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
            // Only the forehead as it appears in the game travels: the fitted square with
            // the bottom fade baked in, never the whole face. Crop resets because the card
            // is already fitted; the visible fraction still drives the game's fade.
            val card = CustomForehead.renderGameCard(
                bitmap,
                item.cropOffset,
                item.visibleFraction,
                MAX_PHOTO_SIDE,
                item.cropX,
                item.zoom,
            )
            val jpeg = ByteArrayOutputStream().use {
                card.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it)
                it.toByteArray()
            }
            val payload = Payload(
                format = FORMAT_VERSION,
                name = item.name,
                clues = item.clues,
                visibleFraction = item.visibleFraction,
                cropOffset = 0.0,
                cropX = 0.5,
                zoom = 1.0,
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

    /** The finished forehead card as a standalone picture, so messaging and mail apps
     *  show the actual forehead while sending instead of a generic "?" tile for the
     *  data file. Preview only — the .foreheadz file is the one to open in the game. */
    private suspend fun previewFile(context: Context, item: CustomForehead): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                val photo = CustomForeheadStore.photoFile(item.id)
                if (!photo.exists()) return@runCatching null
                val bitmap = BitmapFactory.decodeFile(photo.absolutePath) ?: return@runCatching null
                val card = CustomForehead.renderGameCard(
                    bitmap,
                    item.cropOffset,
                    item.visibleFraction,
                    MAX_PHOTO_SIDE,
                    item.cropX,
                    item.zoom,
                )
                val dir = File(context.cacheDir, "share").apply { mkdirs() }
                val file = File(dir, "${safeFilename(item.name)} forehead preview.jpg")
                file.outputStream().use { card.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
                file
            }.getOrNull()
        }

    /** Opens the Android share sheet with the forehead's file plus its preview picture. */
    suspend fun share(context: Context, item: CustomForehead): Boolean {
        val file = file(context, item) ?: return false
        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        val uris = mutableListOf(uri)
        previewFile(context, item)?.let { preview ->
            uris += FileProvider.getUriForFile(context, authority, preview)
        }
        val clip = android.content.ClipData.newUri(
            context.contentResolver, "Foreheadz forehead", uris.first(),
        )
        uris.drop(1).forEach { clip.addItem(android.content.ClipData.Item(it)) }
        val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "*/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            clipData = clip
            putExtra(Intent.EXTRA_SUBJECT, "${item.name} — a Foreheadz forehead")
            putExtra(
                Intent.EXTRA_TEXT,
                "Click on the share button to add your forehead to the game — this is " +
                    "${item.name}'s forehead in Foreheadz. Open the .foreheadz file in " +
                    "Foreheadz to play it; the picture is just a preview.",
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
            // Keep only the forehead as it appears in the game: the fitted, faded card.
            // A forehead sent from an older build or iPhone still carries its full photo;
            // it is never saved — the face stays with the sender.
            val saved = withContext(Dispatchers.IO) {
                val item = incoming.item
                val card = CustomForehead.renderGameCard(
                    incoming.photo,
                    item.cropOffset,
                    item.visibleFraction,
                    1000,
                    item.cropX,
                    item.zoom,
                )
                item.copy(cropOffset = 0.0, cropX = 0.5, zoom = 1.0) to card
            }
            val ok = CustomForeheadStore.save(saved.first, saved.second)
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
