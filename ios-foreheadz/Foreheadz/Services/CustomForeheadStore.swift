import Observation
import UIKit

/// The player's own Foreheadz, kept in Application Support so they survive relaunches.
/// Each one is a JSON entry plus a downscaled photo file.
@Observable
final class CustomForeheadStore {
    static let shared = CustomForeheadStore()

    /// At most this many custom faces are mixed into one game.
    /// One of the player's own faces shows up once every this many games.
    static let gamesPerCustom = 3

    private(set) var items: [CustomForehead] = []

    /// When on, custom faces are mixed into Single Player and Head to Head.
    var mixIn: Bool {
        didSet { UserDefaults.standard.set(mixIn, forKey: Self.mixInKey) }
    }

    private static let mixInKey = "customForeheadzMixIn"

    private let directory: URL = {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? FileManager.default.temporaryDirectory
        let dir = base.appendingPathComponent("CustomForeheadz", isDirectory: true)
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        return dir
    }()

    private var indexURL: URL { directory.appendingPathComponent("foreheadz.json") }

    private init() {
        mixIn = UserDefaults.standard.object(forKey: Self.mixInKey) as? Bool ?? true
        if let data = try? Data(contentsOf: indexURL),
           let decoded = try? JSONDecoder().decode([CustomForehead].self, from: data) {
            items = decoded.filter { FileManager.default.fileExists(atPath: imageURL(for: $0.id).path) }
        }
    }

    func imageURL(for id: String) -> URL {
        directory.appendingPathComponent("\(id).jpg")
    }

    /// Faces the round picker may use right now (empty when the toggle is off).
    var playable: [Celebrity] {
        guard mixIn else { return [] }
        return items.map { $0.celebrity(imageURL: imageURL(for: $0.id)) }
    }

    func photo(for item: CustomForehead) -> UIImage? {
        guard let data = try? Data(contentsOf: imageURL(for: item.id)) else { return nil }
        return UIImage(data: data)
    }

    /// Adds or updates a face. Pass `photo` when it is new or was replaced.
    @discardableResult
    func save(_ item: CustomForehead, photo: UIImage?) -> Bool {
        if let photo {
            let scaled = CustomForehead.downscaled(photo)
            guard let data = scaled.jpegData(compressionQuality: 0.85) else { return false }
            do {
                try data.write(to: imageURL(for: item.id), options: .atomic)
            } catch {
                print("Custom forehead photo save failed: \(error)")
                return false
            }
        }
        var updated = item
        updated.updatedAt = Date()
        if let index = items.firstIndex(where: { $0.id == item.id }) {
            items[index] = updated
        } else {
            items.insert(updated, at: 0)
        }
        persist()
        forgetPortrait(id: item.id)
        return true
    }

    func delete(_ item: CustomForehead) {
        items.removeAll { $0.id == item.id }
        try? FileManager.default.removeItem(at: imageURL(for: item.id))
        persist()
        forgetPortrait(id: item.id)
    }

    private func persist() {
        do {
            let data = try JSONEncoder().encode(items)
            try data.write(to: indexURL, options: .atomic)
        } catch {
            print("Custom foreheadz save failed: \(error)")
        }
    }

    private func forgetPortrait(id: String) {
        Task { await PortraitService.shared.forget(id: "custom-\(id)") }
    }
}
