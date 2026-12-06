package com.rork.foreheadz.model

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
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
) {
    /** The playable form used by the round picker and the forehead card. */
    fun toCelebrity(imagePath: String): Celebrity = Celebrity(
        id = "custom-$id",
        name = name,
        imageUrl = imagePath,
        hints = clues,
        hintPool = emptyList(),
        category = "custom",
        gender = null,
        difficulty = null,
        maskHeight = (1 - visibleFraction) * 100,
        imageVersion = 0,
        pack = null,
        isCustom = true,
        cropOffset = cropOffset,
    )

    companion object {
        val VISIBLE_RANGE = 0.2..0.75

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

        /** Draws the square forehead card image: the photo scaled to cover a square, with the
         *  crop window placed [offset] of the way down the overflow. */
        fun renderSquare(image: Bitmap, offset: Double, side: Int = 720): Bitmap {
            val width = image.width.toFloat()
            val height = image.height.toFloat()
            if (width <= 0 || height <= 0) return image
            val scale = side / min(width, height)
            val drawWidth = width * scale
            val drawHeight = height * scale
            val clamped = offset.coerceIn(0.0, 1.0).toFloat()
            val left = (side - drawWidth) / 2
            val top = (side - drawHeight) * clamped
            val output = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888)
            Canvas(output).apply {
                drawColor(0xFF0F0A1F.toInt())
                drawBitmap(image, null, RectF(left, top, left + drawWidth, top + drawHeight), Paint(Paint.FILTER_BITMAP_FLAG))
            }
            return output
        }
    }
}
