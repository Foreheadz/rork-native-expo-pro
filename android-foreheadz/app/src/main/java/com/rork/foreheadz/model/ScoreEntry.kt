package com.rork.foreheadz.model

import kotlinx.serialization.Serializable
import java.util.UUID

/** A finished single-player game on the local leaderboard. */
@Serializable
data class ScoreEntry(
    val id: String = UUID.randomUUID().toString(),
    val playerName: String,
    val score: Int,
    val correct: Int,
    val mode: String,
    val dateMillis: Long,
) {
    val gameMode: GameMode get() = GameMode.fromRaw(mode)
}
