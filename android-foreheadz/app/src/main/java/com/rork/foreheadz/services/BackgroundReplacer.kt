package com.rork.foreheadz.services

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.SegmentationMask
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.hypot

/**
 * Cuts the person out of a photo on the phone (ML Kit selfie segmentation, bundled model) and puts
 * them on the same dark studio backdrop the built-in Foreheadz use: charcoal behind the head, fading
 * to near-black at the edges. Nothing leaves the device.
 */
object BackgroundReplacer {
    /** Backdrop sampled from the bundled portraits: about #1E1E1E behind the head, #080808 at the corners. */
    private const val CENTER = 30f
    private const val EDGE = 8f

    /** The photo on the studio backdrop, or null when no person could be found. */
    suspend fun studioVersion(source: Bitmap): Bitmap? {
        val bitmap = if (source.config == Bitmap.Config.ARGB_8888) source else source.copy(Bitmap.Config.ARGB_8888, false)
        val mask = segment(bitmap) ?: return null
        return withContext(Dispatchers.Default) { composite(bitmap, mask) }
    }

    private suspend fun segment(bitmap: Bitmap): SegmentationMask? {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        val segmenter = Segmentation.getClient(options)
        return try {
            suspendCancellableCoroutine { cont ->
                segmenter.process(InputImage.fromBitmap(bitmap, 0))
                    .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                    .addOnFailureListener { if (cont.isActive) cont.resume(null) }
            }
        } catch (_: Throwable) {
            null
        } finally {
            segmenter.close()
        }
    }

    private fun composite(bitmap: Bitmap, mask: SegmentationMask): Bitmap? {
        val w = bitmap.width
        val h = bitmap.height
        val mw = mask.width
        val mh = mask.height
        val buffer = mask.buffer.apply { rewind() }.asFloatBuffer()
        val confidences = FloatArray(mw * mh).also { buffer.get(it) }
        if (confidences.average() < 0.04) return null

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val cx = w / 2f
        val cy = h * 0.42f
        val radius = maxOf(w, h) * 0.72f
        for (y in 0 until h) {
            val my = (y * mh / h).coerceIn(0, mh - 1)
            for (x in 0 until w) {
                val mx = (x * mw / w).coerceIn(0, mw - 1)
                val a = confidences[my * mw + mx].coerceIn(0f, 1f)
                val t = (hypot(x - cx, y - cy) / radius).coerceIn(0f, 1f)
                val bg = CENTER + (EDGE - CENTER) * t
                val p = pixels[y * w + x]
                val r = ((p shr 16) and 0xFF) * a + bg * (1 - a)
                val g = ((p shr 8) and 0xFF) * a + bg * (1 - a)
                val b = (p and 0xFF) * a + bg * (1 - a)
                pixels[y * w + x] = (0xFF shl 24) or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }
}
