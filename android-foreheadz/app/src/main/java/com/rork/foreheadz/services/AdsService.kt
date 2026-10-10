package com.rork.foreheadz.services

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * AdMob: frequency-capped interstitials between games and rewarded videos that grant an
 * extra life or free coins (limited per day). Google's official TEST unit ids are wired
 * up — replace them (and the app id in AndroidManifest.xml) with your own before release.
 */
object AdsService {
    private const val INTERSTITIAL_UNIT = "ca-app-pub-3940256099942544/1033173712"
    private const val REWARDED_UNIT = "ca-app-pub-3940256099942544/5224354917"
    private const val INTERSTITIAL_EVERY_GAMES = 2
    private const val INTERSTITIAL_COOLDOWN_MS = 90_000L
    const val EXTRA_LIVES_PER_DAY = 2

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var appContext: Context
    private lateinit var prefs: SharedPreferences
    private var isReady = false
    private var interstitial: InterstitialAd? = null
    private var rewarded: RewardedAd? = null
    private var gamesSinceAd = 0
    private var lastAdAt = 0L

    private val _extraLivesUsedToday = MutableStateFlow(0)
    val extraLivesUsedToday: StateFlow<Int> = _extraLivesUsedToday.asStateFlow()

    fun initialize(context: Context) {
        if (isReady) return
        appContext = context.applicationContext
        prefs = appContext.getSharedPreferences("foreheadz_ads", Context.MODE_PRIVATE)
        refreshDailyCount()
        scope.launch(Dispatchers.IO) {
            runCatching {
                MobileAds.initialize(appContext) {
                    scope.launch {
                        isReady = true
                        preloadInterstitial()
                        preloadRewarded()
                    }
                }
            }.onFailure { Log.w("Ads", "AdMob failed to start; ads disabled") }
        }
    }

    val extraLivesLeftToday: Int
        get() = (EXTRA_LIVES_PER_DAY - _extraLivesUsedToday.value).coerceAtLeast(0)

    /** True when daily rewards remain and a video is ready (or Remove Ads claims it instantly). */
    val canOfferExtraLife: Boolean
        get() = extraLivesLeftToday > 0 && (StoreService.state.value.hasRemoveAds || rewarded != null)

    /** Plays the rewarded video; `completion(true)` only if the reward was earned. */
    fun showRewardedForExtraLife(completion: (Boolean) -> Unit) {
        refreshDailyCount()
        if (StoreService.state.value.hasRemoveAds) {
            recordExtraLifeUsed()
            completion(true)
            return
        }
        val ad = rewarded
        val activity = ActivityHolder.current
        if (!canOfferExtraLife || ad == null || activity == null) {
            completion(false)
            return
        }
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = finishRewarded(earned, completion)
            override fun onAdFailedToShowFullScreenContent(error: AdError) = finishRewarded(false, completion)
        }
        ad.show(activity) { earned = true }
    }

    private fun finishRewarded(earned: Boolean, completion: (Boolean) -> Unit) {
        lastAdAt = System.currentTimeMillis()
        if (earned) recordExtraLifeUsed()
        rewarded = null
        preloadRewarded()
        completion(earned)
    }

    /** True when a rewarded video is loaded and ready to present. */
    val hasRewardedReady: Boolean
        get() = rewarded != null

    /** True when coin videos remain and a video is ready (or Remove Ads claims instantly). */
    val canWatchForCoins: Boolean
        get() = CoinService.canWatchForCoins

    /** Plays the rewarded video for coins; `completion(true)` only if the reward was earned. */
    fun showRewardedForCoins(completion: (Boolean) -> Unit) {
        CoinService.refreshDailyCounters()
        // Remove Ads owners claim the coins instantly — no video.
        if (StoreService.state.value.hasRemoveAds) {
            if (CoinService.coinVideosLeftToday <= 0) {
                completion(false)
                return
            }
            CoinService.recordCoinVideoUsed()
            CoinService.earn(CoinEconomy.COINS_PER_VIDEO)
            completion(true)
            return
        }
        val ad = rewarded
        val activity = ActivityHolder.current
        if (CoinService.coinVideosLeftToday <= 0 || ad == null || activity == null) {
            completion(false)
            return
        }
        var earned = false
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = finishCoinRewarded(earned, completion)
            override fun onAdFailedToShowFullScreenContent(error: AdError) = finishCoinRewarded(false, completion)
        }
        ad.show(activity) { earned = true }
    }

    private fun finishCoinRewarded(earned: Boolean, completion: (Boolean) -> Unit) {
        lastAdAt = System.currentTimeMillis()
        if (earned) {
            CoinService.recordCoinVideoUsed()
            CoinService.earn(CoinEconomy.COINS_PER_VIDEO)
        }
        rewarded = null
        preloadRewarded()
        completion(earned)
    }

    /** Resets the daily counter when the day has rolled over. */
    fun refreshDailyCount() {
        if (!::prefs.isInitialized) return
        val today = dayKey()
        _extraLivesUsedToday.value = if (prefs.getString("extraLife.lastDate", null) == today) {
            prefs.getInt("extraLife.usedCount", 0)
        } else 0
    }

    private fun recordExtraLifeUsed() {
        if (!::prefs.isInitialized) return
        refreshDailyCount()
        val used = _extraLivesUsedToday.value + 1
        _extraLivesUsedToday.value = used
        prefs.edit().putInt("extraLife.usedCount", used).putString("extraLife.lastDate", dayKey()).apply()
    }

    private fun dayKey(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    /** Counts a finished game towards the interstitial frequency cap. */
    fun registerGameOver() {
        gamesSinceAd++
    }

    /** Shows an interstitial if the cap allows, then runs [action] — immediately when no ad shows. */
    fun maybeShowInterstitial(action: () -> Unit) {
        if (StoreService.state.value.hasRemoveAds) return action()
        val cooled = System.currentTimeMillis() - lastAdAt >= INTERSTITIAL_COOLDOWN_MS
        val ad = interstitial
        val activity = ActivityHolder.current
        if (gamesSinceAd < INTERSTITIAL_EVERY_GAMES || !cooled || ad == null || activity == null) return action()
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = finishInterstitial(action)
            override fun onAdFailedToShowFullScreenContent(error: AdError) = finishInterstitial(action)
        }
        ad.show(activity)
    }

    private fun finishInterstitial(action: () -> Unit) {
        lastAdAt = System.currentTimeMillis()
        gamesSinceAd = 0
        interstitial = null
        preloadInterstitial()
        action()
    }

    private fun preloadInterstitial() {
        if (!isReady) return
        InterstitialAd.load(appContext, INTERSTITIAL_UNIT, AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
            override fun onAdLoaded(ad: InterstitialAd) {
                interstitial = ad
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                Log.i("Ads", "Interstitial failed to load: ${error.code}")
            }
        })
    }

    private fun preloadRewarded() {
        if (!isReady) return
        RewardedAd.load(appContext, REWARDED_UNIT, AdRequest.Builder().build(), object : RewardedAdLoadCallback() {
            override fun onAdLoaded(ad: RewardedAd) {
                rewarded = ad
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                Log.i("Ads", "Rewarded failed to load: ${error.code}")
            }
        })
    }
}
