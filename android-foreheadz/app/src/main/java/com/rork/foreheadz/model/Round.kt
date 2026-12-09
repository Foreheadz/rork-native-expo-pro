package com.rork.foreheadz.model

import androidx.compose.ui.graphics.ImageBitmap
import java.util.UUID

/** A face-framed square portrait plus how much of it (from the top) shows the forehead.
 *  [blurred] is a pre-softened copy for the Blurred look (null when it couldn't be made). */
class Portrait(val image: ImageBitmap, val visibleFraction: Double, val blurred: ImageBitmap? = null)

/** A look applied to the forehead photo. All four are made on the phone from the same picture. */
enum class ForeheadLook { Original, Mirrored, CloseUp, Blurred }

/** One playable round: the target celebrity, this round's look, the dealt hints,
 *  four options and the portrait. */
class Round(
    val celebrity: Celebrity,
    val look: ForeheadLook,
    /** Hints shown this round: a slice of the hint pool (hardest → easiest), or the stored hints. */
    val hints: List<String>,
    val options: List<String>,
    val portrait: Portrait?,
    val id: String = UUID.randomUUID().toString(),
    /** Set when this round sneak peeks a pack the player doesn't own (solo modes only). */
    val sneakPack: Pack? = null,
)

enum class FlashKind { Correct, Wrong, Timeout }

/** Full-screen feedback after an answer (name only — the face never leaks). */
class AnswerFlash(
    val kind: FlashKind,
    val name: String,
    val points: Int,
    val id: String = UUID.randomUUID().toString(),
)

class StreakMilestone(
    val streak: Int,
    val bonus: Int,
    val id: String = UUID.randomUUID().toString(),
) {
    companion object {
        val BONUSES: Map<Int, Int> = mapOf(3 to 50, 5 to 100, 7 to 150)
    }
}

/** One guess made during a head-to-head turn. */
data class TurnResult(val name: String, val correct: Boolean)
