import UIKit

/// A forehead the player made: their own photo, name and four clues, saved on the phone.
nonisolated struct CustomForehead: Codable, Identifiable, Hashable, Sendable {
    var id: String
    var name: String
    /// Four clues, hardest first.
    var clues: [String]
    /// Share of the square (from the top) that stays visible; the rest fades to hide the face.
    var visibleFraction: Double
    /// Vertical position (0 top … 1 bottom) of the square crop window inside the photo.
    var cropOffset: Double
    /// Horizontal position (0 left … 1 right) of the crop window; 0.5 is centered.
    var cropX: Double = 0.5
    /// How far the photo is zoomed in past "cover the square" (1 … 3).
    var zoom: Double = 1
    /// "male" or "female" — keeps wrong answers same-gender. Nil = older save, treated as unset.
    var gender: String?
    var updatedAt: Date

    static let visibleRange: ClosedRange<Double> = 0.2...0.75
    static let zoomRange: ClosedRange<Double> = 1...3

    init(id: String, name: String, clues: [String], visibleFraction: Double, cropOffset: Double,
         cropX: Double = 0.5, zoom: Double = 1, gender: String? = nil, updatedAt: Date) {
        self.id = id
        self.name = name
        self.clues = clues
        self.visibleFraction = visibleFraction
        self.cropOffset = cropOffset
        self.cropX = cropX
        self.zoom = zoom
        self.gender = gender
        self.updatedAt = updatedAt
    }

    private enum CodingKeys: String, CodingKey {
        case id, name, clues, visibleFraction, cropOffset, cropX, zoom, gender, updatedAt
    }

    /// Foreheadz saved before zoom existed open centered at 1×.
    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        name = try c.decode(String.self, forKey: .name)
        clues = try c.decode([String].self, forKey: .clues)
        visibleFraction = try c.decode(Double.self, forKey: .visibleFraction)
        cropOffset = try c.decode(Double.self, forKey: .cropOffset)
        cropX = try c.decodeIfPresent(Double.self, forKey: .cropX) ?? 0.5
        zoom = try c.decodeIfPresent(Double.self, forKey: .zoom) ?? 1
        gender = try c.decodeIfPresent(String.self, forKey: .gender)
        updatedAt = try c.decode(Date.self, forKey: .updatedAt)
    }

    /// The playable form used by the round picker and the forehead card.
    func celebrity(imageURL: URL) -> Celebrity {
        Celebrity(
            id: "custom-\(id)",
            name: name,
            imageURL: imageURL,
            hints: clues,
            hintPool: [],
            category: "custom",
            gender: gender,
            difficulty: nil,
            maskHeight: (1 - visibleFraction) * 100,
            imageVersion: 0,
            pack: nil,
            isCustom: true,
            cropOffset: cropOffset,
            cropX: cropX,
            cropZoom: zoom
        )
    }

    /// Size of the photo drawn to cover a `side` square, then zoomed in by `zoom`.
    static func coverSize(_ size: CGSize, side: CGFloat, zoom: Double) -> CGSize {
        guard size.width > 0, size.height > 0 else { return CGSize(width: side, height: side) }
        let scale = side / min(size.width, size.height) * min(max(zoom, zoomRange.lowerBound), zoomRange.upperBound)
        return CGSize(width: size.width * scale, height: size.height * scale)
    }

    /// Top-left corner of the drawn photo: the crop window sits `x`/`y` of the way across the overflow.
    static func coverOrigin(drawSize: CGSize, side: CGFloat, x: Double, y: Double) -> CGPoint {
        CGPoint(x: (side - drawSize.width) * min(max(x, 0), 1),
                y: (side - drawSize.height) * min(max(y, 0), 1))
    }

    /// Draws the square forehead card image: the photo scaled to cover a square, zoomed in by
    /// `zoom`, with the crop window placed `x` across and `offset` down the overflow.
    static func renderSquare(_ image: UIImage, offset: Double, x: Double = 0.5, zoom: Double = 1, side: CGFloat = 720) -> UIImage {
        let size = image.size
        guard size.width > 0, size.height > 0 else { return image }
        let drawSize = coverSize(size, side: side, zoom: zoom)
        let origin = coverOrigin(drawSize: drawSize, side: side, x: x, y: offset)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        return UIGraphicsImageRenderer(size: CGSize(width: side, height: side), format: format).image { context in
            UIColor(red: 0.06, green: 0.04, blue: 0.12, alpha: 1).setFill()
            context.fill(CGRect(x: 0, y: 0, width: side, height: side))
            image.draw(in: CGRect(origin: origin, size: drawSize))
        }
    }

    /// Shrinks a picked photo so the long side is at most `maxSide`, with orientation baked in.
    static func downscaled(_ image: UIImage, maxSide: CGFloat = 1400) -> UIImage {
        let size = image.size
        let longSide = max(size.width, size.height)
        let scale = longSide > maxSide ? maxSide / longSide : 1
        let target = CGSize(width: (size.width * scale).rounded(), height: (size.height * scale).rounded())
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: target, format: format).image { _ in
            image.draw(in: CGRect(origin: .zero, size: target))
        }
    }
}
