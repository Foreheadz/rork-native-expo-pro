import UIKit
import UniformTypeIdentifiers

/// Packages one of the player's Foreheadz into a single `.foreheadz` file that can be sent
/// over AirDrop, Messages or Mail and opened by another Foreheadz player. No server involved:
/// the file carries the photo, name and clues together.
nonisolated enum ForeheadShare {
    static let fileExtension = "foreheadz"
    /// The type Foreheadz owns (declared in Foreheadz-Info.plist under UTExportedTypeDeclarations).
    static let contentType = UTType(exportedAs: "app.rork.k9t2t1zfewvhyjbxrxscb.forehead", conformingTo: .data)
    private static let formatVersion = 1
    private static let unsafeFilenameCharacters = CharacterSet(charactersIn: "/\\?%*|\"<>:")

    private struct Payload: Codable {
        var format: Int
        var name: String
        var clues: [String]
        var visibleFraction: Double
        var cropOffset: Double
        var cropX: Double
        var zoom: Double
        var gender: String?
        /// JPEG photo data (base64 inside the JSON).
        var photoData: Data
    }

    /// Writes the share file to a temporary location and returns its URL.
    static func file(for item: CustomForehead, photo: UIImage?) -> URL? {
        guard let photo else { return nil }
        guard let jpeg = CustomForehead.downscaled(photo, maxSide: 1000).jpegData(compressionQuality: 0.8) else {
            return nil
        }
        let payload = Payload(
            format: formatVersion,
            name: item.name,
            clues: item.clues,
            visibleFraction: item.visibleFraction,
            cropOffset: item.cropOffset,
            cropX: item.cropX,
            zoom: item.zoom,
            gender: item.gender,
            photoData: jpeg)
        guard let data = try? JSONEncoder().encode(payload) else { return nil }
        let replaced = item.name.unicodeScalars.map { unsafeFilenameCharacters.contains($0) ? "-" : Character($0) }
        let safeName = String(replaced.prefix(32)).trimmingCharacters(in: .whitespacesAndNewlines)
        let name = safeName.isEmpty ? "Forehead" : safeName
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("\(name).\(fileExtension)")
        do {
            try data.write(to: url, options: .atomic)
        } catch {
            print("Forehead share write failed: \(error)")
            return nil
        }
        return url
    }

    /// Reads a shared file. The forehead comes back with a fresh id, so importing never
    /// overwrites one of the recipient's own Foreheadz.
    static func read(from url: URL) -> (item: CustomForehead, photo: UIImage)? {
        let secured = url.startAccessingSecurityScopedResource()
        defer { if secured { url.stopAccessingSecurityScopedResource() } }
        guard let data = coordinatedData(at: url),
              let payload = try? JSONDecoder().decode(Payload.self, from: data),
              payload.format == formatVersion,
              let photo = UIImage(data: payload.photoData) else { return nil }
        let name = payload.name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !name.isEmpty else { return nil }
        let item = CustomForehead(
            id: UUID().uuidString,
            name: String(name.prefix(24)),
            clues: payload.clues,
            visibleFraction: payload.visibleFraction,
            cropOffset: payload.cropOffset,
            cropX: payload.cropX,
            zoom: payload.zoom,
            gender: payload.gender,
            updatedAt: Date())
        return (item, photo)
    }

    /// Reads through a file coordinator so files from iCloud Drive or another app's
    /// storage are fully available; falls back to a plain read.
    private static func coordinatedData(at url: URL) -> Data? {
        var result: Data?
        var coordinationError: NSError?
        NSFileCoordinator().coordinate(readingItemAt: url, options: [.withoutChanges], error: &coordinationError) { readURL in
            result = try? Data(contentsOf: readURL)
        }
        return result ?? (try? Data(contentsOf: url))
    }
}
