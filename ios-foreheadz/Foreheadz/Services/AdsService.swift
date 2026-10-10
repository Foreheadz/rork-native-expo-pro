import AdSupport
import AppTrackingTransparency
import GoogleMobileAds

/// Ad unit IDs. Google's official **test** IDs are wired up so the app shows
/// demo ads until you create your own AdMob units — replace these (and the app
/// ID `GADApplicationIdentifier` in Foreheadz-Info.plist) before release.
nonisolated enum AdConfig {
    static let interstitialUnitID = "ca-app-pub-3940256099942544/4411468910"
    static let rewardedUnitID = "ca-app-pub-3940256099942544/1712485313"

    /// Show an interstitial after every N completed games (and at most once per cooldown).
    static let interstitialEveryGames = 2
    static let interstitialCooldown: TimeInterval = 90

    /// How many "watch a video for an extra life" rewards a player can claim per day.
    static let extraLivesPerDay = 2
}

/// Loads and shows AdMob ads: frequency-capped interstitials between games and
/// rewarded videos that grant an extra life or free coins (limited per day).
@MainActor
@Observable
final class AdsService: NSObject, FullScreenContentDelegate {
    static let shared = AdsService()

    private enum RewardKind { case extraLife, coins }

    private(set) var isReady = false
    private(set) var extraLivesUsedToday = 0
    private var interstitial: InterstitialAd?
    private var rewarded: RewardedAd?
    private var gamesSinceAd = 0
    private var lastAdAt: Date?
    private var afterDismiss: (() -> Void)?
    private var rewardEarned = false
    private var rewardKind: RewardKind?
    private var rewardCompletion: ((Bool) -> Void)?

    private let usedKey = "extraLife.usedCount"
    private let dateKey = "extraLife.lastDate"

    override init() {
        super.init()
        refreshDailyCount()
    }

    /// Requests tracking permission (first launch only), starts the SDK and preloads ads.
    func initialize() async {
        guard !isReady else { return }
        // The SDK crashes at start-up without the app ID; disable ads instead.
        guard Bundle.main.object(forInfoDictionaryKey: "GADApplicationIdentifier") != nil else {
            print("AdMob: GADApplicationIdentifier missing from Info.plist; ads disabled")
            return
        }
        if ATTrackingManager.trackingAuthorizationStatus == .notDetermined {
            _ = await ATTrackingManager.requestTrackingAuthorization()
        }
        await MobileAds.shared.start()
        isReady = true
        preloadInterstitial()
        preloadRewarded()
    }

    // MARK: - Extra life (rewarded)

    var extraLivesLeftToday: Int {
        max(0, AdConfig.extraLivesPerDay - extraLivesUsedToday)
    }

    /// True when a rewarded video is loaded and ready to present.
    var hasRewardedReady: Bool { rewarded != nil }

    /// True when the player still has daily rewards left and a video is loaded and ready
    /// (or owns Remove Ads, which claims the life instantly).
    var canOfferExtraLife: Bool {
        extraLivesLeftToday > 0 && (StoreService.shared.hasRemoveAds || rewarded != nil)
    }

    /// Plays the rewarded video. `completion(true)` fires after the ad closes
    /// only if the player watched long enough to earn the reward.
    func showRewardedForExtraLife(completion: @escaping (Bool) -> Void) {
        refreshDailyCount()
        // Remove Ads owners claim the extra life instantly — no video.
        if StoreService.shared.hasRemoveAds {
            recordExtraLifeUsed()
            completion(true)
            return
        }
        guard canOfferExtraLife, let ad = rewarded, let root = Self.rootViewController() else {
            completion(false)
            return
        }
        rewardEarned = false
        rewardKind = .extraLife
        rewardCompletion = completion
        ad.present(from: root) { [weak self] in
            Task { @MainActor in self?.rewardEarned = true }
        }
    }

