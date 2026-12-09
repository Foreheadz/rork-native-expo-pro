package com.rork.foreheadz.services

import android.content.Context
import android.content.SharedPreferences
import com.rork.foreheadz.model.Pack
import com.rork.foreheadz.model.PackCatalog

/**
 * Decides when a solo game deals one "sneak peek" round from a pack the player
 * doesn't own. Kept rare on purpose: never in the first 5 rounds, at most one
 * per game, about one game in three and never two games in a row, none in a
 * player's first 3 games, and a 3-day pause after 3 "Not now" taps in a row.
 */
object SneakPeekPolicy {
    /** The first round a peek may land on (0-based, so round 6 of the game at the earliest). */
    const val MIN_ROUND_INDEX = 5
    /** The first games never show one, so new players see the free game first. */
    private const val FIRST_GAMES_FREE = 3
    /** Share of eligible games that get a peek. */
    private const val CHANCE = 1.0 / 3.0
    /** Consecutive "Not now" taps that pause peeks. */
    private const val DECLINE_LIMIT = 3
    /** How long the pause lasts. */
    private const val PAUSE_MS = 3L * 24 * 60 * 60 * 1000

    private const val KEY_GAMES = "sneak.gamesStarted"
    private const val KEY_LAST_SHOWN_GAME = "sneak.lastShownGame"
    private const val KEY_DECLINED = "sneak.declinedStreak"
    private const val KEY_PAUSED_UNTIL = "sneak.pausedUntil"
    private const val KEY_LAST_PACK = "sneak.lastPack"
    private const val KEY_FORCE_NEXT_GAME = "sneak.forceNextGame"

    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences("foreheadz", Context.MODE_PRIVATE)
    }

    private inline fun <T> withPrefs(default: T, block: (SharedPreferences) -> T): T =
        prefs?.let(block) ?: default

    /** Rolls whether this game may include a peek. Called once when a solo game
     *  that allows peeks starts; the provider honors the answer for the whole game. */
    fun planGame(): Boolean = withPrefs(false) { p ->
        val games = p.getInt(KEY_GAMES, 0) + 1
        p.edit().putInt(KEY_GAMES, games).apply()
        // Testing-only: the force switch makes the next eligible solo game deal a peek.
        if (p.getBoolean(KEY_FORCE_NEXT_GAME, false)) {
            p.edit().putBoolean(KEY_FORCE_NEXT_GAME, false).apply()
            return@withPrefs true
        }
        val paused = p.getLong(KEY_PAUSED_UNTIL, 0L) > System.currentTimeMillis()
        val planned = games > FIRST_GAMES_FREE &&
            p.getInt(KEY_LAST_SHOWN_GAME, -1) != games - 1 &&
            !paused &&
            Math.random() < CHANCE
        planned
    }

    /** The pack the peek introduces: one the player doesn't own, rotating off the
     *  last pack shown so they meet a different pack each time. Null when they own all. */
    fun packToShow(ownedPacks: Set<String>): Pack? {
        val unowned = PackCatalog.packs.filter { it.id !in ownedPacks }
        if (unowned.isEmpty()) return null
        val last = prefs?.getString(KEY_LAST_PACK, null)
        val rotated = unowned.filter { it.id != last }
        return (rotated.ifEmpty { unowned }).randomOrNull()
    }

    fun recordShown(packId: String) {
        withPrefs(Unit) { p ->
            p.edit()
                .putInt(KEY_LAST_SHOWN_GAME, p.getInt(KEY_GAMES, 0))
                .putString(KEY_LAST_PACK, packId)
                .apply()
        }
    }

    fun recordDeclined() {
        withPrefs(Unit) { p ->
            val streak = p.getInt(KEY_DECLINED, 0) + 1
            val edit = p.edit().putInt(KEY_DECLINED, streak)
            if (streak >= DECLINE_LIMIT) {
                edit.putLong(KEY_PAUSED_UNTIL, System.currentTimeMillis() + PAUSE_MS)
                    .putInt(KEY_DECLINED, 0)
            }
            edit.apply()
        }
    }

    fun recordPurchase() {
        withPrefs(Unit) { p ->
            p.edit().putInt(KEY_DECLINED, 0).putLong(KEY_PAUSED_UNTIL, 0L).apply()
        }
    }

    /** Testing-only (debug + TestFlight): what the store screen's switch shows. */
    fun isForceNextGame(): Boolean = withPrefs(false) { it.getBoolean(KEY_FORCE_NEXT_GAME, false) }

    /** Testing-only: force the next eligible solo game to deal a sneak peek. */
    fun setForceNextGame(on: Boolean) {
        withPrefs(Unit) { it.edit().putBoolean(KEY_FORCE_NEXT_GAME, on).apply() }
    }
}
