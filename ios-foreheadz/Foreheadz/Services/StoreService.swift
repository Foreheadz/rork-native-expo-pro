import Foundation
import Observation
import RevenueCat
import StoreKit

/// One-time purchase state (Remove Ads + celebrity packs), backed by RevenueCat
/// entitlements so purchases survive reinstalls and sync across devices.
@MainActor
@Observable
final class StoreService {
    static let shared = StoreService()

    static let removeAdsEntitlement = "remove_ads"
    static let packEntitlements = [
        "pack_music_1", "pack_sports_1",
        "pack_toons", "pack_creators", "pack_movies",
        "pack_screen_legends", "pack_tv_favorites", "pack_rising_stars", "pack_action_heroes",
    ]

    private(set) var hasRemoveAds = false
    private(set) var ownedPacks: Set<String> = []
    private(set) var offerings: Offerings?
    private(set) var isLoadingOfferings = false
    private(set) var isPurchasing = false
    private(set) var isRestoring = false
    /// Friendly reason the store couldn't load, shown on the Store screen.
    private(set) var loadFailureReason: String?
    /// Raw technical reason from RevenueCat/StoreKit, shown small so a screenshot pinpoints the cause.
    private(set) var loadFailureDetails: String?
    var errorMessage: String?
    /// True in debug and TestFlight (sandbox) builds; never true for App Store players.
    private(set) var canResetPurchases = false
    private(set) var isResetting = false

    private var listening = false

    private init() {}

    /// Starts entitlement monitoring. Call once, right after `Purchases.configure`.
    func start() {
        guard !listening else { return }
        listening = true
        Task { await listenForUpdates() }
        Task { await loadOfferings() }
        Task { canResetPurchases = await Self.isTestingBuild() }
    }

    /// Debug builds always; release builds only when StoreKit reports the sandbox (TestFlight).
    static func isTestingBuild() async -> Bool {
        #if DEBUG
        return true
        #else
        if let result = try? await AppTransaction.shared {
            let environment: AppStore.Environment
            switch result {
            case .verified(let transaction): environment = transaction.environment
            case .unverified(let transaction, _): environment = transaction.environment
            }
            return environment == .sandbox || environment == .xcode
        }
        return Bundle.main.appStoreReceiptURL?.lastPathComponent == "sandboxReceipt"
        #endif
    }

    private func listenForUpdates() async {
        for await info in Purchases.shared.customerInfoStream {
            apply(info)
        }
    }

    private func apply(_ info: CustomerInfo) {
        hasRemoveAds = info.entitlements[Self.removeAdsEntitlement]?.isActive == true
        var owned = Set(Self.packEntitlements.filter { info.entitlements[$0]?.isActive == true })
        // Grandfathered purchases: the pre-2026 full packs and the retired second
        // halves (pack_music_2, pack_sports_2) unlock the merged pack, and the old
        // bundle (or owning all four legacy pack entitlements) unlocks every pack.
        if ["pack_music", "pack_music_2"].contains(where: { info.entitlements[$0]?.isActive == true }) {
            owned.insert("pack_music_1")
        }
        if ["pack_sports", "pack_sports_2"].contains(where: { info.entitlements[$0]?.isActive == true }) {
            owned.insert("pack_sports_1")
        }
        if info.entitlements["everything_bundle"]?.isActive == true
            || ["pack_music", "pack_sports", "pack_toons", "pack_creators"]
                .allSatisfy({ info.entitlements[$0]?.isActive == true }) {
            owned = Set(Self.packEntitlements)
        }
        ownedPacks = owned
    }

    func loadOfferings() async {
        guard Purchases.isConfigured else {
            loadFailureReason = "Purchases aren't available in this build."
            loadFailureDetails = "RevenueCat not configured (API key missing)."
            return
        }
        guard !isLoadingOfferings else { return }
        isLoadingOfferings = true
        do {
            let result = try await Purchases.shared.offerings()
            offerings = result
            if let current = result.current, !current.availablePackages.isEmpty {
                loadFailureReason = nil
                loadFailureDetails = nil
            } else {
                loadFailureReason = "Purchases are still being set up. Check back soon."
                loadFailureDetails = result.current == nil
                    ? "No current offering returned (\(result.all.count) offerings)."
                    : "Offering '\(result.current?.identifier ?? "?")' has no packages with App Store products."
            }
        } catch {
            print("Store: failed to load offerings — \(error.localizedDescription)")
            loadFailureReason = Self.friendlyReason(for: error)
            loadFailureDetails = Self.technicalDetails(for: error)
        }
        isLoadingOfferings = false
    }

