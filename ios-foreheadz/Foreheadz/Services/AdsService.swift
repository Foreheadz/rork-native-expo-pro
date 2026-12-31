import AdSupport
import AppTrackingTransparency
import GoogleMobileAds
import UserMessagingPlatform

/// Ad unit IDs. Live AdMob units (iOS app `~9260727168`).
nonisolated enum AdConfig {
    static let interstitialUnitID = "ca-app-pub-4958212357774413/1923821606"
    static let rewardedUnitID = "ca-app-pub-4958212357774413/1705484706"

    /// Show an interstitial after every N completed games (and at most once per cooldown).
    static let interstitialEveryGames = 1
    static let interstitialCooldown: TimeInterval = 30

    /// How many "watch a video for an extra life" rewards a player can claim per day.
    static let extraLivesPerDay = 2
}

/// Loads and shows AdMob ads: frequency-capped interstitials between games and
/// rewarded videos that grant an extra life (limited per day).
@MainActor
@Observable
final class AdsService: NSObject, FullScreenContentDelegate {
    static let shared = AdsService()

    private(set) var isReady = false
    /// True only in debug/TestFlight builds, so the Store screen can offer a
    /// "force ads" switch for testers who own Remove Ads.
    private(set) var canForceAds = false
    /// Testing-only: show ads even though Remove Ads is owned. Never settable on the App Store.
    private(set) var forceAdsForTesting = UserDefaults.standard.bool(forKey: "ads.forceForTesting")
    /// Testing-only: load Google's always-filling sample units instead of the live ones.
    private(set) var useTestUnits = UserDefaults.standard.bool(forKey: "ads.useTestUnits")
    /// Last reason AdMob gave for not filling the interstitial (shown on the Store testing line).
    private(set) var lastInterstitialError: String?
    private(set) var consentBlocked = false
    private(set) var extraLivesUsedToday = 0
    private var interstitial: InterstitialAd?
    private var rewarded: RewardedAd?
    private(set) var gamesSinceAd = 0
    private var interstitialRetries = 0
    private var rewardedRetries = 0
    private var lastAdAt: Date?
    private var afterDismiss: (() -> Void)?
    private var rewardEarned = false
    private var rewardCompletion: ((Bool) -> Void)?

    private let usedKey = "extraLife.usedCount"
    private let dateKey = "extraLife.lastDate"

    override init() {
        super.init()
        refreshDailyCount()
    }

    /// Requests GDPR consent where required, then tracking permission, starts the
    /// SDK and preloads ads. Ads only serve if the consent state allows them.
    func initialize() async {
        guard !isReady else { return }
        // The SDK crashes at start-up without the app ID; disable ads instead.
        guard Bundle.main.object(forInfoDictionaryKey: "GADApplicationIdentifier") != nil else {
            print("AdMob: GADApplicationIdentifier missing from Info.plist; ads disabled")
            return
        }
        // UMP: gather GDPR consent (EU/UK) before any ad request.
        let consent = ConsentInformation.shared
        _ = try? await consent.requestConsentInfoUpdate(with: RequestParameters())
        if let root = Self.rootViewController() {
            _ = try? await ConsentForm.loadAndPresentIfRequired(from: root)
        }
        guard consent.canRequestAds else {
            consentBlocked = true
            print("AdMob: consent state disallows ad requests; ads disabled")
            return
        }
        if ATTrackingManager.trackingAuthorizationStatus == .notDetermined {
            _ = await ATTrackingManager.requestTrackingAuthorization()
        }
        // No adult ads: PG-rated or milder only.
        MobileAds.shared.requestConfiguration.maxAdContentRating = .parentalGuidance
        await MobileAds.shared.start()
        isReady = true
        canForceAds = await StoreService.isTestingBuild()
        preloadInterstitial()
        preloadRewarded()
    }

    /// Testing-only status for the Store screen: what the interstitial is doing.
    var interstitialStatus: String {
        if consentBlocked { return "blocked by privacy consent" }
        if !isReady { return "ads not started" }
        if interstitial != nil { return useTestUnits ? "ready (test ad)" : "ready" }
        if let lastInterstitialError { return "not loaded — \(lastInterstitialError)" }
        return "loading…"
    }

    private var interstitialUnitID: String {
        useTestUnits && canForceAds ? "ca-app-pub-3940256099942544/4411468910" : AdConfig.interstitialUnitID
    }

    private var rewardedUnitID: String {
        useTestUnits && canForceAds ? "ca-app-pub-3940256099942544/1712485313" : AdConfig.rewardedUnitID
    }

    /// Testing-only toggle: swap to Google's sample units and reload both ads.
    func setUseTestUnits(_ on: Bool) {
        useTestUnits = on
        UserDefaults.standard.set(on, forKey: "ads.useTestUnits")
        guard isReady else { return }
        interstitial = nil
        rewarded = nil
        lastInterstitialError = nil
        interstitialRetries = 0
        rewardedRetries = 0
        preloadInterstitial()
        preloadRewarded()
    }