    /// Plays the rewarded video for coins. `completion(true)` fires after the ad
    /// closes only if the player watched long enough to earn the reward.
    func showRewardedForCoins(completion: @escaping (Bool) -> Void) {
        CoinService.shared.refreshDailyCounters()
        // Remove Ads owners claim the coins instantly — no video.
        if StoreService.shared.hasRemoveAds {
            guard CoinService.shared.coinVideosLeftToday > 0 else {
                completion(false)
                return
            }
            CoinService.shared.recordCoinVideoUsed()
            CoinService.shared.earn(CoinEconomy.coinsPerVideo)
            completion(true)
            return
        }
        guard CoinService.shared.coinVideosLeftToday > 0, let ad = rewarded, let root = Self.rootViewController() else {
            completion(false)
            return
        }
        rewardEarned = false
        rewardKind = .coins
        rewardCompletion = completion
        ad.present(from: root) { [weak self] in
            Task { @MainActor in self?.rewardEarned = true }
        }
    }

    /// Resets the daily counter when the day has rolled over. Call before deciding to offer.
    func refreshDailyCount() {
        let defaults = UserDefaults.standard
        if let last = defaults.object(forKey: dateKey) as? Date, Calendar.current.isDateInToday(last) {
            let used = defaults.integer(forKey: usedKey)
            if used != extraLivesUsedToday { extraLivesUsedToday = used }
        } else if extraLivesUsedToday != 0 {
            extraLivesUsedToday = 0
        }
    }

    private func recordExtraLifeUsed() {
        refreshDailyCount()
        extraLivesUsedToday += 1
        UserDefaults.standard.set(extraLivesUsedToday, forKey: usedKey)
        UserDefaults.standard.set(Date(), forKey: dateKey)
    }

    // MARK: - Interstitial

    /// Counts a finished game towards the interstitial frequency cap.
    func registerGameOver() {
        gamesSinceAd += 1
    }

    /// Shows an interstitial (if the cap allows) and runs `then` afterwards —
    /// or immediately when no ad is shown, so navigation never gets stuck.
    func maybeShowInterstitial(then action: @escaping () -> Void) {
        // Remove Ads owners skip interstitials entirely.
        guard !StoreService.shared.hasRemoveAds else {
            action()
            return
        }
        let isCooledDown = lastAdAt.map { Date().timeIntervalSince($0) >= AdConfig.interstitialCooldown } ?? true
        guard gamesSinceAd >= AdConfig.interstitialEveryGames,
              isCooledDown,
              let ad = interstitial,
              let root = Self.rootViewController() else {
            action()
            return
        }
        afterDismiss = action
        ad.present(from: root)
    }

    // MARK: - Internals

    private func preloadInterstitial() {
        InterstitialAd.load(with: AdConfig.interstitialUnitID, request: Request()) { [weak self] ad, error in
            Task { @MainActor in
                guard let self else { return }
                if let ad {
                    ad.fullScreenContentDelegate = self
                    self.interstitial = ad
                } else if let error {
                    print("Interstitial failed to load: \(error.localizedDescription)")
                }
            }
        }
    }

    private func preloadRewarded() {
        RewardedAd.load(with: AdConfig.rewardedUnitID, request: Request()) { [weak self] ad, error in
            Task { @MainActor in
                guard let self else { return }
                if let ad {
                    ad.fullScreenContentDelegate = self
                    self.rewarded = ad
                } else if let error {
                    print("Rewarded failed to load: \(error.localizedDescription)")
                }
            }
        }
    }

    private func handleDismiss(_ ad: FullScreenPresentingAd) {
        lastAdAt = Date()
        if let completion = rewardCompletion, ad === rewarded {
            let earned = rewardEarned
            let kind = rewardKind
            if earned, kind == .extraLife { recordExtraLifeUsed() }
            if earned, kind == .coins {
                CoinService.shared.recordCoinVideoUsed()
                CoinService.shared.earn(CoinEconomy.coinsPerVideo)
            }
            rewarded = nil
            rewardCompletion = nil
            rewardKind = nil
            rewardEarned = false
            preloadRewarded()
            completion(earned)
            return
        }
        gamesSinceAd = 0
        interstitial = nil
        preloadInterstitial()
        afterDismiss?()
        afterDismiss = nil
    }

    nonisolated private static func rootViewController() -> UIViewController? {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let root = scenes.flatMap(\.windows).first { $0.isKeyWindow }?.rootViewController
        var top = root
        while let presented = top?.presentedViewController { top = presented }
        return top
    }

    // MARK: FullScreenContentDelegate

    nonisolated func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        Task { @MainActor in handleDismiss(ad) }
    }

    nonisolated func ad(_ ad: FullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: Error) {
        Task { @MainActor in handleDismiss(ad) }
    }
}
