package com.rork.foreheadz.services

import android.content.Context
import android.content.SharedPreferences
import com.rork.foreheadz.model.Celebrity
import com.rork.foreheadz.model.ForeheadLook
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Cross-game rotation memory: which faces, looks and hint slices were shown, so nothing
 * repeats until everything else has had a turn. Persists to SharedPreferences as JSON.
 */
object RotationStore {
    private const val KEY = "rotation_state"

    @Serializable
    private data class State(
        val faceQueue: List<String> = emptyList(),
        val looksUsed: Map<String, List<Int>> = emptyMap(),
        val windowsUsed: Map<String, List<Int>> = emptyMap(),
    )

    private val json = Json { ignoreUnknownKeys = true }
    private var prefs: SharedPreferences? = null
    private var state = State()

    fun init(context: Context) {
        prefs = context.getSharedPreferences("foreheadz", Context.MODE_PRIVATE)
        state = prefs?.getString(KEY, null)
            ?.let { runCatching { json.decodeFromString(State.serializer(), it) }.getOrNull() }
            ?: State()
    }

    private fun save() {
        prefs?.edit()
            ?.putString(KEY, runCatching { json.encodeToString(State.serializer(), state) }.getOrNull())
            ?.apply()
    }

    /**
     * Next face from the pool, cycling a persisted queue so every unlocked forehead shows
     * before any repeats. Celebrities not yet queued (new purchases) join straight away.
     */
    fun pickCelebrity(pool: List<Celebrity>): Celebrity? {
        if (pool.isEmpty()) return null
        val poolIds = pool.map { it.id }.toHashSet()
        val faceQueue = state.faceQueue.filter { it in poolIds }
        val queued = faceQueue.toHashSet()
        val missing = pool.filter { it.id !in queued }.map { it.id }.shuffled()
        val queue = faceQueue + missing
        val nextId = queue.firstOrNull() ?: return null
        state = state.copy(faceQueue = queue.drop(1))
        save()
        return pool.first { it.id == nextId }
    }

    /** Next look for a face: both get used before any look repeats. */
    fun nextLook(celebrity: Celebrity): ForeheadLook {
        val all = ForeheadLook.values().map { it.ordinal }
        // Drop saved values from looks that no longer exist (mirrored/closeUp).
        val used = state.looksUsed[celebrity.id].orEmpty().filter { it in all }
        val remaining = all.filter { it !in used }
        val chosen = remaining.ifEmpty { all }.random()
        state = state.copy(
            looksUsed = state.looksUsed + (celebrity.id to if (remaining.isEmpty()) listOf(chosen) else used + chosen),
        )
        save()
        return ForeheadLook.values()[chosen]
    }

    /**
     * A random slice of 4 hints from the pool, every slice getting its turn before a repeat.
     * Returns null when there's no pool — the caller falls back to the stored hints.
     */
    fun hintSlice(celebrity: Celebrity): List<String>? {
        val pool = celebrity.hintPool
        if (pool.size < 4) return null
        val starts = (0..pool.size - 4).toList()
        val used = state.windowsUsed[celebrity.id].orEmpty()
        val remaining = starts.filter { it !in used }
        val start = remaining.ifEmpty { starts }.random()
        state = state.copy(
            windowsUsed = state.windowsUsed + (celebrity.id to if (remaining.isEmpty()) listOf(start) else used + start),
        )
        save()
        return pool.subList(start, start + 4).toList()
    }
}
