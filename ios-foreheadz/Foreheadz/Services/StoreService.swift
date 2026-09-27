import Foundation
import Observation
import RevenueCat

/// One-time purchase state (Remove Ads + celebrity packs), backed by RevenueCat
/// entitlements so purchases survive reinstalls and sync across devices.
@MainActor
@Observable
final class StoreService {
    static let shared = StoreService()

    static let removeAdsEntitlement = "remove_ads"
    static let packEntitlements = ["pack_music", "pack_sports", "pack_toons", "pack_creators"]

    private(set) var hasRemoveAds = false
    private(set) var ownedPacks: Set<String> = []
    private(set) var offerings: Offerings?
    private(set) var isLoadingOfferings = false
    private(set) var isPurchasing = false
    private(set) var isRestoring = false
    var errorMessage: String?

    private var listening = false

    private init() {}

    /// Starts entitlement monitoring. Call once, right after `Purchases.configure`.
    func start() {
        guard !listening else { return }
        listening = true
        Task { await listenForUpdates() }
        Task { await loadOfferings() }
    }

    private func listenForUpdates() async {
        for await info in Purchases.shared.customerInfoStream {
            apply(info)
        }
    }

    private func apply(_ info: CustomerInfo) {
        hasRemoveAds = info.entitlements[Self.removeAdsEntitlement]?.isActive == true
        ownedPacks = Set(Self.packEntitlements.filter { info.entitlements[$0]?.isActive == true })
    }

    func loadOfferings() async {
        isLoadingOfferings = true
        do {
            offerings = try await Purchases.shared.offerings()
        } catch {
            print("Store: failed to load offerings — \(error.localizedDescription)")
        }
        isLoadingOfferings = false
    }

    func purchase(_ package: Package) async {
        guard !isPurchasing else { return }
        isPurchasing = true
        errorMessage = nil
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

    func restore() async {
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

    #if DEBUG
    private(set) var isResetting = false

    /// Dev-only: gives the device a brand-new anonymous RevenueCat identity so test
    /// purchases stop applying. `logOut` refuses to run for anonymous users, so we
    /// first hop to a throwaway identified identity (which picks up the old test
    /// purchases), then log out of it — RevenueCat hands back a fresh anonymous
    /// identity with cleared caches. The old test customers stay in the dashboard.
    func resetForTesting() async {
        guard !isResetting else { return }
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
    #endif

    /// True when the celebrity is playable — i.e. not part of an unowned pack.
    /// Admin feed pack data wins; bundled name matching is the offline fallback.
    func isUnlocked(_ celebrity: Celebrity) -> Bool {
        let packID = celebrity.pack.flatMap { $0.isEmpty ? nil : $0 } ?? PackCatalog.pack(containing: celebrity.name)?.id
        guard let packID else { return true }
        return ownedPacks.contains(packID)
    }
}
