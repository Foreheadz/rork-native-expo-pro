package com.rork.foreheadz.model

import androidx.compose.ui.graphics.ImageBitmap
import java.util.UUID

/** A face-framed square portrait plus how much of it (from the top) shows the forehead. */
class Portrait(val image: ImageBitmap, val visibleFraction: Double)

/** One playable round: the target celebrity, four options and the portrait. */
class Round(
    val celebrity: Celebrity,
    val options: List<String>,
    val portrait: Portrait?,
    val id: String = UUID.randomUUID().toString(),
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
