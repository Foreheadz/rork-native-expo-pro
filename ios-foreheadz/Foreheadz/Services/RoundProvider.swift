import Foundation

/// Picks celebrities (no-repeat via RotationStore), builds answer options and keeps a small
/// queue of preloaded rounds so the next forehead appears instantly.
final class RoundProvider {
    static let shared = RoundProvider()

    /// Playable roster: everything the catalog knows, minus celebrities in unowned packs.
    private var pool: [Celebrity] { CelebrityCatalog.shared.celebrities.filter { StoreService.shared.isUnlocked($0) } }
    private var queue: [Round] = []
    private var fillTask: Task<Void, Never>?

    /// Starts a new game. Cross-session no-repeat memory lives in RotationStore.
    func beginSession() {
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

    /// Wrong options prefer same gender + category, then same gender, then anyone.
    private func options(for target: Celebrity) -> [String] {
        let others = pool.filter { $0.name != target.name }
        let sameBoth = others.filter { $0.gender == target.gender && $0.category == target.category }.shuffled()
        let sameGender = others.filter { $0.gender == target.gender && $0.category != target.category }.shuffled()
        let rest = others.filter { $0.gender != target.gender }.shuffled()
        let wrong = (sameBoth + sameGender + rest).prefix(3).map(\.name)
        return ([target.name] + wrong).shuffled()
    }
}
