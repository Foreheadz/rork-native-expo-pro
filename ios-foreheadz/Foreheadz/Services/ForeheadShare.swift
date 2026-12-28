import UIKit
import UniformTypeIdentifiers

/// Packages one of the player's Foreheadz into a single `.foreheadz` file that can be sent
/// over AirDrop, Messages or Mail and opened by another Foreheadz player. No server involved:
/// the file carries the photo, name and clues together.
nonisolated enum ForeheadShare {
    static let fileExtension = "foreheadz"
    /// The type Foreheadz owns (declared in Foreheadz-Info.plist under UTExportedTypeDeclarations).
    static let contentType = UTType(exportedAs: "app.rork.k9t2t1zfewvhyjbxrxscb.forehead", conformingTo: .json)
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

    /// The forehead as it appears in the game (crop applied, face faded away), used as
    /// the picture in the share sheet. Never the full photo.
    static func card(for item: CustomForehead, photo: UIImage) -> UIImage? {
        let w = photo.size.width, h = photo.size.height
        guard w > 0, h > 0 else { return nil }
        let side: CGFloat = 600
        let scale = side / min(w, h) * CGFloat(min(max(item.zoom, 1), 3))
        let rect = CGRect(
            x: (side - w * scale) * CGFloat(min(max(item.cropX, 0), 1)),
            y: (side - h * scale) * CGFloat(min(max(item.cropOffset, 0), 1)),
            width: w * scale, height: h * scale)
        let visible = CGFloat(min(max(item.visibleFraction, 0.2), 0.75))
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let size = CGSize(width: side, height: side)
        return UIGraphicsImageRenderer(size: size, format: format).image { context in
            let cg = context.cgContext
            UIColor(red: 15.0 / 255, green: 10.0 / 255, blue: 31.0 / 255, alpha: 1).setFill()
            cg.fill(CGRect(origin: .zero, size: size))
            cg.beginTransparencyLayer(auxiliaryInfo: nil)
            photo.draw(in: rect)
            if let gradient = CGGradient(
                colorsSpace: CGColorSpaceCreateDeviceRGB(),
                colors: [UIColor.black.cgColor, UIColor.clear.cgColor] as CFArray,
                locations: [0, 1]) {
                cg.setBlendMode(.destinationIn)
                cg.drawLinearGradient(
                    gradient,
                    start: CGPoint(x: 0, y: max(visible - 0.08, 0) * side),
                    end: CGPoint(x: 0, y: visible * side),
                    options: [.drawsBeforeStartLocation, .drawsAfterEndLocation])
            }
            cg.endTransparencyLayer()
        }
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
