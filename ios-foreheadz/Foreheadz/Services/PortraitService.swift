import UIKit

/// Loads forehead images bundled in the app (pre-cropped 720px squares).
/// Celebrities added later in Base44 fall back to a one-time download.
/// Framing matches the web game: square, top-aligned, bottom `maskHeight`% hidden.
actor PortraitService {
    static let shared = PortraitService()

    private var cache: [String: Portrait] = [:]
    private var inFlight: [String: Task<Portrait?, Never>] = [:]
    private let session: URLSession = {
        let config = URLSessionConfiguration.default
        config.timeoutIntervalForRequest = 20
        config.requestCachePolicy = .returnCacheDataElseLoad
        config.urlCache = URLCache(memoryCapacity: 30 * 1024 * 1024, diskCapacity: 600 * 1024 * 1024)
        return URLSession(configuration: config)
    }()

    func portrait(for celebrity: Celebrity) async -> Portrait? {
        let key = celebrity.id
        if let cached = cache[key] { return cached }
        if let running = inFlight[key] { return await running.value }
        let session = self.session
        let url = celebrity.imageURL
        let id = celebrity.id
        let visible = Self.visibleFraction(maskHeight: celebrity.maskHeight)
        let task = Task<Portrait?, Never> {
            if celebrity.isCustom {
                return Self.loadCustom(url: url, offset: celebrity.cropOffset, x: celebrity.cropX,
                                       zoom: celebrity.cropZoom, visibleFraction: visible)
            }
            // Bundled images match version 1; a regenerated image (v ≥ 2) must come from the server.
            if celebrity.imageVersion <= 1, let bundled = Self.loadBundled(id: id) {
                return Portrait(image: bundled, visibleFraction: visible)
            }
            return await Self.load(url: url, visibleFraction: visible, session: session)
        }
        inFlight[key] = task
        let result = await task.value
        inFlight[key] = nil
        if let result {
            if cache.count > 40 { cache.removeAll() }
            cache[key] = result
        }
        return result
    }

    /// Drops a cached portrait (a custom face that was edited or deleted).
    func forget(id: String) {
        cache[id] = nil
    }

    /// A player-made forehead: the photo file on the phone, cropped to the saved square.
    nonisolated private static func loadCustom(url: URL, offset: Double, x: Double, zoom: Double, visibleFraction: Double) -> Portrait? {
        guard let data = try? Data(contentsOf: url), let image = UIImage(data: data) else { return nil }
        return Portrait(image: CustomForehead.renderSquare(image, offset: offset, x: x, zoom: zoom), visibleFraction: visibleFraction)
    }

    nonisolated private static func visibleFraction(maskHeight: Double) -> Double {
        min(max(1 - maskHeight / 100, 0.15), 0.8)
    }

    /// Resources in synchronized folders may be flattened or kept in a subfolder; check both.
    nonisolated private static func loadBundled(id: String) -> UIImage? {
        let url = Bundle.main.url(forResource: id, withExtension: "jpg")
            ?? Bundle.main.url(forResource: id, withExtension: "jpg", subdirectory: "Foreheads")
        guard let url, let data = try? Data(contentsOf: url), let image = UIImage(data: data) else { return nil }
        return image.preparingForDisplay() ?? image
    }

    nonisolated private static func load(url: URL, visibleFraction: Double, session: URLSession) async -> Portrait? {
        do {
            let (data, response) = try await session.data(from: url)
            guard (response as? HTTPURLResponse)?.statusCode == 200,
                  let image = UIImage(data: data) else { return nil }
            return Portrait(image: squareTop(image, side: 720), visibleFraction: visibleFraction)
        } catch {
            print("Portrait load failed: \(url.lastPathComponent)")
            return nil
        }
    }

    /// Matches CSS `object-fit: cover; object-position: center 5%` in a square frame.
    nonisolated private static func squareTop(_ image: UIImage, side: CGFloat) -> UIImage {
        let size = image.size
        guard size.width > 0, size.height > 0 else { return image }
        let scale = side / min(size.width, size.height)
        let drawSize = CGSize(width: size.width * scale, height: size.height * scale)
        let origin = CGPoint(x: (side - drawSize.width) / 2, y: (side - drawSize.height) * 0.05)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = true
        return UIGraphicsImageRenderer(size: CGSize(width: side, height: side), format: format).image { context in
            UIColor(red: 0.06, green: 0.04, blue: 0.12, alpha: 1).setFill()
            context.fill(CGRect(x: 0, y: 0, width: side, height: side))
            image.draw(in: CGRect(origin: origin, size: drawSize))
        }
    }
}
