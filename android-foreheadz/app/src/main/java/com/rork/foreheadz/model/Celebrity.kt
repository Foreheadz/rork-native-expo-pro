package com.rork.foreheadz.model

import android.net.Uri
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A guessable celebrity, mirroring the Base44 `Celebrity` entity. */
data class Celebrity(
    val id: String,
    val name: String,
    val imageUrl: String,
    /** Four progressively easier hints. */
    val hints: List<String>,
    /** Pool of up to 20 progressively easier hints (admin feed only). Empty = fall back to [hints]. */
    val hintPool: List<String>,
    val category: String?,
    val gender: String?,
    val difficulty: String?,
    /** Percentage of the image hidden from the bottom (0–100). */
    val maskHeight: Double,
    /** Version 1 matches the bundled copy; higher means the image was replaced. */
    val imageVersion: Int,
    /** Purchasable pack id from the admin feed. Null = free content or bundled copy. */
    val pack: String?,
    /** True for a player-made forehead from My Foreheadz (photo stored on the phone). */
    val isCustom: Boolean = false,
    /** Vertical position (0 top … 1 bottom) of the square crop window inside a custom photo. */
    val cropOffset: Double = 0.05,
    /** Horizontal position (0 left … 1 right) of the crop window inside a custom photo. */
    val cropX: Double = 0.5,
    /** Zoom past "cover the square" for a custom photo (1 … 3). */
    val cropZoom: Double = 1.0,
)

/** Raw feed row. Every field is optional so a partially filled row never breaks decoding. */
@Serializable
data class CelebrityRecord(
    val id: String? = null,
    val name: String? = null,
    @SerialName("image_url") val imageUrl: String? = null,
    val hints: List<String>? = null,
    @SerialName("hint_pool") val hintPool: List<String>? = null,
    val category: String? = null,
    val gender: String? = null,
    val difficulty: String? = null,
    val maskHeight: Double? = null,
    @SerialName("in_game") val inGame: Boolean? = null,
    val pack: String? = null,
) {
    /** Returns a playable celebrity, or null when the row is inactive or incomplete. */
    fun toCelebrity(): Celebrity? {
        if (inGame == false) return null
        val trimmed = name?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        val raw = imageUrl?.takeIf { it.isNotBlank() } ?: return null
        val version = runCatching { Uri.parse(raw).getQueryParameter("v")?.toIntOrNull() }.getOrNull() ?: 0
        return Celebrity(
            id = id ?: trimmed,
            name = trimmed,
            imageUrl = raw,
            hints = hints.orEmpty(),
            hintPool = hintPool.orEmpty(),
            category = category,
            gender = gender,
            difficulty = difficulty,
            maskHeight = maskHeight ?: 65.0,
            imageVersion = version,
            pack = pack,
        )
    }
}
