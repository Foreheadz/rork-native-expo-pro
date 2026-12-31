import Foundation
import Observation

/// Your place on one Daily, as the server reports it right after a submit.
nonisolated struct WorldStanding: Codable, Hashable, Sendable {
    let daily: Int
    let total: Int
    let solved: Int
    let solvedPercent: Int
    let rank: Int?
    let percentBeaten: Int?
    let correct: Bool?
    let streak: Int
    let bestStreak: Int
}

nonisolated struct WorldBoardEntry: Codable, Hashable, Sendable, Identifiable {
    var id: String { "\(rank)-\(name)-\(me)" }
    let rank: Int
    let name: String
    let country: String?
    let points: Int
    let seconds: Double
    let correct: Bool
    let me: Bool
}

nonisolated struct WorldDailyBoard: Codable, Hashable, Sendable {
    let daily: Int
    let total: Int
    let solved: Int
    let solvedPercent: Int
    let top: [WorldBoardEntry]
    let me: WorldBoardEntry?
    let percentBeaten: Int?
}

nonisolated struct WorldStreakEntry: Codable, Hashable, Sendable, Identifiable {
    var id: String { "\(rank)-\(name)-\(me)" }
    let rank: Int
    let name: String
    let country: String?
    let streak: Int
    let best: Int
    let me: Bool
}

nonisolated struct WorldStreakBoard: Codable, Hashable, Sendable {
    let today: Int
    let top: [WorldStreakEntry]
    let me: WorldStreakEntry?
}

nonisolated struct WorldSoloEntry: Codable, Hashable, Sendable, Identifiable {
    var id: String { "\(rank)-\(name)-\(me)" }
    let rank: Int
    let name: String
    let country: String?
    let score: Int
    let correct: Int
    let me: Bool
}

nonisolated struct WorldSoloBoard: Codable, Hashable, Sendable {
    let mode: String
    let total: Int
    let top: [WorldSoloEntry]
    let me: WorldSoloEntry?
}

/// A Single Player best waiting to reach the server (one per mode).
nonisolated struct PendingSoloScore: Codable, Hashable, Sendable {
    let score: Int
    let correct: Int
}

/// A finished Daily waiting to reach the server (sent again until it does).
nonisolated struct PendingWorldScore: Codable, Hashable, Sendable {
    let daily: Int
    let correct: Bool
    let points: Int
    let seconds: Double
}

/// Worldwide Daily board: sends each finished Daily once, queues it while offline,
/// and loads the shared Daily and Streak boards. Anonymous: a random id per install.
@Observable
final class WorldBoardService {
    static let shared = WorldBoardService()

    private let defaults = UserDefaults.standard
    private static let fallbackBackend = "https://native-expo-pro-backend.rork.app"

    let deviceID: String
    private(set) var standings: [Int: WorldStanding]
    private(set) var pending: [PendingWorldScore]
    private(set) var sending: Set<Int> = []
    private(set) var pendingSolo: [String: PendingSoloScore]
    private var flushing = false

    private init() {
        if let saved = defaults.string(forKey: "board.deviceID") {
            deviceID = saved
        } else {
            let fresh = UUID().uuidString
            defaults.set(fresh, forKey: "board.deviceID")
            deviceID = fresh
        }
        standings = defaults.data(forKey: "board.standings")
            .flatMap { try? JSONDecoder().decode([Int: WorldStanding].self, from: $0) } ?? [:]
        pending = defaults.data(forKey: "board.pending")
            .flatMap { try? JSONDecoder().decode([PendingWorldScore].self, from: $0) } ?? []
        pendingSolo = defaults.data(forKey: "board.pendingSolo")
            .flatMap { try? JSONDecoder().decode([String: PendingSoloScore].self, from: $0) } ?? [:]
    }

    private static func url(_ path: String, query: [URLQueryItem] = []) -> URL? {
        let raw = Config.EXPO_PUBLIC_RORK_FUNCTIONS_URL.isEmpty ? fallbackBackend : Config.EXPO_PUBLIC_RORK_FUNCTIONS_URL
        let base = raw.hasSuffix("/") ? String(raw.dropLast()) : raw
        var components = URLComponents(string: base + path)
        if !query.isEmpty { components?.queryItems = query }
        return components?.url
    }

    private var playerName: String {
        defaults.string(forKey: "playerName") ?? ""
    }

    func isPending(_ daily: Int) -> Bool {
        pending.contains { $0.daily == daily }
    }

    /// Queues a finished Daily and tries to send it right away.
    func enqueue(_ result: DailyResult) {
        guard standings[result.number] == nil, !isPending(result.number) else { return }
        pending.append(PendingWorldScore(
            daily: result.number,
            correct: result.correct,
            points: result.correct ? result.points : 0,
            seconds: result.correct ? result.seconds : Double(DailyChallengeService.roundSeconds)
        ))
        savePending()
        Task { await flush() }
    }

    /// Queues a finished Single Player game; only the best unsent score per mode is kept.
    func enqueueSolo(mode: GameMode, score: Int, correct: Int) {
        guard score > 0, correct > 0, score > (pendingSolo[mode.rawValue]?.score ?? 0) else { return }
        pendingSolo[mode.rawValue] = PendingSoloScore(score: score, correct: correct)
        saveSolo()
        Task { await flush() }
    }

