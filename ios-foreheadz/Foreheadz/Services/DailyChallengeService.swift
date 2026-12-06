import CryptoKit
import Foundation
import Observation
import UserNotifications

/// One finished Daily Challenge attempt.
nonisolated struct DailyResult: Codable, Hashable, Identifiable, Sendable {
    var id: String { dayKey }
    let dayKey: String
    let number: Int
    let celebrityID: String
    let celebrityName: String
    let correct: Bool
    let points: Int
    let seconds: Double
    let date: Date
}

/// An attempt started but never finished (app quit mid-round). Resolves to a miss.
nonisolated struct DailyPending: Codable, Hashable, Sendable {
    let dayKey: String
    let number: Int
    let celebrityID: String
    let celebrityName: String
}

/// Everything the Daily Challenge needs for one round.
nonisolated struct DailyPuzzle: Sendable {
    let dayKey: String
    let number: Int
    let celebrity: Celebrity
    let look: ForeheadLook
    let hints: [String]
    let options: [String]
}

/// Noon-to-noon date math shared by the button, the game and the reminder.
nonisolated enum DailySchedule {
    /// The active period is keyed by the calendar date 12 hours ago, so each
    /// challenge runs from one local noon to the next.
    static func dayKey(for date: Date = .now) -> String {
        let anchor = date.addingTimeInterval(-12 * 3600)
        let parts = Calendar.current.dateComponents([.year, .month, .day], from: anchor)
        return String(format: "%04d-%02d-%02d", parts.year ?? 0, parts.month ?? 0, parts.day ?? 0)
    }

    /// Daily #1 is the first period starting after 2026-01-01 (UTC-anchored so DST never shifts the count).
    static func dailyNumber(for dayKey: String) -> Int {
        let parts = dayKey.split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3 else { return 1 }
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(identifier: "UTC") ?? .current
        let day = calendar.date(from: DateComponents(year: parts[0], month: parts[1], day: parts[2], hour: 12)) ?? .distantPast
        let era = calendar.date(from: DateComponents(year: 2026, month: 1, day: 1, hour: 12)) ?? .distantPast
        return max(1, (calendar.dateComponents([.day], from: era, to: day).day ?? 0) + 1)
    }

    /// The next noon: when the current challenge ends and the next unlocks.
    static func nextNoon(after date: Date = .now) -> Date {
        let calendar = Calendar.current
        let anchor = calendar.date(byAdding: .hour, value: -12, to: date) ?? date
        let noon = calendar.date(bySettingHour: 12, minute: 0, second: 0, of: calendar.startOfDay(for: anchor)) ?? date
        return noon > date ? noon : (calendar.date(byAdding: .day, value: 1, to: noon) ?? date)
    }

    /// "3h 12m" style countdown to the next challenge.
    static func countdownText(after date: Date = .now) -> String {
        let remaining = max(0, nextNoon(after: date).timeIntervalSince(date))
        let hours = Int(remaining) / 3600
        let minutes = (Int(remaining) % 3600) / 60
        if hours > 0 { return "\(hours)h \(minutes)m" }
        return "\(max(1, minutes))m"
    }
}

/// SplitMix64 — a tiny deterministic PRNG so both platforms deal identical rounds.
nonisolated struct SplitMix64 {
    var state: UInt64

    mutating func next() -> UInt64 {
        state &+= 0x9E3779B97F4A7C15
        var z = state
        z = (z ^ (z >> 30)) &* 0xBF58476D1CE4E5B9
        z = (z ^ (z >> 27)) &* 0x94D049BB133111EB
        return z ^ (z >> 31)
    }
}

nonisolated extension Array {
    mutating func shuffleSeeded(with rng: inout SplitMix64) {
        for index in indices.reversed() {
            let swap = Int(rng.next() % UInt64(index + 1))
            swapAt(index, swap)
        }
    }
}

nonisolated enum SHA256Digest {
    static func of(_ value: String) -> [UInt8] {
        Array(SHA256.hash(data: Data(value.utf8)))
    }

    static func read(_ bytes: [UInt8], at offset: Int) -> UInt64 {
        var result: UInt64 = 0
        for byte in bytes[offset..<(offset + 8)] { result = (result << 8) | UInt64(byte) }
        return result
    }
}

