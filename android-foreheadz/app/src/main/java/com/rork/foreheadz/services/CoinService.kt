package com.rork.foreheadz.services

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The coin economy: every amount and cost lives here so balance stays fair
 *  and both platforms ship the same numbers. */
object CoinEconomy {
    /** New players start with enough coins to try both power-ups. */
    const val START_BALANCE = 50
    /** Coins for every correct answer in Single Player. */
    const val PER_CORRECT = 2
    /** Extra coins at streak milestones (streak length → coins). */
    val MILESTONE_COINS = mapOf(3 to 5, 5 to 10, 7 to 20)
    /** Once-a-day login bonus. */
    const val DAILY_BONUS = 15
    /** Rewarded video for coins. */
    const val COINS_PER_VIDEO = 25
    const val VIDEOS_PER_DAY = 3
    /** Single Player power-ups. */
    const val TIME_BOOST_COST = 20
    const val TIME_BOOST_SECONDS = 3
    const val EXTRA_LIFE_COST = 60
}

/** A coin bundle sold in the Store (RevenueCat package id → coins granted). */
data class CoinBundle(val id: String, val coins: Int, val fallbackPrice: String, val tag: String?)

object CoinBundles {
    val all = listOf(
        CoinBundle("coins_small", 500, "$0.99", null),
        CoinBundle("coins_medium", 1500, "$2.99", "POPULAR"),
        CoinBundle("coins_large", 4000, "$6.99", "BEST VALUE"),
    )

    fun coinsFor(packageId: String): Int? = all.firstOrNull { it.id == packageId }?.coins
}

/** Player coin wallet, persisted in SharedPreferences. Earned by playing Single Player,
 *  the daily login bonus and rewarded videos; spent on time boosts and extra lives. */
object CoinService {
    private lateinit var prefs: SharedPreferences

    private val _balance = MutableStateFlow(0)
    val balance: StateFlow<Int> = _balance.asStateFlow()

    private val _coinVideosUsedToday = MutableStateFlow(0)
    val coinVideosUsedToday: StateFlow<Int> = _coinVideosUsedToday.asStateFlow()

    private var lastBonusDay: String = ""
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        initialized = true
        prefs = context.applicationContext.getSharedPreferences("foreheadz_coins", Context.MODE_PRIVATE)
        // First launch ever: seed the starter coins.
        if (!prefs.contains("balance")) {
            prefs.edit().putInt("balance", CoinEconomy.START_BALANCE).apply()
        }
        _balance.value = prefs.getInt("balance", 0)
        lastBonusDay = prefs.getString("lastBonusDay", null) ?: ""
        refreshDailyCounters()
    }

    // MARK: - Earning

    /** Adds coins and persists immediately. */
    fun earn(amount: Int) {
        if (amount <= 0) return
        val newBalance = _balance.value + amount
        _balance.value = newBalance
        if (initialized) prefs.edit().putInt("balance", newBalance).apply()
    }

    /** Grants a purchased coin bundle. RevenueCat delivers the transaction once,
     *  so the coins land exactly once too. */
    fun grantBundle(coins: Int) = earn(coins)

    /** Claims the once-a-day login bonus. Returns true when coins were granted. */
    fun claimDailyBonus(): Boolean {
        refreshDailyCounters()
        val today = dayKey()
        if (lastBonusDay == today) return false
        lastBonusDay = today
        if (initialized) prefs.edit().putString("lastBonusDay", today).apply()
        earn(CoinEconomy.DAILY_BONUS)
        return true
    }

    // MARK: - Spending

    fun canAfford(cost: Int): Boolean = balance.value >= cost

    /** Removes coins if affordable. Returns false (and changes nothing) otherwise. */
    fun spend(cost: Int): Boolean {
        if (!canAfford(cost)) return false
        val newBalance = _balance.value - cost
        _balance.value = newBalance
        if (initialized) prefs.edit().putInt("balance", newBalance).apply()
        return true
    }

    // MARK: - Free coin videos

    /** Whether the one-time "+3 seconds" power-up tooltip has been shown. */
    var hasSeenTimeBoostTip: Boolean
        get() = initialized && prefs.getBoolean("timeBoostTipShown", false)
        set(value) {
            if (initialized) prefs.edit().putBoolean("timeBoostTipShown", value).apply()
        }

    val coinVideosLeftToday: Int
        get() = (CoinEconomy.VIDEOS_PER_DAY - _coinVideosUsedToday.value).coerceAtLeast(0)

    /** True when video rewards remain and an ad is ready (or Remove Ads claims instantly). */
    val canWatchForCoins: Boolean
        get() = coinVideosLeftToday > 0 && (StoreService.state.value.hasRemoveAds || AdsService.hasRewardedReady)

    // MARK: - Internals

    /** Resets the daily counter when the day has rolled over. */
    fun refreshDailyCounters() {
        if (!initialized) return
        _coinVideosUsedToday.value = if (prefs.getString("videoLastDay", null) == dayKey()) {
            prefs.getInt("videoUsedCount", 0)
        } else 0
    }

    fun recordCoinVideoUsed() {
        if (!initialized) return
        refreshDailyCounters()
        val used = _coinVideosUsedToday.value + 1
        _coinVideosUsedToday.value = used
        prefs.edit().putInt("videoUsedCount", used).putString("videoLastDay", dayKey()).apply()
    }

    private fun dayKey(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())
}
