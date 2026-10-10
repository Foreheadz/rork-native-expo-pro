package com.rork.foreheadz.services

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Build
import android.util.Log
import com.rork.foreheadz.Config
import com.rork.foreheadz.model.Celebrity
import com.rork.foreheadz.model.PackCatalog
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.LogLevel
import com.revenuecat.purchases.Offerings
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.PurchasesException
import com.revenuecat.purchases.PurchasesTransactionException
import com.revenuecat.purchases.awaitLogIn
import com.revenuecat.purchases.awaitLogOut
import com.revenuecat.purchases.awaitOfferings
import com.revenuecat.purchases.awaitPurchase
import com.revenuecat.purchases.awaitRestore
import com.revenuecat.purchases.interfaces.UpdatedCustomerInfoListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import java.util.UUID

/** Snapshot of purchase state shown by the Home and Store screens. */
data class StoreState(
    val hasRemoveAds: Boolean = false,
    val ownedPacks: Set<String> = emptySet(),
    val offerings: Offerings? = null,
    val isLoadingOfferings: Boolean = false,
    val isPurchasing: Boolean = false,
    val isRestoring: Boolean = false,
    /** Friendly reason the store couldn't load. */
    val loadFailureReason: String? = null,
    /** Raw technical reason, shown small so a screenshot pinpoints the cause. */
    val loadFailureDetails: String? = null,
    val errorMessage: String? = null,
    /** True in debug and side-loaded test builds; never for Play Store players. */
    val canResetPurchases: Boolean = false,
    val isResetting: Boolean = false,
    /** True when purchases go through RevenueCat's Test Store (fake, free purchases). */
    val isTestStore: Boolean = false,
)

/**
 * One-time purchases (Remove Ads + celebrity packs) backed by RevenueCat entitlements,
 * same product ids and entitlements as the iOS app.
 */
object StoreService {
    const val REMOVE_ADS = "remove_ads"
    const val BUNDLE = "everything_bundle"
    val PACK_ENTITLEMENTS = listOf(
        "pack_music_1", "pack_music_2", "pack_sports_1", "pack_sports_2",
        "pack_toons", "pack_creators", "pack_movies",
    )
    /** Entitlement ids from before the 2026 repack, kept for grandfathering. */
    private val LEGACY_ALL_PACKS = listOf("pack_music", "pack_sports", "pack_toons", "pack_creators")
    private const val PLAY_STORE = "com.android.vending"
    /** Public Test Store key (safe to embed; RevenueCat only accepts it in debuggable builds). */
    private const val TEST_STORE_KEY_FALLBACK = "test_RxHwCzNwAmrUjZubBtYCiFaKkfm"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(StoreState())
    val state: StateFlow<StoreState> = _state.asStateFlow()
    private var configured = false

