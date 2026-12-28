import UIKit
import QuickLookThumbnailing

/// Thumbnail for `.foreheadz` files (Messages, Mail and Files): the masked forehead as it
/// appears in the game, never the sender's full photo. Falls back to the game logo.
nonisolated final class ThumbnailProvider: QLThumbnailProvider {
    private nonisolated struct Payload: Decodable {
        var photoData: Data
        var visibleFraction: Double?
        var cropOffset: Double?
        var cropX: Double?
        var zoom: Double?
    }

    override func provideThumbnail(
        for request: QLFileThumbnailRequest,
        _ handler: @escaping (QLThumbnailReply?, (any Error)?) -> Void
    ) {
        let side = min(request.maximumSize.width, request.maximumSize.height)
        let url = request.fileURL
        handler(QLThumbnailReply(contextSize: CGSize(width: side, height: side), currentContextDrawing: {
            Self.draw(url, side: side)
            return true
        }), nil)
    }

    private static func draw(_ url: URL, side: CGFloat) {
        let bounds = CGRect(x: 0, y: 0, width: side, height: side)
        UIColor(red: 15.0 / 255, green: 10.0 / 255, blue: 31.0 / 255, alpha: 1).setFill()
        UIRectFill(bounds)
        guard let data = try? Data(contentsOf: url),
              let payload = try? JSONDecoder().decode(Payload.self, from: data),
              let image = UIImage(data: payload.photoData),
              image.size.width > 0, image.size.height > 0,
              let cg = UIGraphicsGetCurrentContext() else {
            UIImage(named: "Logo")?.draw(in: bounds)
            return
        }
        let visible = CGFloat(min(max(payload.visibleFraction ?? 0.5, 0.2), 0.75))
        let scale = side / min(image.size.width, image.size.height) * CGFloat(min(max(payload.zoom ?? 1, 1), 3))
        let width = image.size.width * scale
        let height = image.size.height * scale
        let left = (side - width) * CGFloat(min(max(payload.cropX ?? 0.5, 0), 1))
        let top = (side - height) * CGFloat(min(max(payload.cropOffset ?? 0, 0), 1))

        // Draw the photo in its own layer so the fade only affects the photo.
        cg.saveGState()
        cg.clip(to: bounds)
        cg.beginTransparencyLayer(auxiliaryInfo: nil)
        image.draw(in: CGRect(x: left, y: top, width: width, height: height))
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
        cg.restoreGState()
    }
}
