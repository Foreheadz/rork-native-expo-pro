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
    var updatedAt: Date

    static let visibleRange: ClosedRange<Double> = 0.2...0.75

    /// The playable form used by the round picker and the forehead card.
    func celebrity(imageURL: URL) -> Celebrity {
        Celebrity(
            id: "custom-\(id)",
            name: name,
            imageURL: imageURL,
            hints: clues,
            hintPool: [],
            category: "custom",
            gender: nil,
            difficulty: nil,
            maskHeight: (1 - visibleFraction) * 100,
            imageVersion: 0,
            pack: nil,
            isCustom: true,
            cropOffset: cropOffset
        )
    }

    /// Draws the square forehead card image: the photo scaled to cover a square, with the
    /// crop window placed `offset` of the way down the overflow.
    static func renderSquare(_ image: UIImage, offset: Double, side: CGFloat = 720) -> UIImage {
        let size = image.size
        guard size.width > 0, size.height > 0 else { return image }
        let scale = side / min(size.width, size.height)
        let drawSize = CGSize(width: size.width * scale, height: size.height * scale)
        let clamped = min(max(offset, 0), 1)
        let origin = CGPoint(x: (side - drawSize.width) / 2, y: (side - drawSize.height) * clamped)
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
