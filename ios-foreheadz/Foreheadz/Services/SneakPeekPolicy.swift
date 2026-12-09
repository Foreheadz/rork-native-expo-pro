import Foundation

/// Decides when a solo game deals one "sneak peek" round from a pack the player
/// doesn't own. Kept rare on purpose: never in the first 5 rounds, at most one
/// per game, about one game in three and never two games in a row, none in a
/// player's first 3 games, and a 3-day pause after 3 "Not now" taps in a row.
nonisolated final class SneakPeekPolicy {
    static let shared = SneakPeekPolicy()

    /// The first round a peek may land on (0-based, so round 6 of the game at the earliest).
    static let minRoundIndex = 5
    /// The first games never show one, so new players see the free game first.
    static let firstGamesFree = 3
    /// Share of eligible games that get a peek.
    static let chance = 1.0 / 3.0
    /// Consecutive "Not now" taps that pause peeks.
    static let declineLimit = 3
    /// How long the pause lasts.
    static let pauseDays = 3

    private let defaults: UserDefaults

    private enum Key: String {
        case gamesStarted = "sneak.gamesStarted"
        case lastShownGame = "sneak.lastShownGame"
        case declinedStreak = "sneak.declinedStreak"
        case pausedUntil = "sneak.pausedUntil"
        case lastPack = "sneak.lastPack"
        case forceNextGame = "sneak.forceNextGame"
    }

    private init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    private var gamesStarted: Int {
        get { defaults.integer(forKey: Key.gamesStarted.rawValue) }
        set { defaults.set(newValue, forKey: Key.gamesStarted.rawValue) }
    }
    private var lastShownGame: Int {
        get { defaults.integer(forKey: Key.lastShownGame.rawValue) }
        set { defaults.set(newValue, forKey: Key.lastShownGame.rawValue) }
    }
    private var declinedStreak: Int {
        get { defaults.integer(forKey: Key.declinedStreak.rawValue) }
        set { defaults.set(newValue, forKey: Key.declinedStreak.rawValue) }
    }
    private var pausedUntil: Date? {
        get { defaults.object(forKey: Key.pausedUntil.rawValue) as? Date }
        set { defaults.set(newValue, forKey: Key.pausedUntil.rawValue) }
    }
    private var lastPack: String? {
        get { defaults.string(forKey: Key.lastPack.rawValue) }
        set { defaults.set(newValue, forKey: Key.lastPack.rawValue) }
    }
    /// Testing-only: forces the next solo game that allows peeks to deal one.
    private var forceNextGame: Bool {
        get { defaults.bool(forKey: Key.forceNextGame.rawValue) }
        set { defaults.set(newValue, forKey: Key.forceNextGame.rawValue) }
    }

    /// Testing-only (debug + TestFlight): what the Store screen's switch shows.
    var forceNextGameEnabled: Bool { forceNextGame }

    /// Testing-only: force the next eligible solo game to deal a sneak peek.
    func setForceNextGame(_ on: Bool) {
        forceNextGame = on
    }

    /// Rolls whether this game may include a peek. Called once when a solo game
    /// that allows peeks starts; the provider honors the answer for the whole game.
    @discardableResult
    func planGame() -> Bool {
        gamesStarted += 1
        if forceNextGame {
            forceNextGame = false
            return true
        }
        let paused = pausedUntil.map { $0 > Date() } ?? false
        let plan = gamesStarted > Self.firstGamesFree
            && lastShownGame != gamesStarted - 1
            && !paused
            && Double.random(in: 0..<1) < Self.chance
        return plan
    }

    /// The pack the peek introduces: one the player doesn't own, rotating off the
    /// last pack shown so they meet a different pack each time.
    func packToShow(ownedPacks: Set<String>) -> PackCatalog.Pack? {
        let unowned = PackCatalog.packs.filter { !ownedPacks.contains($0.id) }
        guard !unowned.isEmpty else { return nil }
        let rotated = unowned.filter { $0.id != lastPack }
        return (rotated.isEmpty ? unowned : rotated).randomElement()
    }

    func recordShown(packID: String) {
        lastShownGame = gamesStarted
        lastPack = packID
    }

    func recordDeclined() {
        declinedStreak += 1
        if declinedStreak >= Self.declineLimit {
            pausedUntil = Date().addingTimeInterval(Double(Self.pauseDays) * 86_400)
            declinedStreak = 0
        }
    }

    func recordPurchase() {
        declinedStreak = 0
        pausedUntil = nil
    }
}
