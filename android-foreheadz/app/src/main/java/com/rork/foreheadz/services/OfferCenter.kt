package com.rork.foreheadz.services

import android.content.Context
import android.content.SharedPreferences
import com.rork.foreheadz.model.PackCatalog
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Offer(val id: String) {
    RemoveAds(StoreService.REMOVE_ADS),
    Bundle(StoreService.BUNDLE),
}

/**
 * Decides when the Remove Ads and Everything Bundle pop-ups appear.
 * Remove Ads: right after a full-screen ad closes (not the first ad ever), once a day at most.
 * Bundle: on a game-over screen after a first pack purchase or 10 games, every 3 days at most.
 * One offer per game over (the sneak peek card counts); 3 "Not now"s pause an offer for a week.
 */
object OfferCenter {
    private const val BUNDLE_AFTER_GAMES = 3
    private const val BUNDLE_INTERVAL_MS = 24 * 60 * 60 * 1000
    private const val DECLINE_LIMIT = 3
    private const val PAUSE_MS = 7L * 24 * 60 * 60 * 1000

    private val _current = MutableStateFlow<Offer?>(null)
    val current: StateFlow<Offer?> = _current.asStateFlow()

    private var prefs: SharedPreferences? = null
    private var continuation: (() -> Unit)? = null
    private var offerUsedThisGame = false

    fun init(context: Context) {
        prefs = context.getSharedPreferences("foreheadz_offers", Context.MODE_PRIVATE)
    }

    fun gameEnded() {
        val p = prefs ?: return
        p.edit().putInt("games", p.getInt("games", 0) + 1).apply()
        offerUsedThisGame = false
    }

    /** Call from a game-over screen; cancelling (leaving the screen) drops the offer. */
    suspend fun offerBundleAfterGame(hasSneakPeek: Boolean) {
        if (hasSneakPeek) offerUsedThisGame = true
        delay(1500)
        if (!offerUsedThisGame && _current.value == null && isEligible(Offer.Bundle)) show(Offer.Bundle)
    }

    /** Runs [action] straight away, or after the player closes the Remove Ads offer. */
    fun afterAd(action: () -> Unit) {
        val p = prefs ?: return action()
        val adsSeen = p.getInt("adsSeen", 0) + 1
        p.edit().putInt("adsSeen", adsSeen).apply()
        if (adsSeen <= 1 || offerUsedThisGame || _current.value != null || !isEligible(Offer.RemoveAds)) return action()
        continuation = action
        show(Offer.RemoveAds)
    }

    /** The player now owns the offered item. */
    fun purchased(offer: Offer) {
        if (_current.value != offer) return
        prefs?.edit()?.putInt("${offer.id}.declines", 0)?.apply()
        close()
    }

    fun decline() {
        val offer = _current.value ?: return
        val p = prefs ?: return close()
        val declines = p.getInt("${offer.id}.declines", 0) + 1
        val edit = p.edit()
        if (declines >= DECLINE_LIMIT) {
            edit.putLong("${offer.id}.pausedUntil", System.currentTimeMillis() + PAUSE_MS)
                .putInt("${offer.id}.declines", 0)
        } else {
            edit.putInt("${offer.id}.declines", declines)
        }
        edit.apply()
        close()
    }

    fun isOwned(offer: Offer, state: StoreState): Boolean = when (offer) {
        Offer.RemoveAds -> state.hasRemoveAds
        Offer.Bundle -> state.ownedPacks.size >= PackCatalog.packs.size
    }

    private fun show(offer: Offer) {
        offerUsedThisGame = true
        prefs?.edit()?.putLong("${offer.id}.lastShown", System.currentTimeMillis())?.apply()
        if (offer == Offer.RemoveAds) {
            val today = day(System.currentTimeMillis())
            val count = if (prefs?.getString("removeAds.day", null) == today) (prefs?.getInt("removeAds.count", 0) ?: 0) + 1 else 1
            prefs?.edit()?.putString("removeAds.day", today)?.putInt("removeAds.count", count)?.apply()
        }
        StoreService.clearError()
        _current.value = offer
    }

    private fun close() {
        _current.value = null
        StoreService.clearError()
        val next = continuation
        continuation = null
        next?.invoke()
    }

    private fun isEligible(offer: Offer): Boolean {
        val p = prefs ?: return false
        val state = StoreService.state.value
        val available = state.offerings?.current?.availablePackages?.any { it.identifier == offer.id } == true
        if (!available || isOwned(offer, state)) return false
        val now = System.currentTimeMillis()
        if (p.getLong("${offer.id}.pausedUntil", 0L) > now) return false
        val lastShown = p.getLong("${offer.id}.lastShown", 0L)
        return when (offer) {
            Offer.RemoveAds -> {
                val today = day(now)
                val shownToday = if (p.getString("removeAds.day", null) == today) p.getInt("removeAds.count", 0) else 0
                shownToday < 2
            }
            Offer.Bundle -> (p.getInt("games", 0) >= BUNDLE_AFTER_GAMES || state.ownedPacks.isNotEmpty()) &&
                now - lastShown >= BUNDLE_INTERVAL_MS
        }
    }

    private fun day(time: Long): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(time))
}
