package com.rork.foreheadz.model

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min

/** A forehead the player made: their own photo, name and four clues, saved on the phone. */
@Serializable
data class CustomForehead(
    val id: String,
    val name: String,
    /** Four clues, hardest first. */
    val clues: List<String>,
    /** Share of the square (from the top) that stays visible; the rest fades to hide the face. */
    val visibleFraction: Double,
    /** Vertical position (0 top … 1 bottom) of the square crop window inside the photo. */
    val cropOffset: Double,
    val updatedAt: Long,
    /** Horizontal position (0 left … 1 right) of the crop window; 0.5 is centered. */
    val cropX: Double = 0.5,
    /** How far the photo is zoomed in past "cover the square" (1 … 3). Old foreheadz open at 1×. */
    val zoom: Double = 1.0,
    /** "male" or "female" — keeps wrong answers same-gender. Null = older save, treated as unset. */
    val gender: String? = null,
) {
    /** The playable form used by the round picker and the forehead card. */
    fun toCelebrity(imagePath: String): Celebrity = Celebrity(
        id = "custom-$id",
        name = name,
        imageUrl = imagePath,
        hints = clues,
        hintPool = emptyList(),
        category = "custom",
        gender = gender,
        difficulty = null,
        maskHeight = (1 - visibleFraction) * 100,
        imageVersion = 0,
        pack = null,
        isCustom = true,
        cropOffset = cropOffset,
        cropX = cropX,
        cropZoom = zoom,
    )

    companion object {
        val VISIBLE_RANGE = 0.2..0.75
        val ZOOM_RANGE = 1.0..3.0

        /** Width and height of the photo drawn to cover a [side] square, zoomed in by [zoom]. */
        fun coverSize(width: Float, height: Float, side: Float, zoom: Double): Pair<Float, Float> {
            if (width <= 0 || height <= 0) return side to side
            val scale = side / min(width, height) * zoom.coerceIn(ZOOM_RANGE).toFloat()
            return width * scale to height * scale
        }

        /** Shrinks a picked photo so the long side is at most [maxSide]. */
        fun downscale(image: Bitmap, maxSide: Int = 1400): Bitmap {
            val longSide = max(image.width, image.height)
            if (longSide <= maxSide) return image
            val scale = maxSide.toFloat() / longSide
            return Bitmap.createScaledBitmap(
                image,
                (image.width * scale).toInt().coerceAtLeast(1),
                (image.height * scale).toInt().coerceAtLeast(1),
                true,
            )
        }

        /** Draws the square forehead card image: the photo scaled to cover a square, zoomed in by
         *  [zoom], with the crop window placed [x] across and [offset] down the overflow. */
        fun renderSquare(image: Bitmap, offset: Double, side: Int = 720, x: Double = 0.5, zoom: Double = 1.0): Bitmap {
            val width = image.width.toFloat()
            val height = image.height.toFloat()
            if (width <= 0 || height <= 0) return image
            val (drawWidth, drawHeight) = coverSize(width, height, side.toFloat(), zoom)
            val left = (side - drawWidth) * x.coerceIn(0.0, 1.0).toFloat()
            val top = (side - drawHeight) * offset.coerceIn(0.0, 1.0).toFloat()
            val output = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            Canvas(output).apply {
                drawColor(0xFF0F0A1F.toInt())
                drawBitmap(image, null, RectF(left, top, left + drawWidth, top + drawHeight), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            return output
        }

        /** The finished forehead card as it appears in the game: the square crop with the
         *  same bottom fade, baked onto the card background so a JPEG can carry it. This is
         *  the only image that travels when a forehead is shared — never the full photo. */
        fun renderGameCard(
            image: Bitmap,
            offset: Double,
            visibleFraction: Double,
            side: Int = 1000,
            x: Double = 0.5,
            zoom: Double = 1.0,
        ): Bitmap {
            val square = renderSquare(image, offset, side, x, zoom)
            val visible = visibleFraction.coerceIn(VISIBLE_RANGE).toFloat()
            val fadeStart = (visible - 0.08f).coerceAtLeast(0f) * side
            val fadeEnd = visible * side
            val masked = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(masked)
            val fade = Paint().apply {
                shader = LinearGradient(
                    0f, fadeStart, 0f, fadeEnd,
                    intArrayOf(0xFF000000.toInt(), 0x00000000),
                    null,
                    Shader.TileMode.CLAMP,
                )
            }
            // Same DstIn fade the game card and My Foreheadz tiles draw live:
            // keep the square where the gradient is opaque, fade it out below.
            canvas.drawBitmap(square, 0f, 0f, null)
            fade.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            canvas.drawRect(0f, 0f, side.toFloat(), side.toFloat(), fade)
            // Composite the fade over a solid card background so JPEG keeps the look.
            val out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            Canvas(out).apply {
                drawColor(0xFF0F0A1F.toInt())
                drawBitmap(masked, 0f, 0f, null)
            }
            return out
        }
    }
}