    /**
     * Configures RevenueCat. Test Store whenever the build is debuggable (debug builds and
     * store-test-mode builds, see `storeTestMode` in app/build.gradle.kts); Google Play otherwise.
     * RevenueCat refuses the Test Store key in non-debuggable builds, so it can't leak into a release.
     */
    fun start(context: Context) {
        if (configured) return
        val debuggable = (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val fromPlayStore = installerPackage(context) == PLAY_STORE
        val useTestStore = debuggable
        val apiKey = if (useTestStore) {
            Config.EXPO_PUBLIC_REVENUECAT_TEST_API_KEY.ifBlank { TEST_STORE_KEY_FALLBACK }
        } else {
            Config.allValues["EXPO_PUBLIC_REVENUECAT_ANDROID_API_KEY"].orEmpty()
        }
        if (apiKey.isBlank()) {
            Log.i("Store", "RevenueCat Google Play key missing; store disabled")
            _state.update {
                it.copy(
                    loadFailureReason = "Purchases are still being set up. Check back soon.",
                    loadFailureDetails = "Google Play store key not configured yet.",
                )
            }
            return
        }
        try {
            if (useTestStore) Purchases.logLevel = LogLevel.DEBUG
            Purchases.configure(PurchasesConfiguration.Builder(context, apiKey).build())
            configured = true
            Log.i("Store", if (useTestStore) "RevenueCat configured: Test Store" else "RevenueCat configured: Google Play")
        } catch (e: Exception) {
            Log.w("Store", "RevenueCat configure failed")
            _state.update { it.copy(loadFailureReason = "Purchases aren't available in this build.") }
            return
        }
        _state.update { it.copy(canResetPurchases = debuggable || !fromPlayStore, isTestStore = useTestStore) }
        Purchases.sharedInstance.updatedCustomerInfoListener = UpdatedCustomerInfoListener { info -> apply(info) }
        loadOfferings()
    }

    private fun installerPackage(context: Context): String? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getInstallerPackageName(context.packageName)
        }
    }.getOrNull()

    private fun apply(info: CustomerInfo) {
        fun active(id: String) = info.entitlements[id]?.isActive == true
        val owned = PACK_ENTITLEMENTS.filterTo(mutableSetOf()) { active(it) }
        // Grandfathered purchases: the old full packs unlock both of their halves,
        // and the old bundle (or owning all four legacy packs) unlocks every current pack.
        if (active("pack_music")) owned += setOf("pack_music_1", "pack_music_2")
        if (active("pack_sports")) owned += setOf("pack_sports_1", "pack_sports_2")
        if (active(BUNDLE) || LEGACY_ALL_PACKS.all { active(it) }) {
            owned.clear()
            owned += PACK_ENTITLEMENTS
        }
        _state.update { state ->
            state.copy(hasRemoveAds = active(REMOVE_ADS), ownedPacks = owned)
        }
    }

    fun loadOfferings() {
        if (!configured || _state.value.isLoadingOfferings) return
        _state.update { it.copy(isLoadingOfferings = true) }
        scope.launch {
            try {
                val result = Purchases.sharedInstance.awaitOfferings()
                val current = result.current
                _state.update {
                    if (current != null && current.availablePackages.isNotEmpty()) {
                        it.copy(offerings = result, loadFailureReason = null, loadFailureDetails = null)
                    } else {
                        it.copy(
                            offerings = result,
                            loadFailureReason = "Purchases are still being set up. Check back soon.",
                            loadFailureDetails = if (current == null) {
                                "No current offering returned (${result.all.size} offerings)."
                            } else {
                                "Offering '${current.identifier}' has no packages with Play Store products."
                            },
                        )
                    }
                }
            } catch (e: PurchasesException) {
                Log.w("Store", "Failed to load offerings: ${e.error.code}")
                _state.update { it.copy(loadFailureReason = friendlyReason(e.error.code), loadFailureDetails = details(e)) }
            } finally {
                _state.update { it.copy(isLoadingOfferings = false) }
            }
        }
    }

    private fun friendlyReason(code: PurchasesErrorCode): String = when (code) {
        PurchasesErrorCode.NetworkError ->
            "No connection. Check your internet and try again."
        PurchasesErrorCode.ConfigurationError, PurchasesErrorCode.ProductNotAvailableForPurchaseError ->
            "Purchases are still being set up. Check back soon."
        PurchasesErrorCode.StoreProblemError ->
            "The Play Store is having trouble right now. Try again in a minute."
        else -> "Something went wrong loading the store. Try again."
    }

    private fun details(e: PurchasesException): String =
        listOfNotNull("Code ${e.error.code.code}", e.error.message, e.error.underlyingErrorMessage)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" · ")

    /** Buys a package by its offering identifier. */
    fun purchase(packageId: String) {
        val state = _state.value
        if (state.isPurchasing) return
        val pkg = state.offerings?.current?.availablePackages?.firstOrNull { it.identifier == packageId }
        val activity = ActivityHolder.current
        if (pkg == null || activity == null) {
            _state.update { it.copy(errorMessage = "This item is unavailable right now.") }
            return
        }
        _state.update { it.copy(isPurchasing = true, errorMessage = null) }
        scope.launch {
            try {
                val result = Purchases.sharedInstance.awaitPurchase(PurchaseParams.Builder(activity, pkg).build())
                apply(result.customerInfo)
                // Coin bundles are consumables: RevenueCat delivers the transaction
                // once, so the coins are granted exactly once too.
                CoinBundles.coinsFor(packageId)?.let { CoinService.grantBundle(it) }
                Haptics.success()
            } catch (e: PurchasesTransactionException) {
                when {
                    e.userCancelled -> Unit
                    e.error.code == PurchasesErrorCode.PaymentPendingError ->
                        _state.update { it.copy(errorMessage = "Purchase is awaiting approval — it unlocks once approved.") }
                    else -> _state.update { it.copy(errorMessage = e.error.message) }
                }
            } catch (e: PurchasesException) {
                _state.update { it.copy(errorMessage = e.error.message) }
            } finally {
                _state.update { it.copy(isPurchasing = false) }
            }
        }
    }

    fun restore() {
        if (!configured) {
            _state.update { it.copy(errorMessage = "Purchases aren't available in this build.") }
            return
        }
        if (_state.value.isRestoring) return
        _state.update { it.copy(isRestoring = true, errorMessage = null) }
        scope.launch {
            try {
                apply(Purchases.sharedInstance.awaitRestore())
                Haptics.success()
            } catch (e: PurchasesException) {
                _state.update { it.copy(errorMessage = e.error.message) }
            } finally {
                _state.update { it.copy(isRestoring = false) }
            }
        }
    }

    /**
     * Testing only: hops to a throwaway identity then logs out, so RevenueCat hands back a fresh
     * anonymous customer and every test purchase shows as unbought again.
     */
    fun resetForTesting(onDone: (Boolean) -> Unit) {
        val state = _state.value
        if (!state.canResetPurchases || !configured || state.isResetting) return
        _state.update { it.copy(isResetting = true, errorMessage = null) }
        scope.launch {
            var ok = false
            try {
                runCatching { Purchases.sharedInstance.awaitLogIn("test_reset_${UUID.randomUUID()}") }
                apply(Purchases.sharedInstance.awaitLogOut())
                Haptics.success()
                ok = true
            } catch (e: PurchasesException) {
                _state.update { it.copy(errorMessage = "Couldn't reset purchases — try again.") }
            } finally {
                _state.update { it.copy(isResetting = false) }
            }
            onDone(ok)
        }
    }

    fun clearError() = _state.update { it.copy(errorMessage = null) }

    /** True when the celebrity is playable — i.e. not part of an unowned pack. */
    fun isUnlocked(celebrity: Celebrity, owned: Set<String>): Boolean {
        val packId = celebrity.pack?.takeIf { it.isNotEmpty() } ?: PackCatalog.packContaining(celebrity.name)?.id
        return packId == null || packId in owned
    }

    /** US-style price (period decimal separator) regardless of device locale. */
    fun priceText(packageId: String, offerings: Offerings?, fallback: String): String {
        val pkg = offerings?.current?.availablePackages?.firstOrNull { it.identifier == packageId } ?: return fallback
        val price = pkg.product.price
        return runCatching {
            NumberFormat.getCurrencyInstance(Locale.US).apply {
                currency = Currency.getInstance(price.currencyCode)
                maximumFractionDigits = 2
            }.format(price.amountMicros / 1_000_000.0)
        }.getOrDefault(price.formatted)
    }
}
