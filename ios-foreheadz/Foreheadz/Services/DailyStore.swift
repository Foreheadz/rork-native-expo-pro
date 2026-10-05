import Foundation
import Observation

/// One finished Daily Challenge attempt, kept as local history.
nonisolated struct DailyRecord: Codable, Identifiable, Hashable, Sendable {
    var id: String { dayKey }
    let dayKey: String
    let day: Int
    let faceName: String
    let score: Int
    let solved: Bool
    /// Seconds from reveal to answer (a full round on a miss or timeout).
    let reactionSeconds: Double
    let playedAt: Date
}

/// Local persistence for the Daily Challenge: one attempt per UTC day, the history
/// behind the Leaderboard's Daily section, and the reminder preference.
@Observable
final class DailyStore {
    static let shared = DailyStore()

    private let defaults = UserDefaults.standard
    private(set) var playedDayKey: String?
    private(set) var history: [DailyRecord] = []
    private(set) var remindersAsked = false
    private(set) var remindersEnabled = false

    private enum Keys {
        static let played = "daily.playedDayKey"
        static let history = "daily.history"
        static let asked = "daily.remindersAsked"
        static let enabled = "daily.remindersEnabled"
    }

    private init() {
        playedDayKey = defaults.string(forKey: Keys.played)
        if let data = defaults.data(forKey: Keys.history),
           let decoded = try? JSONDecoder().decode([DailyRecord].self, from: data) {
            history = decoded
        }
        remindersAsked = defaults.bool(forKey: Keys.asked)
        remindersEnabled = defaults.bool(forKey: Keys.enabled)
    }

    func hasPlayed(_ dayKey: String) -> Bool { playedDayKey == dayKey }

    func record(for dayKey: String) -> DailyRecord? {
        history.first { $0.dayKey == dayKey }
    }

    /// Consumes today's single attempt. Returns false when today is already spent.
    func consumeAttempt(dayKey: String) -> Bool {
        guard playedDayKey != dayKey else { return false }
        playedDayKey = dayKey
        defaults.set(dayKey, forKey: Keys.played)
        return true
    }

    func record(_ record: DailyRecord) {
        history.removeAll { $0.dayKey == record.dayKey }
        history.append(record)
        history.sort { $0.dayKey > $1.dayKey }
        history = Array(history.prefix(90))
        if let data = try? JSONEncoder().encode(history) {
            defaults.set(data, forKey: Keys.history)
        }
    }

    func setRemindersAsked() {
        guard !remindersAsked else { return }
        remindersAsked = true
        defaults.set(true, forKey: Keys.asked)
    }

    func setRemindersEnabled(_ enabled: Bool) {
        guard remindersEnabled != enabled else { return }
        remindersEnabled = enabled
        defaults.set(enabled, forKey: Keys.enabled)
    }
}
