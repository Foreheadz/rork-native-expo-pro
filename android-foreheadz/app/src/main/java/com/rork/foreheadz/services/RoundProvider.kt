package com.rork.foreheadz.services

import com.rork.foreheadz.model.Celebrity
import com.rork.foreheadz.model.PackCatalog
import com.rork.foreheadz.model.Round
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Picks celebrities (no-repeat via [RotationStore]), builds answer options and keeps a small
 * queue of preloaded rounds so the next forehead appears instantly. Main-thread only.
 */
object RoundProvider {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val queue = ArrayDeque<Round>()
    private var fillJob: Job? = null
    /** True while this game is due one of the player's own faces and hasn't had it. */
    private var customDue = false
    /** Earliest round (0-based) that face may appear: never in the first 5. */
    private var customRound = 5
    private var gameRounds = 0

    /** Sneak peek state for the current game (see [SneakPeekPolicy]). */
    private var sneakPlanned = false
    private var sneakDealt = false
    /** Rounds handed to gameplay this session, so makeRound knows each round's position. */
    private var dealt = 0

    /** The player's own faces, when the mix-in toggle is on. */
    private val customPool: List<Celebrity> get() = CustomForeheadStore.playable

    /** The toggle changed or faces were edited: drop queued custom rounds and the per-game count. */
    fun refreshCustoms() {
        queue.removeAll { it.celebrity.isCustom }
        customDue = CustomForeheadStore.isDue
    }

    /** Playable roster: everything the catalog knows, minus celebrities in unowned packs. */
    private val pool: List<Celebrity>
        get() {
            val all = CelebrityCatalog.celebrities.value
            val owned = StoreService.state.value.ownedPacks
            return all.filter { StoreService.isUnlocked(it, owned) }.ifEmpty { all }
        }

    /** Starts a new game. Cross-session no-repeat memory lives in [RotationStore].
     *  Custom rounds left over from an earlier game are dropped so the per-game cap and the
     *  toggle always apply to this game. `sneakPeeks` lets solo modes deal one round from an
     *  unowned pack (never team games). */
    fun beginSession(sneakPeeks: Boolean = false) {
        queue.removeAll { it.celebrity.isCustom }
        CustomForeheadStore.countGame()
        customDue = CustomForeheadStore.isDue
        customRound = (5..7).random()
        gameRounds = 0
        sneakDealt = false
        sneakPlanned = sneakPeeks && SneakPeekPolicy.planGame()
        prefetch()
    }

    suspend fun next(): Round? {
        val owned = StoreService.state.value.ownedPacks
        while (queue.isNotEmpty()) {
            val round = queue.removeFirst()
            // A sneak peek round is from an unowned pack on purpose: hand it out anyway.
            if (round.sneakPack != null || StoreService.isUnlocked(round.celebrity, owned)) {
                countRound(round)
                prefetch()
                return round
            }
        }
        val round = makeRound()
        countRound(round)
        prefetch()
        return round
    }

    private fun countRound(round: Round?) {
        dealt++
        gameRounds++
        // The wait restarts only once the face is really shown.
        if (round?.celebrity?.isCustom == true) CustomForeheadStore.markShown()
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
        if (customDue && gameRounds + queue.size >= customRound) {
            val chosen = customPool.randomOrNull()
            if (chosen != null) {
                customDue = false
                val portrait = PortraitService.portrait(chosen)
                if (portrait != null) {
                    val look = RotationStore.nextLook(chosen)
                    return Round(chosen, look, chosen.hints, customOptions(chosen), portrait)
                }
                customDue = true
            }
        }
        makeSneakPeekRound()?.let { return it }
        var celebrity = RotationStore.pickCelebrity(pool) ?: return null
        var portrait = PortraitService.portrait(celebrity)
        var attempts = 0
        while (portrait == null && attempts < 2) {
            attempts++
            celebrity = RotationStore.pickCelebrity(pool) ?: break
            portrait = PortraitService.portrait(celebrity)
        }
        val look = RotationStore.nextLook(celebrity)
        val hints = RotationStore.hintSlice(celebrity) ?: celebrity.hints
        return Round(celebrity, look, hints, options(celebrity), portrait)
    }

    /** At most one peek per game, never in the first 5 rounds, from a pack the player
     *  doesn't own (see [SneakPeekPolicy]). Falls through to a normal round when the
     *  pack faces can't be dealt. */
    private suspend fun makeSneakPeekRound(): Round? {
        if (!sneakPlanned || sneakDealt || dealt + queue.size < SneakPeekPolicy.MIN_ROUND_INDEX) return null
        val pack = SneakPeekPolicy.packToShow(StoreService.state.value.ownedPacks) ?: return null
        val locked = CelebrityCatalog.celebrities.value.filter { PackCatalog.packContaining(it.name)?.id == pack.id }
        val celebrity = RotationStore.pickCelebrity(locked) ?: return null
        val portrait = PortraitService.portrait(celebrity) ?: return null
        sneakDealt = true
        SneakPeekPolicy.recordShown(pack.id)
        val look = RotationStore.nextLook(celebrity)
        val hints = RotationStore.hintSlice(celebrity) ?: celebrity.hints
        return Round(celebrity, look, hints, options(celebrity), portrait, sneakPack = pack)
    }

    /** Wrong options for a custom face: same-gender faces first, then anyone. */
    private fun customOptions(target: Celebrity): List<String> {
        val customOthers = customPool.filter { it.id != target.id }
        val sameGender = mutableListOf<Celebrity>()
        val rest = mutableListOf<Celebrity>()
        if (target.gender != null) {
            for (other in customOthers) {
                if (other.gender == target.gender) sameGender += other else rest += other
            }
            for (other in pool) {
                val otherSex = AnswerGender.sexOf(other)
                if (otherSex == target.gender) sameGender += other else rest += other
            }
        } else {
            rest += customOthers
            rest += pool
        }
        val wrong = mutableListOf<String>()
        for (tier in listOf(sameGender, rest)) {
            for (name in tier.map { it.name }.shuffled()) {
                val clash = name.equals(target.name, ignoreCase = true) ||
                    wrong.any { it.equals(name, ignoreCase = true) }
                if (!clash) {
                    wrong.add(name)
                    if (wrong.size == 3) break
                }
            }
            if (wrong.size == 3) break
        }
        return (listOf(target.name) + wrong).shuffled()
    }

    /** Wrong options: same gender (cartoons split by girl/boy) + category first, then same gender, then anyone. */
    private fun options(target: Celebrity): List<String> {
        val others = pool.filter { it.name != target.name }
        val wrong = AnswerGender.wrongAnswerTiers(target, others).flatMap { it.shuffled() }.take(3).map { it.name }
        return (listOf(target.name) + wrong).shuffled()
    }
}
