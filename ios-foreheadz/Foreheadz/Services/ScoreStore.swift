import Foundation
import Observation

nonisolated struct ScoreEntry: Codable, Identifiable, Hashable, Sendable {
    var id = UUID()
    let playerName: String
    let score: Int
    let correct: Int
    let mode: GameMode
    let date: Date
}

/// Local persistence for high score, player/team names and leaderboard.
@Observable
final class ScoreStore {
    private let defaults = UserDefaults.standard

    var highScore: Int { didSet { defaults.set(highScore, forKey: "forehead_highscore") } }
    var playerName: String { didSet { defaults.set(playerName, forKey: "playerName") } }
    var team1: String { didSet { defaults.set(team1, forKey: "h2h_team1") } }
    var team2: String { didSet { defaults.set(team2, forKey: "h2h_team2") } }
    private(set) var entries: [ScoreEntry]

    init() {
        highScore = defaults.integer(forKey: "forehead_highscore")
        playerName = defaults.string(forKey: "playerName") ?? ""
        team1 = defaults.string(forKey: "h2h_team1") ?? ""
        team2 = defaults.string(forKey: "h2h_team2") ?? ""
        if let data = defaults.data(forKey: "leaderboard"),
           let decoded = try? JSONDecoder().decode([ScoreEntry].self, from: data) {
            entries = decoded
        } else {
            entries = []
        }
    }

    func record(_ entry: ScoreEntry) {
        guard entry.score > 0 else { return }
        entries.append(entry)
        entries.sort { $0.score > $1.score }
        entries = Array(entries.prefix(50))
        if let data = try? JSONEncoder().encode(entries) {
            defaults.set(data, forKey: "leaderboard")
        }
    }

    func top(for mode: GameMode?) -> [ScoreEntry] {
        let filtered = mode.map { m in entries.filter { $0.mode == m } } ?? entries
        return Array(filtered.prefix(20))
    }
}
