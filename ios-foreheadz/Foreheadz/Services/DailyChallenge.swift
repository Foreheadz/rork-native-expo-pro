import Foundation
import Observation

/// One shared Daily Challenge face: the same forehead for every player on the same UTC day.
nonisolated struct DailyFace: Codable, Equatable, Sendable {
    let date: String
    let day: Int
    let name: String?
}

/// The pure date rule the server and the apps share, so an offline phone computes the
/// exact same face: FNV-1a 32-bit hash of the UTC day key, modulo the alphabetically
/// sorted roster. Day 1 = 2026-01-01 UTC. Keep in sync with `functions/catalog.ts`.
nonisolated enum DailyRule {
    /// Days from 1970-01-01 UTC to 2026-01-01 UTC.
    private static let epochDays = 20_454

    static func dayKey(at date: Date = .now) -> String {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(secondsFromGMT: 0) ?? .current
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year ?? 2026, parts.month ?? 1, parts.day ?? 1)
    }

    static func dayNumber(at date: Date = .now) -> Int {
        Int(date.timeIntervalSince1970 / 86_400) - epochDays + 1
    }

    static func hash(_ key: String) -> UInt32 {
        var value: UInt32 = 0x811C_9DC5
        for byte in key.utf8 {
            value ^= UInt32(byte)
            value = value &* 1_677_619
        }
        return value
    }

    /// Offline pick from the local roster — the same rule the server runs.
    static func pickFaceName(from names: [String], dayKey: String) -> String? {
        let sorted = Set(names.map { $0.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() }).sorted()
        guard !sorted.isEmpty else { return nil }
        return sorted[Int(hash(dayKey) % UInt32(sorted.count))]
    }

    /// Deterministic daily look so every player faces the same version of the face.
    static func look(for dayKey: String, name: String) -> ForeheadLook {
        let seed = hash("\(dayKey)|\(name.lowercased())")
        return ForeheadLook.allCases[Int(seed % UInt32(ForeheadLook.allCases.count))]
    }

    /// Seconds until the next face lands (UTC midnight).
    static func secondsUntilNextFace(at date: Date = .now) -> TimeInterval {
        let intoDay = date.timeIntervalSince1970.truncatingRemainder(dividingBy: 86_400)
        return 86_400 - intoDay
    }
}

/// Loads today's face: the server's pick first, this morning's cached copy next,
/// and the local date rule as the last resort (offline or cold roster).
@Observable
final class DailyChallengeService {
    static let shared = DailyChallengeService()

    private(set) var face: DailyFace?
    private var loadedDayKey: String?

    private static let fallbackBase = "https://native-expo-pro-backend.rork.app"

    private static var dailyURL: URL? {
        let base = Config.EXPO_PUBLIC_RORK_FUNCTIONS_URL.isEmpty ? fallbackBase : Config.EXPO_PUBLIC_RORK_FUNCTIONS_URL
        return URL(string: base.hasSuffix("/") ? "\(base)daily" : "\(base)/daily")
    }

    private static var cacheFile: URL {
        FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("daily-face.json")
    }

    /// Today's face, ready to play. A cached server answer from earlier today shows
    /// instantly; the network refresh still runs so roster changes land.
    func todaysFace() async -> DailyFace? {
        let today = DailyRule.dayKey()
        if loadedDayKey == today, let face { return face }
        if let cached = cachedFace(), cached.date == today {
            face = cached
            loadedDayKey = today
        }
        await refresh()
        return face
    }

    /// Fetches today's face from the server; falls back to the cache, then the local rule.
    func refresh() async {
        let today = DailyRule.dayKey()
        guard loadedDayKey != today else { return }

        if let url = Self.dailyURL {
            do {
                var request = URLRequest(url: url)
                request.timeoutInterval = 10
                request.cachePolicy = .reloadIgnoringLocalCacheData
                let (data, response) = try await URLSession.shared.data(for: request)
                if (response as? HTTPURLResponse)?.statusCode == 200,
                   let decoded = try? JSONDecoder().decode(DailyFace.self, from: data) {
                    face = decoded
                    loadedDayKey = today
                    try? JSONEncoder().encode(decoded).write(to: Self.cacheFile, options: .atomic)
                    return
                }
            } catch {
                print("Daily face fetch failed; using the local rule")
            }
        }

        if face?.date != today {
            if let cached = cachedFace(), cached.date == today {
                face = cached
            } else {
                let names = CelebrityCatalog.shared.celebrities.map(\.name)
                face = DailyFace(date: today, day: DailyRule.dayNumber(), name: DailyRule.pickFaceName(from: names, dayKey: today))
            }
        }
        loadedDayKey = today
    }

    /// The playable celebrity for a face — the whole roster counts, packs included:
    /// the daily is a free taste of everything.
    func celebrity(for face: DailyFace) -> Celebrity? {
        let roster = CelebrityCatalog.shared.celebrities
        if let name = face.name,
           let match = roster.first(where: { $0.name.caseInsensitiveCompare(name) == .orderedSame }) {
            return match
        }
        // The server picked a face this copy doesn't know yet: fall back to the local rule.
        guard let localName = DailyRule.pickFaceName(from: roster.map(\.name), dayKey: face.date) else { return nil }
        return roster.first { $0.name.caseInsensitiveCompare(localName) == .orderedSame }
    }

    private func cachedFace() -> DailyFace? {
        guard let data = try? Data(contentsOf: Self.cacheFile) else { return nil }
        return try? JSONDecoder().decode(DailyFace.self, from: data)
    }
}
