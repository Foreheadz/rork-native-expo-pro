import Foundation

/// A guessable celebrity, mirroring the Base44 `Celebrity` entity.
nonisolated struct Celebrity: Identifiable, Hashable, Sendable {
    let id: String
    let name: String
    let imageURL: URL
    /// Four progressively easier hints.
    let hints: [String]
    /// Pool of up to 20 progressively easier hints (admin feed only). Empty = fall back to `hints`.
    let hintPool: [String]
    /// actor / musician / athlete / politician / other (nil when unset in Base44).
    let category: String?
    /// male / female / animated.
    let gender: String?
    let difficulty: String?
    /// Percentage of the image hidden from the bottom (0–100), tuned per image in Base44.
    let maskHeight: Double
    /// Image version from the admin feed. Version 1 matches the bundled copy; higher means the image was replaced.
    let imageVersion: Int
    /// Purchasable pack id from the admin feed ("pack_toons", …). Nil = free content or bundled copy.
    let pack: String?
    /// True for a player-made forehead from My Foreheadz (photo stored on the phone).
    var isCustom: Bool = false
    /// Vertical position (0 top … 1 bottom) of the square crop window inside a custom photo.
    var cropOffset: Double = 0.05
    /// Horizontal position (0 left … 1 right) of the crop window inside a custom photo.
    var cropX: Double = 0.5
    /// Zoom past "cover the square" for a custom photo (1 … 3).
    var cropZoom: Double = 1
}

/// Raw Base44 record. Every field is optional so a partially filled row never breaks decoding.
nonisolated struct CelebrityRecord: Decodable, Sendable {
    let id: String?
    let name: String?
    let image_url: String?
    let hints: [String]?
    let hint_pool: [String]?
    let category: String?
    let gender: String?
    let difficulty: String?
    let maskHeight: Double?
    let in_game: Bool?
    let pack: String?

    /// Returns a playable celebrity, or nil when the row is inactive or incomplete.
    func toCelebrity() -> Celebrity? {
        guard in_game != false,
              let name = name?.trimmingCharacters(in: .whitespacesAndNewlines), !name.isEmpty,
              let raw = image_url, let url = URL(string: raw) else { return nil }
        let imageVersion = URLComponents(url: url, resolvingAgainstBaseURL: false)?.queryItems?
            .first(where: { $0.name == "v" })?.value.flatMap { Int($0) } ?? 0
        return Celebrity(
            id: id ?? name,
            name: name,
            imageURL: url,
            hints: hints ?? [],
            hintPool: hint_pool ?? [],
            category: category,
            gender: gender,
            difficulty: difficulty,
            maskHeight: maskHeight ?? 65,
            imageVersion: imageVersion,
            pack: pack
        )
    }
}
