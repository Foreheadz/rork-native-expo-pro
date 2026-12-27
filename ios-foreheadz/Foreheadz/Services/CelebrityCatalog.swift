import Foundation
import Observation

/// The celebrity roster, merged from three sources:
/// 1. the bundled snapshot (works offline),
/// 2. the live Base44 table,
/// 3. celebrities in the Foreheadz Admin studio (imported built-ins + new ones).
/// Admin versions win over local copies with the same name, and the feed's
/// `hidden` list removes deleted or switched-off celebrities from every source.
@Observable
final class CelebrityCatalog {
    static let shared = CelebrityCatalog()

    private static let base44URL = URL(string: "https://base44.app/api/apps/69a4a6e103289c5333a9aeab/entities/Celebrity?limit=5000")!
    private static let fallbackBackend = "https://native-expo-pro-backend.rork.app"
    private static var adminFeedURL: URL? {
        let base = Config.EXPO_PUBLIC_RORK_FUNCTIONS_URL.isEmpty ? fallbackBackend : Config.EXPO_PUBLIC_RORK_FUNCTIONS_URL
        return URL(string: base.hasSuffix("/") ? "\(base)feed" : "\(base)/feed")
    }
    private static var cachesDir: URL {
        FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0]
    }
    private static var baseCacheFile: URL { cachesDir.appendingPathComponent("celebrities-live.json") }
    private static var adminCacheFile: URL { cachesDir.appendingPathComponent("celebrities-admin.json") }

    private(set) var celebrities: [Celebrity]
    private var baseList: [Celebrity]
    private var adminList: [Celebrity]
    private var hiddenNames: Set<String>
    private var refreshTask: Task<Void, Never>?

    init() {
        let cachedBase = (try? Data(contentsOf: Self.baseCacheFile)).flatMap { Self.parse($0, minimum: 4) }
        let bundled = Bundle.main.url(forResource: "celebrities", withExtension: "json")
            .flatMap { try? Data(contentsOf: $0) }
            .flatMap { Self.parse($0, minimum: 4) }
        let cachedAdmin = (try? Data(contentsOf: Self.adminCacheFile)).flatMap { Self.parse($0, minimum: 0) }
        let base = cachedBase?.list ?? bundled?.list ?? []
        let admin = cachedAdmin?.list ?? []
        let hidden = cachedAdmin?.hidden ?? []
        baseList = base
        adminList = admin
        hiddenNames = hidden
        celebrities = Self.merge(base, admin, hidden: hidden)
    }

    /// Pulls the latest Base44 roster and admin feed once per launch.
    func refresh() {
        guard refreshTask == nil else { return }
        refreshTask = Task { [weak self] in
            let feedURL = Self.adminFeedURL
            async let base = Self.fetch(Self.base44URL, appId: "69a4a6e103289c5333a9aeab", minimum: 4)
            async let admin = Self.fetchOptional(feedURL, minimum: 0)
            let (freshBase, freshAdmin) = await (base, admin)
            guard let self else { return }
            if let freshBase {
                self.baseList = freshBase.list
                try? freshBase.data.write(to: Self.baseCacheFile, options: .atomic)
            }
            if let freshAdmin {
                self.adminList = freshAdmin.list
                self.hiddenNames = freshAdmin.hidden
                try? freshAdmin.data.write(to: Self.adminCacheFile, options: .atomic)
            }
            self.celebrities = Self.merge(self.baseList, self.adminList, hidden: self.hiddenNames)
        }
    }

    nonisolated private static func fetchOptional(_ url: URL?, minimum: Int) async -> FetchResult? {
        guard let url else { return nil }
        return await fetch(url, appId: nil, minimum: minimum)
    }

    nonisolated private static func fetch(_ url: URL, appId: String?, minimum: Int) async -> FetchResult? {
        do {
            var request = URLRequest(url: url)
            request.timeoutInterval = 15
            request.cachePolicy = .reloadIgnoringLocalCacheData
            if let appId { request.setValue(appId, forHTTPHeaderField: "X-App-Id") }
            var (data, response) = try await URLSession.shared.data(for: request)
            // A cold backend can answer a brief 503 before it's ready; one retry covers it.
            if (response as? HTTPURLResponse)?.statusCode == 503 {
                try await Task.sleep(for: .seconds(1.5))
                (data, response) = try await URLSession.shared.data(for: request)
            }
            guard (response as? HTTPURLResponse)?.statusCode == 200,
                  let parsed = parse(data, minimum: minimum) else { return nil }
            return FetchResult(list: parsed.list, hidden: parsed.hidden, data: data)
        } catch {
            print("Roster refresh failed for \(url.host() ?? "source"); using local copy")
            return nil
        }
    }

    nonisolated private struct FetchResult {
        let list: [Celebrity]
        let hidden: Set<String>
        let data: Data
    }

    /// Admin feed shape: `{ celebrities: [...], hidden: [...] }`. Plain arrays (Base44, old cache) also decode.
    nonisolated private struct FeedEnvelope: Decodable {
        let celebrities: [CelebrityRecord]?
        let hidden: [String]?
    }

    /// Dedup/hide key: some roster names carry a leading "*" ("* Pikachu"); the feed's
    /// hidden list does not, so keys must ignore it or hidden names leak back in.
    nonisolated private static func nameKey(of name: String) -> String {
        name.trimmingCharacters(in: .whitespaces).trimmingCharacters(in: CharacterSet(charactersIn: "*")).trimmingCharacters(in: .whitespaces).lowercased()
    }

    /// Decodes rows, drops inactive ones and de-duplicates by name.
    nonisolated private static func parse(_ data: Data, minimum: Int) -> (list: [Celebrity], hidden: Set<String>)? {
        let records: [CelebrityRecord]
        let hidden: Set<String>
        if let envelope = try? JSONDecoder().decode(FeedEnvelope.self, from: data) {
            records = envelope.celebrities ?? []
            hidden = Set((envelope.hidden ?? []).map { nameKey(of: $0) })
        } else if let array = try? JSONDecoder().decode([CelebrityRecord].self, from: data) {
            records = array
            hidden = []
        } else {
            return nil
        }
        var seen: Set<String> = []
        var result: [Celebrity] = []
        for celebrity in records.compactMap({ $0.toCelebrity() }) {
            let key = nameKey(of: celebrity.name)
            guard !seen.contains(key) else { continue }
            seen.insert(key)
            result.append(celebrity)
        }
        guard result.count >= minimum else { return nil }
        return (result, hidden)
    }

    /// Live per-pack member count from the merged roster. Feed pack data wins;
    /// bundled name matching is the fallback when a copy carries no pack field.
    func memberCount(forPack packID: String) -> Int {
        celebrities.filter { celebrity in
            if let pack = celebrity.pack, !pack.isEmpty { return pack == packID }
            return PackCatalog.pack(containing: celebrity.name)?.id == packID
        }.count
    }

    /// Local roster first; admin versions replace same-named entries in place, the rest are appended.
    nonisolated private static func merge(_ base: [Celebrity], _ admin: [Celebrity], hidden: Set<String>) -> [Celebrity] {
        var adminByName: [String: Celebrity] = [:]
        for celebrity in admin { adminByName[nameKey(of: celebrity.name)] = celebrity }
        var seen: Set<String> = []
        var result: [Celebrity] = []
        for celebrity in base {
            let key = nameKey(of: celebrity.name)
            guard !hidden.contains(key), !seen.contains(key) else { continue }
            seen.insert(key)
            result.append(adminByName.removeValue(forKey: key) ?? celebrity)
        }
        for celebrity in admin {
            let key = nameKey(of: celebrity.name)
            guard !hidden.contains(key), !seen.contains(key) else { continue }
            seen.insert(key)
            result.append(celebrity)
        }
        return result
    }
}
