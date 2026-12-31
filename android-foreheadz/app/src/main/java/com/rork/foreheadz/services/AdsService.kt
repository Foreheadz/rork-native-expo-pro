package com.rork.foreheadz.services

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.RequestConfiguration
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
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
 * extra life (limited per day). Live AdMob units (Android app `~9094513420`).
 */
object AdsService {
    private const val INTERSTITIAL_UNIT = "ca-app-pub-4958212357774413/2108809380"
    private const val REWARDED_UNIT = "ca-app-pub-4958212357774413/5285637060"
    private const val INTERSTITIAL_EVERY_GAMES = 1
    private const val INTERSTITIAL_COOLDOWN_MS = 30_000L
    const val EXTRA_LIVES_PER_DAY = 2

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var appContext: Context
    private lateinit var prefs: SharedPreferences
    private var isReady = false
    private var consentRequested = false
    private var consentInformation: ConsentInformation? = null
    private var interstitial: InterstitialAd? = null
    private var rewarded: RewardedAd? = null
    private var gamesSinceAd = 0
    private var lastAdAt = 0L

    private val _extraLivesUsedToday = MutableStateFlow(0)
    val extraLivesUsedToday: StateFlow<Int> = _extraLivesUsedToday.asStateFlow()

    fun initialize(context: Context) {
        if (isReady || consentRequested) return
        consentRequested = true
        appContext = context.applicationContext
        prefs = appContext.getSharedPreferences("foreheadz_ads", Context.MODE_PRIVATE)
        refreshDailyCount()
        // UMP: gather GDPR consent where required (EU/UK), then only start AdMob
        // if the consent state allows serving ads. Needs an Activity for the form.
        val activity = context as? android.app.Activity ?: ActivityHolder.current
        val consent = UserMessagingPlatform.getConsentInformation(appContext)
        consentInformation = consent
        consent.requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) {
                    startMobileAdsIfAllowed()
                }
            },
            { requestError ->
                Log.w("Ads", "Consent update failed (${requestError.message}); ads may be limited")
                startMobileAdsIfAllowed()
            },
        )
    }

    private fun startMobileAdsIfAllowed() {
        if (isReady) return
        val consent = consentInformation
        if (consent != null && !consent.canRequestAds()) {
            Log.i("Ads", "Consent state disallows ad requests; skipping AdMob init")
            return
        }
        scope.launch(Dispatchers.IO) {
            runCatching {
                // No adult ads: PG-rated or milder only.
                MobileAds.setRequestConfiguration(
                    MobileAds.getRequestConfiguration().toBuilder()
                        .setMaxAdContentRating(RequestConfiguration.MAX_AD_CONTENT_RATING_PG)
                        .build(),
                )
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
        OfferCenter.gameEnded()
    }

    /** Shows an interstitial if the cap allows, then runs [action] — immediately when no ad shows. */
    fun maybeShowInterstitial(action: () -> Unit) {
        if (StoreService.state.value.hasRemoveAds) return action()
        val cooled = System.currentTimeMillis() - lastAdAt >= INTERSTITIAL_COOLDOWN_MS
        val ad = interstitial
        val activity = ActivityHolder.current
        if (gamesSinceAd < INTERSTITIAL_EVERY_GAMES || !cooled || ad == null || activity == null) return action()
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = finishInterstitial { OfferCenter.afterAd(action) }
            override fun onAdFailedToShowFullScreenContent(error: AdError) = finishInterstitial(action)
        }
        ad.show(activity)
    }

    /** Shows an interstitial now if one is loaded and the cooldown allows, ignoring the games counter (Head to Head round boundary). */
    fun showInterstitialNow(action: () -> Unit) {
        if (StoreService.state.value.hasRemoveAds) return action()
        val cooled = System.currentTimeMillis() - lastAdAt >= INTERSTITIAL_COOLDOWN_MS
        val ad = interstitial
        val activity = ActivityHolder.current
        if (!cooled || ad == null || activity == null) return action()
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() = finishInterstitial { OfferCenter.afterAd(action) }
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
