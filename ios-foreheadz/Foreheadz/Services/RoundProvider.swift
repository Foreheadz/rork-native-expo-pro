import Foundation

/// Picks celebrities (no-repeat via RotationStore), builds answer options and keeps a small
/// queue of preloaded rounds so the next forehead appears instantly.
final class RoundProvider {
    static let shared = RoundProvider()

    /// Playable roster: everything the catalog knows, minus celebrities in unowned packs.
    private var pool: [Celebrity] { CelebrityCatalog.shared.celebrities.filter { StoreService.shared.isUnlocked($0) } }
    private var queue: [Round] = []
    private var fillTask: Task<Void, Never>?
    /// Custom faces already dealt in this game (capped at `CustomForeheadStore.maxPerGame`).
    private var customsThisGame: Set<String> = []
    /// Chance that a round becomes one of the player's own faces while the cap allows it.
    private let customChance = 0.3

    /// The player's own faces, when the mix-in toggle is on.
    private var customPool: [Celebrity] { CustomForeheadStore.shared.playable }

    /// Starts a new game. Cross-session no-repeat memory lives in RotationStore.
    /// Custom rounds left over from an earlier game are dropped so the per-game cap and the
    /// toggle always apply to this game.
    func beginSession() {
        queue.removeAll { $0.celebrity.isCustom }
        customsThisGame = []
        prefetch()
    }

    func next() async -> Round? {
        if !queue.isEmpty {
            let round = queue.removeFirst()
            prefetch()
            return round
        }
        let round = await makeRound()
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
        if let custom = pickCustom(),
           let portrait = await PortraitService.shared.portrait(for: custom) {
            let look = RotationStore.shared.nextLook(for: custom)
            return Round(celebrity: custom, look: look, hints: custom.hints, options: customOptions(for: custom), portrait: portrait)
        }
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

    /// Now and then deals one of the player's own faces: at most 3 per game, never the same twice.
    private func pickCustom() -> Celebrity? {
        guard customsThisGame.count < CustomForeheadStore.maxPerGame else { return nil }
        let available = customPool.filter { !customsThisGame.contains($0.id) }
        guard !available.isEmpty, Double.random(in: 0..<1) < customChance,
              let chosen = available.randomElement() else { return nil }
        customsThisGame.insert(chosen.id)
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
