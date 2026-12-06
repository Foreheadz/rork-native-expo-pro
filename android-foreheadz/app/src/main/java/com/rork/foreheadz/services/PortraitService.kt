package com.rork.foreheadz.services

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.Log
import android.util.LruCache
import androidx.compose.ui.graphics.asImageBitmap
import com.rork.foreheadz.model.Celebrity
import com.rork.foreheadz.model.CustomForehead
import com.rork.foreheadz.model.Portrait
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import java.io.File
import kotlin.math.min

/**
 * Loads forehead images bundled in the app (pre-cropped 720px squares). Celebrities added
 * later fall back to a one-time download that is cached on disk. Call from the main thread.
 */
object PortraitService {
    private const val SIDE = 720
    /** Softened copies are stored smaller — blur hides the detail anyway. */
    private const val BLUR_SIDE = 360
    private var appContext: Context? = null
    private val cache = LruCache<String, Portrait>(40)
    private val inFlight = HashMap<String, Deferred<Portrait?>>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    suspend fun portrait(celebrity: Celebrity): Portrait? {
        val key = celebrity.id
        cache.get(key)?.let { return it }
        inFlight[key]?.let { return it.await() }
        val visible = (1 - celebrity.maskHeight / 100).coerceIn(0.15, 0.8)
        val task = scope.async(Dispatchers.IO) {
            val bitmap = if (celebrity.isCustom) {
                loadCustom(celebrity.id, celebrity.cropOffset, celebrity.cropX, celebrity.cropZoom)
            } else {
                // Bundled images match version 1; a regenerated image (v >= 2) must come from the server.
                (if (celebrity.imageVersion <= 1) loadBundled(celebrity.id) else null)
                    ?: loadDisk(celebrity)
                    ?: download(celebrity)
            }
            bitmap?.let {
                it.prepareToDraw()
                Portrait(it.asImageBitmap(), visible, blurCompat(it)?.asImageBitmap())
            }
        }
        inFlight[key] = task
        val result = try { task.await() } finally { inFlight.remove(key) }
        result?.let { cache.put(key, it) }
        return result
    }

    /** Drops a cached portrait (a custom face that was edited or deleted). */
    fun forget(id: String) {
        cache.remove(id)
    }

    /** A player-made forehead: the photo file on the phone, cropped to the saved square. */
    private fun loadCustom(id: String, offset: Double, x: Double, zoom: Double): Bitmap? = runCatching {
        val file = CustomForeheadStore.photoFile(id.removePrefix("custom-"))
        if (!file.exists()) return@runCatching null
        BitmapFactory.decodeFile(file.absolutePath)?.let { CustomForehead.renderSquare(it, offset, SIDE, x, zoom) }
    }.getOrNull()

    private fun loadBundled(id: String): Bitmap? = runCatching {
        appContext?.assets?.open("foreheads/$id.jpg")?.use { BitmapFactory.decodeStream(it) }
    }.getOrNull()

    private fun diskFile(celebrity: Celebrity): File? = appContext?.let {
        File(File(it.cacheDir, "portraits").apply { mkdirs() }, "${celebrity.id}_v${celebrity.imageVersion}.jpg")
    }

    private fun loadDisk(celebrity: Celebrity): Bitmap? = runCatching {
        diskFile(celebrity)?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
    }.getOrNull()

    private fun download(celebrity: Celebrity): Bitmap? = try {
        val response = Http.get(celebrity.imageUrl, timeoutMs = 20_000)
        val bytes = response.body
        val decoded = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
        decoded?.let { squareTop(it) }?.also { square ->
            diskFile(celebrity)?.outputStream()?.use { square.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        }
    } catch (e: Exception) {
        Log.i("Portraits", "Portrait load failed for ${celebrity.id}")
        null
    }

    /** Matches CSS `object-fit: cover; object-position: center 5%` in a square frame. */
    private fun squareTop(image: Bitmap): Bitmap {
        val width = image.width.toFloat()
        val height = image.height.toFloat()
        if (width <= 0 || height <= 0) return image
        val scale = SIDE / min(width, height)
        val drawWidth = width * scale
        val drawHeight = height * scale
        val left = (SIDE - drawWidth) / 2
        val top = (SIDE - drawHeight) * 0.05f
        val output = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        Canvas(output).apply {
            drawColor(0xFF0F0A1F.toInt())
            drawBitmap(image, null, RectF(left, top, left + drawWidth, top + drawHeight), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        return output
    }

    /** Whole-image blur (downscale → upscale) that works on every Android version. */
    private fun blurCompat(source: Bitmap): Bitmap? = runCatching {
        val tiny = Bitmap.createScaledBitmap(source, BLUR_SIDE / 8, BLUR_SIDE / 8, true)
        Bitmap.createScaledBitmap(tiny, BLUR_SIDE, BLUR_SIDE, true).also { if (it !== tiny) tiny.recycle() }
    }.getOrNull()
}