    private static func friendlyReason(for error: Error) -> String {
        switch (error as NSError).code {
        case ErrorCode.networkError.rawValue, ErrorCode.offlineConnectionError.rawValue:
            return "No connection. Check your internet and try again."
        case ErrorCode.configurationError.rawValue, ErrorCode.productNotAvailableForPurchaseError.rawValue:
            return "Purchases are still being set up. Check back soon."
        case ErrorCode.storeProblemError.rawValue:
            return "The App Store is having trouble right now. Try again in a minute."
        default:
            return "Something went wrong loading the store. Try again."
        }
    }

    /// Error code plus RevenueCat's underlying message (e.g. which products StoreKit couldn't fetch).
    private static func technicalDetails(for error: Error) -> String {
        let nsError = error as NSError
        var parts: [String] = ["Code \(nsError.code)", nsError.localizedDescription]
        if let underlying = nsError.userInfo[NSUnderlyingErrorKey] as? NSError {
            parts.append(underlying.localizedDescription)
        }
        if let reason = nsError.localizedFailureReason { parts.append(reason) }
        var seen = Set<String>()
        return parts.filter { !$0.isEmpty && seen.insert($0).inserted }.joined(separator: " · ")
    }

    func purchase(_ package: Package) async {
        guard !isPurchasing else { return }
        isPurchasing = true
        errorMessage = nil
        let productID = package.storeProduct.productIdentifier
        // Apple skips the buy sheet for a non-consumable the Apple Account already
        // owns and silently re-delivers it — say so instead of looking like a restore.
        if await Self.appleAccountOwns(productID) {
            do {
                apply(try await Purchases.shared.syncPurchases())
                Haptics.success()
                errorMessage = "Already on your Apple Account — unlocked."
            } catch {
                errorMessage = error.localizedDescription
            }
            isPurchasing = false
            return
        }
        do {
            let result = try await Purchases.shared.purchase(package: package)
            if !result.userCancelled {
                apply(result.customerInfo)
                Haptics.success()
            }
        } catch ErrorCode.purchaseCancelledError {
            // StoreKit cancellation — not an error.
        } catch ErrorCode.paymentPendingError {
            errorMessage = "Purchase is awaiting approval — it unlocks once approved."
        } catch {
            errorMessage = error.localizedDescription
        }
        isPurchasing = false
    }

    /// True when StoreKit has a current, verified, unrevoked entitlement for the product.
    private static func appleAccountOwns(_ productID: String) async -> Bool {
        for await result in Transaction.currentEntitlements {
            if case .verified(let transaction) = result,
               transaction.productID == productID,
               transaction.revocationDate == nil {
                return true
            }
        }
        return false
    }

    func restore() async {
        guard Purchases.isConfigured else {
            errorMessage = "Purchases aren't available in this build."
            return
        }
        guard !isRestoring else { return }
        isRestoring = true
        errorMessage = nil
        do {
            apply(try await Purchases.shared.restorePurchases())
            Haptics.success()
        } catch {
            errorMessage = error.localizedDescription
        }
        isRestoring = false
    }

    /// Testing-only (debug + TestFlight): gives the device a brand-new anonymous RevenueCat identity so test
    /// purchases stop applying. `logOut` refuses to run for anonymous users, so we
    /// first hop to a throwaway identified identity (which picks up the old test
    /// purchases), then log out of it — RevenueCat hands back a fresh anonymous
    /// identity with cleared caches. The old test customers stay in the dashboard.
    func resetForTesting() async {
        guard canResetPurchases, Purchases.isConfigured, !isResetting else { return }
        isResetting = true
        errorMessage = nil
        do {
            _ = try? await Purchases.shared.logIn("test_reset_\(UUID().uuidString.lowercased())")
            apply(try await Purchases.shared.logOut())
            Haptics.success()
        } catch {
            errorMessage = "Couldn't reset purchases — try again."
        }
        isResetting = false
    }

    /// Total size of the merged roster (bundled + live feed, minus hidden/deleted).
    /// Reads an observable property, so views showing it refresh when the feed updates.
    var rosterCount: Int { CelebrityCatalog.shared.celebrities.count }

    /// Foreheads currently in play: free content plus members of owned packs.
    /// Jumps the moment a pack purchase, restore, or test reset lands.
    var unlockedCount: Int { CelebrityCatalog.shared.celebrities.filter { isUnlocked($0) }.count }

    /// True when the celebrity is playable — i.e. not part of an unowned pack.
    /// Admin feed pack data wins; bundled name matching is the offline fallback.
    func isUnlocked(_ celebrity: Celebrity) -> Bool {
        let packID = celebrity.pack.flatMap { $0.isEmpty ? nil : $0 } ?? PackCatalog.pack(containing: celebrity.name)?.id
        guard let packID else { return true }
        return ownedPacks.contains(packID)
    }
}
