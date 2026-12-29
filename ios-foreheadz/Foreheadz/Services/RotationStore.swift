import Foundation

/// Cross-game rotation memory: which faces, looks and hint slices were shown, so nothing
/// repeats until everything else has had a turn. Progress persists across games and restarts.
final class RotationStore {
    static let shared = RotationStore()

    nonisolated private struct State: Codable {
        var faceQueue: [String] = []
        var looksUsed: [String: [Int]] = [:]
        var windowsUsed: [String: [Int]] = [:]
    }

    private let defaults = UserDefaults.standard
    private var state: State

    private init() {
        if let data = defaults.data(forKey: "rotation_state"),
           let decoded = try? JSONDecoder().decode(State.self, from: data) {
            state = decoded
        } else {
            state = State()
        }
    }

    private func save() {
        if let data = try? JSONEncoder().encode(state) {
            defaults.set(data, forKey: "rotation_state")
        }
    }

    /// Next face from the pool, cycling a persisted queue so every unlocked forehead shows
    /// before any repeats. Celebrities not yet queued (new purchases) join straight away.
    func pickCelebrity(from pool: [Celebrity]) -> Celebrity? {
        guard !pool.isEmpty else { return nil }
        let poolIDs = Set(pool.map(\.id))
        state.faceQueue = state.faceQueue.filter { poolIDs.contains($0) }
        let queued = Set(state.faceQueue)
        let missing = pool.filter { !queued.contains($0.id) }.map(\.id)
        if !missing.isEmpty {
            state.faceQueue.append(contentsOf: missing.shuffled())
        }
        guard let nextID = state.faceQueue.first else { return nil }
        state.faceQueue.removeFirst()
        save()
        return pool.first { $0.id == nextID }
    }

    /// Next look for a face: both get used before any look repeats.
    func nextLook(for celebrity: Celebrity) -> ForeheadLook {
        let all = ForeheadLook.allCases
        // Drop saved values from looks that no longer exist (mirrored/closeUp).
        let used = Set((state.looksUsed[celebrity.id] ?? []).filter { raw in all.contains { $0.rawValue == raw } })
        let remaining = all.filter { !used.contains($0.rawValue) }
        let chosen = (remaining.isEmpty ? all : remaining).randomElement() ?? .original
        state.looksUsed[celebrity.id] = remaining.isEmpty ? [chosen.rawValue] : Array(used) + [chosen.rawValue]
        save()
        return chosen
    }

    /// A random slice of 4 hints from the pool, every slice getting its turn before a repeat.
    /// Returns nil when there's no pool — the caller falls back to the stored hints.
    func hintSlice(for celebrity: Celebrity) -> [String]? {
        let pool = celebrity.hintPool
        guard pool.count >= 4 else { return nil }
        let starts = Array(0...(pool.count - 4))
        let used = Set(state.windowsUsed[celebrity.id] ?? [])
        let remaining = starts.filter { !used.contains($0) }
        guard let start = (remaining.isEmpty ? starts : remaining).randomElement() else { return nil }
        state.windowsUsed[celebrity.id] = remaining.isEmpty ? [start] : Array(used) + [start]
        save()
        return Array(pool[start..<(start + 4)])
    }
}
