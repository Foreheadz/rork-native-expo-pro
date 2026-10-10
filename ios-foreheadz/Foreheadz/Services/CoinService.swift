import Foundation
import Observation

/// The coin economy: every amount and cost lives here so balance stays fair
/// and both platforms ship the same numbers.
nonisolated enum CoinEconomy {
    /// New players start with enough coins to try both power-ups.
    static let startBalance = 50
    /// Coins for every correct answer in Single Player.
    static let perCorrect = 2
    /// Extra coins at streak milestones (streak length → coins).
    static let milestoneCoins: [Int: Int] = [3: 5, 5: 10, 7: 20]
    /// Once-a-day login bonus.
    static let dailyBonus = 15
    /// Rewarded video for coins.
    static let coinsPerVideo = 25
    static let videosPerDay = 3
    /// Single Player power-ups.
    static let timeBoostCost = 20
    static let timeBoostSeconds = 3
    static let extraLifeCost = 60
}

/// A coin bundle sold in the Store (RevenueCat package id → coins granted).
nonisolated struct CoinBundle: Sendable {
    let id: String
    let coins: Int
    let fallbackPrice: String
    let tag: String?
}

nonisolated enum CoinBundles {
    static let all: [CoinBundle] = [
        CoinBundle(id: "coins_small", coins: 500, fallbackPrice: "$0.99", tag: nil),
        CoinBundle(id: "coins_medium", coins: 1500, fallbackPrice: "$2.99", tag: "POPULAR"),
        CoinBundle(id: "coins_large", coins: 4000, fallbackPrice: "$6.99", tag: "BEST VALUE"),
    ]

    static func coins(for packageID: String) -> Int? {
        all.first { $0.id == packageID }?.coins
    }
}

/// Player coin wallet, persisted in UserDefaults. Earned by playing Single Player,
/// the daily login bonus and rewarded videos; spent on time boosts and extra lives.
@MainActor
@Observable
final class CoinService {
    static let shared = CoinService()

    /// Whether the one-time "+3 seconds" power-up tooltip has been shown.
    static var hasSeenTimeBoostTip: Bool {
        get { UserDefaults.standard.bool(forKey: "coins.timeBoostTipShown") }
        set { UserDefaults.standard.set(newValue, forKey: "coins.timeBoostTipShown") }
    }

    private(set) var balance: Int
    private(set) var coinVideosUsedToday: Int
    private var lastBonusDay: String

    private let defaults = UserDefaults.standard
    private let balanceKey = "coins.balance"
    private let videoUsedKey = "coins.videoUsedCount"
    private let videoDateKey = "coins.videoLastDate"
    private let bonusDayKey = "coins.lastBonusDay"

    private init() {
        // First launch ever: seed the starter coins.
        if defaults.object(forKey: balanceKey) == nil {
            let start = CoinEconomy.startBalance
            defaults.set(start, forKey: balanceKey)
            balance = start
        } else {
            balance = defaults.integer(forKey: balanceKey)
        }
        coinVideosUsedToday = defaults.integer(forKey: videoUsedKey)
        lastBonusDay = defaults.string(forKey: bonusDayKey) ?? ""
        refreshDailyCounters()
    }

    // MARK: - Earning

    /// Adds coins and persists immediately.
    func earn(_ amount: Int) {
        guard amount > 0 else { return }
        balance += amount
        defaults.set(balance, forKey: balanceKey)
    }

    /// Grants a purchased coin bundle. RevenueCat delivers the transaction once,
    /// so the coins land exactly once too.
    func grantBundle(_ coins: Int) {
        earn(coins)
    }

    /// Claims the once-a-day login bonus. Returns true when coins were granted.
    @discardableResult
    func claimDailyBonus() -> Bool {
        refreshDailyCounters()
        let today = Self.dayKey()
        guard lastBonusDay != today else { return false }
        lastBonusDay = today
        defaults.set(today, forKey: bonusDayKey)
        earn(CoinEconomy.dailyBonus)
        return true
    }

    // MARK: - Spending

    func canAfford(_ cost: Int) -> Bool { balance >= cost }

    /// Removes coins if affordable. Returns false (and changes nothing) otherwise.
    @discardableResult
    func spend(_ cost: Int) -> Bool {
        guard canAfford(cost) else { return false }
        balance -= cost
        defaults.set(balance, forKey: balanceKey)
        return true
    }

    // MARK: - Free coin videos

    var coinVideosLeftToday: Int {
        max(0, CoinEconomy.videosPerDay - coinVideosUsedToday)
    }

    /// True when video rewards remain and an ad is ready (or Remove Ads claims instantly).
    var canWatchForCoins: Bool {
        coinVideosLeftToday > 0 && (StoreService.shared.hasRemoveAds || AdsService.shared.hasRewardedReady)
    }

    // MARK: - Internals

    /// Resets the daily counters when the day has rolled over. Called on init and
    /// before every decision that reads them.
    func refreshDailyCounters() {
        let today = Self.dayKey()
        if let last = defaults.object(forKey: videoDateKey) as? Date,
           Calendar.current.isDateInToday(last) {
            let used = defaults.integer(forKey: videoUsedKey)
            if used != coinVideosUsedToday { coinVideosUsedToday = used }
        } else if coinVideosUsedToday != 0 {
            coinVideosUsedToday = 0
        }
        _ = today
    }

    func recordCoinVideoUsed() {
        refreshDailyCounters()
        coinVideosUsedToday += 1
        defaults.set(coinVideosUsedToday, forKey: videoUsedKey)
        defaults.set(Date(), forKey: videoDateKey)
    }

    nonisolated private static func dayKey() -> String {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyyMMdd"
        return formatter.string(from: Date())
    }
}
