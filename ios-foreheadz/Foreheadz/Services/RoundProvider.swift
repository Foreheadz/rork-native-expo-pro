import Foundation

/// Picks celebrities (no-repeat via RotationStore), builds answer options and keeps a small
/// queue of preloaded rounds so the next forehead appears instantly.
final class RoundProvider {
    static let shared = RoundProvider()

    /// Playable roster: everything the catalog knows, minus celebrities in unowned packs.
    private var pool: [Celebrity] { CelebrityCatalog.shared.celebrities.filter { StoreService.shared.isUnlocked($0) } }
    private var queue: [Round] = []
    private var fillTask: Task<Void, Never>?
    /// True while this game is due one of the player's own faces and hasn't had it.
    private var customDue = false
    /// Earliest round (0-based) that face may appear: never in the first 5.
    private var customRound = 5
    private var gameRounds = 0
    private static let waitKey = "custom.gamesSinceShown"

    /// The player's own faces, when the mix-in toggle is on.
    private var customPool: [Celebrity] { CustomForeheadStore.shared.playable }

    /// Sneak peek state for the current game (see SneakPeekPolicy).
    private var sneakEnabled = false
    private var sneakPlanned = false
    private var sneakDealt = false
    /// Rounds handed to gameplay this session, so makeRound knows each round's position.
    private var roundsDealt = 0

    /// Starts a new game. Cross-session no-repeat memory lives in RotationStore.
    /// Custom rounds left over from an earlier game are dropped so the per-game cap and the
    /// toggle always apply to this game. `sneakPeeks` lets solo modes deal one round from
    /// an unowned pack (never team games).
    func beginSession(sneakPeeks: Bool = false) {
        queue.removeAll { $0.celebrity.isCustom }
        let waited = UserDefaults.standard.integer(forKey: Self.waitKey) + 1
        UserDefaults.standard.set(waited, forKey: Self.waitKey)
        customDue = waited >= CustomForeheadStore.gamesPerCustom
        customRound = Int.random(in: 5...7)
        gameRounds = 0
        sneakEnabled = sneakPeeks
        sneakDealt = false
        sneakPlanned = sneakPeeks && SneakPeekPolicy.shared.planGame()
        prefetch()
    }

    func next() async -> Round? {
        let round: Round?
        if !queue.isEmpty {
            round = queue.removeFirst()
        } else {
            round = await makeRound()
        }
        roundsDealt += 1
        gameRounds += 1
        // The wait restarts only once the face is really shown.
        if round?.celebrity.isCustom == true { UserDefaults.standard.set(0, forKey: Self.waitKey) }
        prefetch()
        return round
    }

    func prefetch(target: Int = 3) {
        guard fillTask == nil else { return }
        fillTask = Task { [self] in
            while queue.count < target {
                guard let round = await makeRound() else { break }
                queue.append(round)
            }
            fillTask = nil
        }
    }

    /// Retries a couple of times so a single broken image never shows an empty card.
    private func makeRound() async -> Round? {
        if let custom = pickCustom() {
            if let portrait = await PortraitService.shared.portrait(for: custom) {
                let look = RotationStore.shared.nextLook(for: custom)
                return Round(celebrity: custom, look: look, hints: custom.hints, options: customOptions(for: custom), portrait: portrait)
            }
            customDue = true
        }
        if let peek = await makeSneakPeekRound() { return peek }
        guard var celebrity = RotationStore.shared.pickCelebrity(from: pool) else { return nil }
        var portrait = await PortraitService.shared.portrait(for: celebrity)
        var attempts = 0
        while portrait == nil && attempts < 2 {
            attempts += 1
            guard let retry = RotationStore.shared.pickCelebrity(from: pool) else { break }
            celebrity = retry
            portrait = await PortraitService.shared.portrait(for: celebrity)
        }
        let look = RotationStore.shared.nextLook(for: celebrity)
        let hints = RotationStore.shared.hintSlice(for: celebrity) ?? celebrity.hints
        return Round(celebrity: celebrity, look: look, hints: hints, options: options(for: celebrity), portrait: portrait)
    }

    /// At most one peek per game, never in the first 5 rounds, from a pack the player
    /// doesn't own (see SneakPeekPolicy). Falls through to a normal round when the pack
    /// faces can't be dealt.
    private func makeSneakPeekRound() async -> Round? {
        guard sneakPlanned, !sneakDealt, roundsDealt + queue.count >= SneakPeekPolicy.minRoundIndex,
              let pack = SneakPeekPolicy.shared.packToShow(ownedPacks: StoreService.shared.ownedPacks) else { return nil }
        let locked = CelebrityCatalog.shared.celebrities.filter { PackCatalog.pack(containing: $0.name)?.id == pack.id }
        guard let celebrity = RotationStore.shared.pickCelebrity(from: locked),
              let portrait = await PortraitService.shared.portrait(for: celebrity) else { return nil }
        sneakDealt = true
        SneakPeekPolicy.shared.recordShown(packID: pack.id)
        let look = RotationStore.shared.nextLook(for: celebrity)
        let hints = RotationStore.shared.hintSlice(for: celebrity) ?? celebrity.hints
        return Round(celebrity: celebrity, look: look, hints: hints, options: options(for: celebrity), portrait: portrait, sneakPackID: pack.id)
    }

    /// At most one of the player's own faces per game (see `gamesPerCustom`).
    private func pickCustom() -> Celebrity? {
        guard customDue, gameRounds + queue.count >= customRound,
              let chosen = customPool.randomElement() else { return nil }
        customDue = false
        return chosen
    }

    /// Wrong options for a custom face: same-gender faces first, then anyone.
    private func customOptions(for target: Celebrity) -> [String] {
        let customOthers = customPool.filter { $0.id != target.id }
        let celebrityOthers = pool
        var tiers: [[Celebrity]] = [[], [], customOthers + celebrityOthers]
        if let sex = target.gender {
            tiers[0] = customOthers.filter { $0.gender == sex }
                + celebrityOthers.filter { AnswerGender.sex(of: $0.answerGroup) == sex }
            tiers[2] = customOthers.filter { $0.gender != sex }
                + celebrityOthers.filter { AnswerGender.sex(of: $0.answerGroup) != sex }
        }
        var wrong: [String] = []
        for tier in tiers {
            for name in tier.map(\.name).shuffled() {
                let clash = name.caseInsensitiveCompare(target.name) == .orderedSame
                    || wrong.contains { $0.caseInsensitiveCompare(name) == .orderedSame }
                if !clash {
                    wrong.append(name)
                    if wrong.count == 3 { break }
                }
            }
            if wrong.count == 3 { break }
        }
        return ([target.name] + wrong).shuffled()
    }

    /// Wrong options: same gender (cartoons split by girl/boy) + category first, then same gender, then anyone.
    private func options(for target: Celebrity) -> [String] {
        let others = pool.filter { $0.name != target.name }
        let tiers = Celebrity.wrongAnswerTiers(for: target, from: others)
        let wrong = tiers.flatMap { $0.shuffled() }.prefix(3).map(\.name)
        return ([target.name] + wrong).shuffled()
    }
}
