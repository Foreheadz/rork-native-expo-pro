package com.rork.foreheadz.model

import kotlinx.serialization.Serializable

/** One shared Daily Challenge face: the same forehead for every player on the same UTC day. */
@Serializable
data class DailyFace(
    val date: String,
    val day: Int,
    val name: String? = null,
)

/** One finished Daily Challenge attempt, kept as local history. */
@Serializable
data class DailyRecord(
    val dayKey: String,
    val day: Int,
    val faceName: String,
    val score: Int,
    val solved: Boolean,
    /** Seconds from reveal to answer (a full round on a miss or timeout). */
    val reactionSeconds: Double,
    val playedAtMillis: Long,
)