/// Picks today's face with a fixed date rule: everyone worldwide, offline included,
/// sees the same forehead — from the whole roster, locked packs included.
nonisolated enum DailyFacePicker {
    static func puzzle(from celebrities: [Celebrity], dayKey: String) -> DailyPuzzle? {
        guard !celebrities.isEmpty else { return nil }
        // Sorted by id so feed order never changes the draw.
        let roster = celebrities.sorted { $0.id < $1.id }
        let digest = SHA256Digest.of("foreheadz-daily-\(dayKey)")
        let faceSeed = SHA256Digest.read(digest, at: 0)
        let lookSeed = SHA256Digest.read(digest, at: 8)
        let hintSeed = SHA256Digest.read(digest, at: 16)
        var rng = SplitMix64(state: SHA256Digest.read(digest, at: 24))

        let celebrity = roster[Int(faceSeed % UInt64(roster.count))]
        let look = ForeheadLook(rawValue: Int(lookSeed % 4)) ?? .original

        let pool = celebrity.hintPool
        let hints: [String]
        if pool.count >= 4 {
            let starts = Array(0...(pool.count - 4))
            let start = starts[Int(hintSeed % UInt64(starts.count))]
            hints = Array(pool[start..<(start + 4)])
        } else {
            hints = celebrity.hints
        }

        let others = roster.filter { $0.name != celebrity.name }
        let sameBoth = others.filter { $0.gender == celebrity.gender && $0.category == celebrity.category }
        let sameGender = others.filter { $0.gender == celebrity.gender && $0.category != celebrity.category }
        let rest = others.filter { $0.gender != celebrity.gender }
        var wrong = (sameBoth + sameGender + rest).map(\.name)
        wrong.shuffleSeeded(with: &rng)
        var options = [celebrity.name] + wrong.prefix(3)
        options.shuffleSeeded(with: &rng)

        return DailyPuzzle(
            dayKey: dayKey,
            number: DailySchedule.dailyNumber(for: dayKey),
            celebrity: celebrity,
            look: look,
            hints: hints,
            options: options
        )
    }
}

/// State and bookkeeping for the Daily Challenge: today's try, results,
/// history and the noon reminder.
@Observable
final class DailyChallengeService {
    static let shared = DailyChallengeService()
    nonisolated static let reminderID = "foreheadz.daily.reminder"
    static let roundSeconds = 8

    private let defaults = UserDefaults.standard

    private(set) var dayKey: String
    private(set) var dailyNumber: Int
    private(set) var hasPlayedToday: Bool
    private(set) var todayResult: DailyResult?
    private(set) var history: [DailyResult]
    private(set) var remindersEnabled: Bool
    private var pending: DailyPending?

    private init() {
        history = (defaults.data(forKey: "daily.history"))
            .flatMap { try? JSONDecoder().decode([DailyResult].self, from: $0) } ?? []
        remindersEnabled = defaults.bool(forKey: "daily.reminders")
        pending = defaults.data(forKey: "daily.pending")
            .flatMap { try? JSONDecoder().decode(DailyPending.self, from: $0) }
        let key = DailySchedule.dayKey()
        dayKey = key
        dailyNumber = DailySchedule.dailyNumber(for: key)
        hasPlayedToday = false
        todayResult = nil
        resolveAbandonedAttempt()
        revalidate()
        refreshScheduledReminders()
    }

    /// Recomputes the active period and today's stored result.
    func revalidate() {
        let key = DailySchedule.dayKey()
        dayKey = key
        dailyNumber = DailySchedule.dailyNumber(for: key)
        hasPlayedToday = defaults.string(forKey: "daily.playedDayKey") == key
        todayResult = history.first { $0.dayKey == key }
    }

    /// Launch only: a still-pending attempt means the app was closed mid-round,
    /// so that burned try counts as a miss. Never runs during a live round.
    private func resolveAbandonedAttempt() {
        if let pending {
            if history.first(where: { $0.dayKey == pending.dayKey }) == nil {
                append(DailyResult(
                    dayKey: pending.dayKey,
                    number: pending.number,
                    celebrityID: pending.celebrityID,
                    celebrityName: pending.celebrityName,
                    correct: false,
                    points: 0,
                    seconds: 0,
                    date: .now
                ))
            }
            self.pending = nil
            defaults.removeObject(forKey: "daily.pending")
        }
    }

