import Foundation
import Observation
import RevenueCat

/// Decides when the Remove Ads and Everything Bundle pop-ups appear.
/// - Remove Ads: right after a full-screen ad closes (not the first ad ever), once a day at most.
/// - Bundle: on a game-over screen after a first pack purchase or 10 games, every 3 days at most.
/// One offer per game over (the sneak peek card counts), and 3 "Not now"s pause an offer for a week.
@MainActor
@Observable
final class OfferCenter {
    static let shared = OfferCenter()

    enum Offer: String {
        case removeAds = "remove_ads"
        case bundle = "everything_bundle"
    }

    private static let bundleAfterGames = 3
    private static let bundleInterval: TimeInterval = 86_400
    private static let declineLimit = 3
    private static let pause: TimeInterval = 7 * 86_400

    private(set) var current: Offer?
    private var continuation: (() -> Void)?
    private var offerUsedThisGame = false
    private let defaults = UserDefaults.standard

    private init() {}

    func gameEnded() {
        defaults.set(defaults.integer(forKey: "offer.games") + 1, forKey: "offer.games")
        offerUsedThisGame = false
    }

    /// Call from a game-over screen; cancelling the task (leaving the screen) drops the offer.
    func offerBundleAfterGame(hasSneakPeek: Bool) async {
        if hasSneakPeek { offerUsedThisGame = true }
        try? await Task.sleep(for: .seconds(1.5))
        guard !Task.isCancelled, !offerUsedThisGame, current == nil, isEligible(.bundle) else { return }
        show(.bundle)
    }

    /// Runs `action` straight away, or after the player closes the Remove Ads offer.
    func afterAd(then action: @escaping () -> Void) {
        let adsSeen = defaults.integer(forKey: "offer.adsSeen") + 1
        defaults.set(adsSeen, forKey: "offer.adsSeen")
        guard adsSeen > 1, !offerUsedThisGame, current == nil, isEligible(.removeAds) else {
            action()
            return
        }
        continuation = action
        show(.removeAds)
    }

    func package(for offer: Offer) -> Package? {
        StoreService.shared.offerings?.current?.availablePackages.first { $0.identifier == offer.rawValue }
    }

    func purchase() async {
        guard let offer = current, let pkg = package(for: offer) else { return }
        await StoreService.shared.purchase(pkg)
        guard current == offer, isOwned(offer) else { return }
        defaults.set(0, forKey: key(offer, "declines"))
        close()
    }

    func decline() {
        guard let offer = current else { return }
        let declines = defaults.integer(forKey: key(offer, "declines")) + 1
        if declines >= Self.declineLimit {
            defaults.set(Date().addingTimeInterval(Self.pause), forKey: key(offer, "pausedUntil"))
            defaults.set(0, forKey: key(offer, "declines"))
        } else {
            defaults.set(declines, forKey: key(offer, "declines"))
        }
        close()
    }

    private func show(_ offer: Offer) {
        offerUsedThisGame = true
        defaults.set(Date(), forKey: key(offer, "lastShown"))
        if offer == .removeAds {
            let today = Calendar.current.startOfDay(for: Date())
            let shownDay = defaults.object(forKey: key(offer, "shownDay")) as? Date
            let count = shownDay == today ? defaults.integer(forKey: key(offer, "shownToday")) + 1 : 1
            defaults.set(today, forKey: key(offer, "shownDay"))
            defaults.set(count, forKey: key(offer, "shownToday"))
        }
        StoreService.shared.errorMessage = nil
        current = offer
    }

    private func close() {
        current = nil
        StoreService.shared.errorMessage = nil
        let next = continuation
        continuation = nil
        next?()
    }

    private func isOwned(_ offer: Offer) -> Bool {
        let store = StoreService.shared
        switch offer {
        case .removeAds: return store.hasRemoveAds
        case .bundle: return store.ownedPacks.count >= PackCatalog.packs.count
        }
    }

    private func isEligible(_ offer: Offer) -> Bool {
        guard !isOwned(offer), package(for: offer) != nil else { return false }
        if let until = defaults.object(forKey: key(offer, "pausedUntil")) as? Date, until > Date() { return false }
        let lastShown = defaults.object(forKey: key(offer, "lastShown")) as? Date
        switch offer {
        case .removeAds:
            let today = Calendar.current.startOfDay(for: Date())
            let shownDay = defaults.object(forKey: key(offer, "shownDay")) as? Date
            let shownToday = shownDay == today ? defaults.integer(forKey: key(offer, "shownToday")) : 0
            return shownToday < 2
        case .bundle:
            guard defaults.integer(forKey: "offer.games") >= Self.bundleAfterGames
                    || !StoreService.shared.ownedPacks.isEmpty else { return false }
            return lastShown.map { Date().timeIntervalSince($0) >= Self.bundleInterval } ?? true
        }
    }

    private func key(_ offer: Offer, _ name: String) -> String { "offer.\(offer.rawValue).\(name)" }
}