    /// True when Remove Ads ownership should suppress ads right now.
    var areAdsSuppressed: Bool {
        StoreService.shared.hasRemoveAds && !(canForceAds && forceAdsForTesting)
    }

    /// Testing-only toggle, surfaced on the Store screen.
    func setForceAdsForTesting(_ on: Bool) {
        forceAdsForTesting = on
        UserDefaults.standard.set(on, forKey: "ads.forceForTesting")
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
        extraLivesLeftToday > 0 && (areAdsSuppressed || rewarded != nil)
    }

    /// Plays the rewarded video. `completion(true)` fires after the ad closes
    /// only if the player watched long enough to earn the reward.
    func showRewardedForExtraLife(completion: @escaping (Bool) -> Void) {
        refreshDailyCount()
        // Remove Ads owners claim the extra life instantly — no video.
        if areAdsSuppressed {
            recordExtraLifeUsed()
            completion(true)
            return
        }
        guard extraLivesLeftToday > 0, let ad = rewarded, let root = Self.rootViewController() else {
            completion(false)
            return
        }
        rewardEarned = false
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
        OfferCenter.shared.gameEnded()
        // Retries may have run out; try again after every game.
        if isReady && interstitial == nil {
            interstitialRetries = 0
            preloadInterstitial()
        }
    }

    /// Shows an interstitial (if the cap allows) and runs `then` afterwards —
    /// or immediately when no ad is shown, so navigation never gets stuck.
    func maybeShowInterstitial(then action: @escaping () -> Void) {
        // Remove Ads owners skip interstitials entirely.
        guard !areAdsSuppressed else {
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

    /// Shows an interstitial now if one is loaded and the cooldown allows, ignoring the games counter (Head to Head round boundary).
    func showInterstitialNow(then action: @escaping () -> Void) {
        guard !areAdsSuppressed else {
            action()
            return
        }
        let isCooledDown = lastAdAt.map { Date().timeIntervalSince($0) >= AdConfig.interstitialCooldown } ?? true
        guard isCooledDown, let ad = interstitial, let root = Self.rootViewController() else {
            action()
            return
        }
        afterDismiss = action
        ad.present(from: root)
    }

    // MARK: - Internals

    private func preloadInterstitial() {
        InterstitialAd.load(with: interstitialUnitID, request: Request()) { [weak self] ad, error in
            Task { @MainActor in
                guard let self else { return }
                if let ad {
                    self.lastInterstitialError = nil
                    self.interstitialRetries = 0
                    ad.fullScreenContentDelegate = self
                    self.interstitial = ad
                } else if let error {
                    // New AdMob units can take hours to fill; keep retrying.
                    self.interstitialRetries += 1
                    let ns = error as NSError
                    self.lastInterstitialError = "code \(ns.code): \(ns.localizedDescription)"
                    print("Interstitial failed to load (attempt \(self.interstitialRetries)): \(error.localizedDescription)")
                    guard self.interstitialRetries <= 6 else { return }
                    Task { @MainActor in
                        try? await Task.sleep(for: .seconds(30))
                        self.preloadInterstitial()
                    }
                }
            }
        }
    }

    private func preloadRewarded() {
        RewardedAd.load(with: rewardedUnitID, request: Request()) { [weak self] ad, error in
            Task { @MainActor in
                guard let self else { return }
                if let ad {
                    self.rewardedRetries = 0
                    ad.fullScreenContentDelegate = self
                    self.rewarded = ad
                } else if let error {
                    self.rewardedRetries += 1
                    print("Rewarded failed to load (attempt \(self.rewardedRetries)): \(error.localizedDescription)")
                    guard self.rewardedRetries <= 6 else { return }
                    Task { @MainActor in
                        try? await Task.sleep(for: .seconds(30))
                        self.preloadRewarded()
                    }
                }
            }
        }
    }

    private func handleDismiss(_ ad: FullScreenPresentingAd, adWasShown: Bool = true) {
        lastAdAt = Date()
        if let completion = rewardCompletion, ad === rewarded {
            let earned = rewardEarned
            if earned { recordExtraLifeUsed() }
            rewarded = nil
            rewardCompletion = nil
            rewardEarned = false
            preloadRewarded()
            completion(earned)
            return
        }
        gamesSinceAd = 0
        interstitial = nil
        preloadInterstitial()
        let next = afterDismiss
        afterDismiss = nil
        guard let next else { return }
        if adWasShown { OfferCenter.shared.afterAd(then: next) } else { next() }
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
        Task { @MainActor in handleDismiss(ad, adWasShown: false) }
    }
}
