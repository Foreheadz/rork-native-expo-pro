import Foundation

/// Picks celebrities, builds answer options and keeps a small queue of
/// preloaded rounds so the next forehead appears instantly.
final class RoundProvider {
    static let shared = RoundProvider()

    /// Playable roster: everything the catalog knows, minus celebrities in unowned packs.
    private var pool: [Celebrity] { CelebrityCatalog.shared.celebrities.filter { StoreService.shared.isUnlocked($0) } }
    private var used: Set<String> = []
    private var queue: [Round] = []
    private var fillTask: Task<Void, Never>?

    /// Starts a new game: the same face never repeats within a session.
    func beginSession() {
        used = Set(queue.map(\.celebrity.name))
        prefetch()
    }

    func next() async -> Round {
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
                let round = await makeRound()
                queue.append(round)
            }
            fillTask = nil
        }
    }

    /// Retries a couple of times so a single broken image never shows an empty card.
    private func makeRound() async -> Round {
        var celebrity = pickCelebrity()
        var portrait = await PortraitService.shared.portrait(for: celebrity)
        var attempts = 0
        while portrait == nil && attempts < 2 {
            attempts += 1
            celebrity = pickCelebrity()
            portrait = await PortraitService.shared.portrait(for: celebrity)
        }
        return Round(celebrity: celebrity, options: options(for: celebrity), portrait: portrait)
    }

    private func pickCelebrity() -> Celebrity {
        var available = pool.filter { !used.contains($0.name) }
        if available.isEmpty {
            used = Set(queue.map(\.celebrity.name))
            available = pool.filter { !used.contains($0.name) }
        }
        let pick = available.randomElement() ?? pool.randomElement()!
        used.insert(pick.name)
        return pick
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