    /// Builds today's round from the whole roster — locked packs included.
    func makePuzzle() -> DailyPuzzle? {
        revalidate()
        return DailyFacePicker.puzzle(from: CelebrityCatalog.shared.celebrities, dayKey: dayKey)
    }

    /// Burns today's try the moment the round starts.
    func beginAttempt(for puzzle: DailyPuzzle) {
        defaults.set(puzzle.dayKey, forKey: "daily.playedDayKey")
        pending = DailyPending(
            dayKey: puzzle.dayKey,
            number: puzzle.number,
            celebrityID: puzzle.celebrity.id,
            celebrityName: puzzle.celebrity.name
        )
        if let data = try? JSONEncoder().encode(pending) { defaults.set(data, forKey: "daily.pending") }
        revalidate()
    }

    /// Stores the outcome. Idempotent per day, so quitting during the reveal
    /// never double-counts.
    func record(puzzle: DailyPuzzle, correct: Bool, points: Int, seconds: Double) {
        defer { revalidate() }
        guard history.first(where: { $0.dayKey == puzzle.dayKey }) == nil else {
            pending = nil
            defaults.removeObject(forKey: "daily.pending")
            return
        }
        append(DailyResult(
            dayKey: puzzle.dayKey,
            number: puzzle.number,
            celebrityID: puzzle.celebrity.id,
            celebrityName: puzzle.celebrity.name,
            correct: correct,
            points: points,
            seconds: seconds,
            date: .now
        ))
        pending = nil
        defaults.removeObject(forKey: "daily.pending")
        requestPermissionIfNeeded()
    }

    private func append(_ result: DailyResult) {
        history.append(result)
        // Every finished Daily (a quit counts as a miss) goes to the worldwide board.
        WorldBoardService.shared.enqueue(result)
        if history.count > 60 { history.removeFirst(history.count - 60) }
        if let data = try? JSONEncoder().encode(history) { defaults.set(data, forKey: "daily.history") }
    }

    // MARK: Reminders

    func toggleReminders() {
        setReminders(!remindersEnabled)
    }

    func setReminders(_ enabled: Bool) {
        guard enabled else {
            remindersEnabled = false
            defaults.set(false, forKey: "daily.reminders")
            UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [Self.reminderID])
            return
        }
        requestAuthorization { [weak self] granted in
            self?.remindersEnabled = granted
            self?.defaults.set(granted, forKey: "daily.reminders")
            if granted { self?.scheduleReminder() }
        }
    }

    /// Wipes every pending reminder (including the old 9 AM one from earlier builds,
    /// which used a different identifier) and re-registers only the noon reminder.
    private func refreshScheduledReminders() {
        UNUserNotificationCenter.current().removeAllPendingNotificationRequests()
        if remindersEnabled { scheduleReminder() }
    }

    private func scheduleReminder() {
        var components = DateComponents()
        components.hour = 12
        components.minute = 0
        let content = UNMutableNotificationContent()
        content.title = "Today's Forehead is live"
        content.body = "Foreheadz Daily Challenge — 8 seconds, one shot 🧠"
        content.sound = .default
        let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: true)
        let request = UNNotificationRequest(identifier: Self.reminderID, content: content, trigger: trigger)
        UNUserNotificationCenter.current().add(request)
    }

    /// After the first Daily finishes, quietly set up the noon reminder.
    private func requestPermissionIfNeeded() {
        guard history.count == 1, !defaults.bool(forKey: "daily.notifAsked") else { return }
        defaults.set(true, forKey: "daily.notifAsked")
        requestAuthorization { [weak self] granted in
            self?.remindersEnabled = granted
            self?.defaults.set(granted, forKey: "daily.reminders")
            if granted { self?.scheduleReminder() }
        }
    }

    private func requestAuthorization(_ completion: @escaping @MainActor (Bool) -> Void) {
        let center = UNUserNotificationCenter.current()
        center.requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
            Task { @MainActor in completion(granted) }
        }
    }
}