    private func flushSolo() async {
        for (mode, score) in pendingSolo {
            guard let url = Self.url("/board/solo") else { return }
            var request = URLRequest(url: url, timeoutInterval: 12)
            request.httpMethod = "POST"
            request.setValue("application/json", forHTTPHeaderField: "Content-Type")
            let body: [String: Any] = [
                "device": deviceID,
                "mode": mode,
                "name": playerName,
                "score": score.score,
                "correct": score.correct,
            ]
            request.httpBody = try? JSONSerialization.data(withJSONObject: body)
            guard let (_, response) = try? await URLSession.shared.data(for: request) else { continue }
            let status = (response as? HTTPURLResponse)?.statusCode ?? 0
            // Sent, or refused for good. Anything else is retried later.
            if ((200..<300).contains(status) || status == 400 || status == 422), pendingSolo[mode] == score {
                pendingSolo[mode] = nil
                saveSolo()
            }
        }
    }

    private func saveSolo() {
        if let data = try? JSONEncoder().encode(pendingSolo) { defaults.set(data, forKey: "board.pendingSolo") }
    }

    func loadSolo(_ mode: GameMode) async throws -> WorldSoloBoard {
        guard let url = Self.url("/board/solo", query: [
            URLQueryItem(name: "mode", value: mode.rawValue),
            URLQueryItem(name: "device", value: deviceID),
        ]) else { throw URLError(.badURL) }
        let (data, _) = try await URLSession.shared.data(from: url)
        return try JSONDecoder().decode(WorldSoloBoard.self, from: data)
    }

    /// Sends everything still queued. Safe to call often (launch, foreground, result screen).
    func flush() async {
        guard !flushing, !pending.isEmpty || !pendingSolo.isEmpty else { return }
        flushing = true
        defer { flushing = false }
        await flushSolo()
        for score in pending {
            sending.insert(score.daily)
            let outcome = await send(score)
            sending.remove(score.daily)
            switch outcome {
            case .stored(let standing):
                standings[score.daily] = standing
                pending.removeAll { $0.daily == score.daily }
            case .rejected:
                // The server will never take it (too old, or invalid): stop retrying.
                pending.removeAll { $0.daily == score.daily }
            case .offline:
                saveAll()
                return
            }
        }
        saveAll()
    }

    private enum Outcome { case stored(WorldStanding), rejected, offline }

    private func send(_ score: PendingWorldScore) async -> Outcome {
        guard let url = Self.url("/board/submit") else { return .offline }
        var request = URLRequest(url: url, timeoutInterval: 12)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        let body: [String: Any] = [
            "device": deviceID,
            "daily": score.daily,
            "name": playerName,
            "correct": score.correct,
            "points": score.points,
            "seconds": score.seconds,
        ]
        request.httpBody = try? JSONSerialization.data(withJSONObject: body)
        do {
            let (data, response) = try await URLSession.shared.data(for: request)
            let status = (response as? HTTPURLResponse)?.statusCode ?? 0
            if (200..<300).contains(status), let standing = try? JSONDecoder().decode(WorldStanding.self, from: data) {
                return .stored(standing)
            }
            // Only a real refusal drops the score; "busy" and other errors retry later.
            if status == 400 || status == 422 { return .rejected }
            return .offline
        } catch {
            return .offline
        }
    }

    func loadDaily(_ daily: Int) async throws -> WorldDailyBoard {
        guard let url = Self.url("/board/daily", query: [
            URLQueryItem(name: "daily", value: String(daily)),
            URLQueryItem(name: "device", value: deviceID),
        ]) else { throw URLError(.badURL) }
        let (data, _) = try await URLSession.shared.data(from: url)
        return try JSONDecoder().decode(WorldDailyBoard.self, from: data)
    }

    func loadStreaks() async throws -> WorldStreakBoard {
        guard let url = Self.url("/board/streaks", query: [URLQueryItem(name: "device", value: deviceID)]) else {
            throw URLError(.badURL)
        }
        let (data, _) = try await URLSession.shared.data(from: url)
        return try JSONDecoder().decode(WorldStreakBoard.self, from: data)
    }

    /// Updates the name shown on the board (also used for future scores).
    func rename(_ name: String) async {
        defaults.set(name, forKey: "playerName")
        guard let url = Self.url("/board/name") else { return }
        var request = URLRequest(url: url, timeoutInterval: 12)
        request.httpMethod = "POST"
        request.setValue("application/json", forHTTPHeaderField: "Content-Type")
        request.httpBody = try? JSONSerialization.data(withJSONObject: ["device": deviceID, "name": name])
        _ = try? await URLSession.shared.data(for: request)
    }

    private func savePending() {
        if let data = try? JSONEncoder().encode(pending) { defaults.set(data, forKey: "board.pending") }
    }

    private func saveAll() {
        savePending()
        // Keep the 30 most recent standings.
        let recent = standings.keys.sorted().suffix(30)
        standings = standings.filter { recent.contains($0.key) }
        if let data = try? JSONEncoder().encode(standings) { defaults.set(data, forKey: "board.standings") }
    }
}

nonisolated enum CountryFlag {
    /// "US" → 🇺🇸; unknown → 🌍.
    static func emoji(_ code: String?) -> String {
        guard let code, code.count == 2 else { return "🌍" }
        var result = ""
        for scalar in code.uppercased().unicodeScalars {
            guard let flag = UnicodeScalar(127397 + scalar.value) else { return "🌍" }
            result.unicodeScalars.append(flag)
        }
        return result
    }
}
