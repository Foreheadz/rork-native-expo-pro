package com.rork.foreheadz.services

import com.rork.foreheadz.model.Celebrity
import com.rork.foreheadz.model.Round
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Picks celebrities, builds answer options and keeps a small queue of preloaded rounds
 * so the next forehead appears instantly. Main-thread only.
 */
object RoundProvider {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val used = HashSet<String>()
    private val queue = ArrayDeque<Round>()
    private var fillJob: Job? = null

    /** Playable roster: everything the catalog knows, minus celebrities in unowned packs. */
    private val pool: List<Celebrity>
        get() {
            val all = CelebrityCatalog.celebrities.value
            val owned = StoreService.state.value.ownedPacks
            return all.filter { StoreService.isUnlocked(it, owned) }.ifEmpty { all }
        }

    /** Starts a new game: the same face never repeats within a session. */
    fun beginSession() {
        used.clear()
        used.addAll(queue.map { it.celebrity.name })
        prefetch()
    }

    suspend fun next(): Round? {
        val owned = StoreService.state.value.ownedPacks
        while (queue.isNotEmpty()) {
            val round = queue.removeFirst()
            if (StoreService.isUnlocked(round.celebrity, owned)) {
                prefetch()
                return round
            }
        }
        val round = makeRound()
        prefetch()
        return round
    }

    fun prefetch(target: Int = 3) {
        if (fillJob?.isActive == true) return
        fillJob = scope.launch {
            while (queue.size < target) {
                val round = makeRound() ?: break
                queue.addLast(round)
            }
        }
    }

    /** Retries a couple of times so a single broken image never shows an empty card. */
    private suspend fun makeRound(): Round? {
        var celebrity = pickCelebrity() ?: return null
        var portrait = PortraitService.portrait(celebrity)
        var attempts = 0
        while (portrait == null && attempts < 2) {
            attempts++
            celebrity = pickCelebrity() ?: break
            portrait = PortraitService.portrait(celebrity)
        }
        return Round(celebrity, options(celebrity), portrait)
    }

    private fun pickCelebrity(): Celebrity? {
        val roster = pool
        if (roster.isEmpty()) return null
        var available = roster.filter { it.name !in used }
        if (available.isEmpty()) {
            used.clear()
            used.addAll(queue.map { it.celebrity.name })
            available = roster.filter { it.name !in used }
        }
        val pick = available.randomOrNull() ?: roster.random()
        used.add(pick.name)
        return pick
    }

    /** Wrong options prefer same gender + category, then same gender, then anyone. */
    private fun options(target: Celebrity): List<String> {
        val others = pool.filter { it.name != target.name }
        val sameBoth = others.filter { it.gender == target.gender && it.category == target.category }.shuffled()
        val sameGender = others.filter { it.gender == target.gender && it.category != target.category }.shuffled()
        val rest = others.filter { it.gender != target.gender }.shuffled()
        val wrong = (sameBoth + sameGender + rest).take(3).map { it.name }
        return (listOf(target.name) + wrong).shuffled()
    }
}
