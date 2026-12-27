import UIKit
import QuickLook

/// Quick Look preview for `.foreheadz` files: shows the masked forehead exactly as it
/// appears in the game, under the Foreheadz logo — never the sender's full photo and
/// never a wall of JSON or plain text.
final class PreviewViewController: UIViewController, QLPreviewingController {
    private struct Payload: Decodable {
        var name: String
        var photoData: Data
        var visibleFraction: Double?
        var cropOffset: Double?
        var cropX: Double?
        var zoom: Double?
    }

    /// Card background used by the game (0x0F0A1F).
    private static let cardBackground = UIColor(red: 15.0 / 255, green: 10.0 / 255, blue: 31.0 / 255, alpha: 1)

    private let imageView = UIImageView()
    private let logoView = UIImageView(image: UIImage(named: "Logo"))
    private let titleLabel = UILabel()
    private let hintLabel = UILabel()

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = Self.cardBackground

        imageView.contentMode = .scaleAspectFit
        imageView.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(imageView)

        logoView.contentMode = .scaleAspectFit
        logoView.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(logoView)

        let gradient = GradientView()
        gradient.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(gradient)

        titleLabel.font = .systemFont(ofSize: 30, weight: .heavy)
        titleLabel.textColor = UIColor(red: 1, green: 0.96, blue: 0.9, alpha: 1)
        titleLabel.textAlignment = .center
        titleLabel.numberOfLines = 2

        hintLabel.font = .systemFont(ofSize: 17, weight: .semibold)
        hintLabel.textColor = UIColor(red: 1, green: 0.96, blue: 0.9, alpha: 0.9)
        hintLabel.textAlignment = .center
        hintLabel.numberOfLines = 0
        hintLabel.text = "Click on the share button to add your forehead to the game"

        let stack = UIStackView(arrangedSubviews: [titleLabel, hintLabel])
        stack.axis = .vertical
        stack.spacing = 8
        stack.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(stack)

        NSLayoutConstraint.activate([
            imageView.topAnchor.constraint(equalTo: view.topAnchor),
            imageView.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            imageView.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            imageView.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            logoView.topAnchor.constraint(equalTo: view.safeAreaLayoutGuide.topAnchor, constant: 18),
            logoView.centerXAnchor.constraint(equalTo: view.centerXAnchor),
            logoView.heightAnchor.constraint(equalToConstant: 54),
            logoView.widthAnchor.constraint(lessThanOrEqualToConstant: 280),
            gradient.leadingAnchor.constraint(equalTo: view.leadingAnchor),
            gradient.trailingAnchor.constraint(equalTo: view.trailingAnchor),
            gradient.bottomAnchor.constraint(equalTo: view.bottomAnchor),
            gradient.heightAnchor.constraint(equalTo: view.heightAnchor, multiplier: 0.4),
            stack.leadingAnchor.constraint(equalTo: view.leadingAnchor, constant: 24),
            stack.trailingAnchor.constraint(equalTo: view.trailingAnchor, constant: -24),
            stack.bottomAnchor.constraint(equalTo: view.safeAreaLayoutGuide.bottomAnchor, constant: -90),
        ])
    }

    func preparePreviewOfFile(at url: URL) async throws {
        let data = try Data(contentsOf: url)
        let payload = try? JSONDecoder().decode(Payload.self, from: data)
        await MainActor.run {
            loadViewIfNeeded()
            if let payload, let image = UIImage(data: payload.photoData) {
                // The forehead as it appears in the game: fitted square, bottom faded
                // away below the visible fraction. The full photo is never shown.
                imageView.image = Self.gameCard(
                    from: image,
                    visibleFraction: payload.visibleFraction ?? 0.5,
                    cropOffset: payload.cropOffset ?? 0,
                    cropX: payload.cropX ?? 0.5,
                    zoom: payload.zoom ?? 1)
                titleLabel.text = payload.name
            } else {
                imageView.image = nil
                titleLabel.text = "Foreheadz forehead"
            }
        }
    }

    /// Renders the finished forehead card: the photo fitted to a square by the saved
    /// crop and zoom, with the same bottom fade the game draws, on the card background.
    private static func gameCard(
        from image: UIImage,
        visibleFraction: Double,
        cropOffset: Double,
        cropX: Double,
        zoom: Double
    ) -> UIImage {
        let side: CGFloat = 900
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        let visible = CGFloat(min(max(visibleFraction, 0.2), 0.75))
        let masked = UIGraphicsImageRenderer(size: CGSize(width: side, height: side), format: format).image { context in
            let cg = context.cgContext
            let w = image.size.width
            let h = image.size.height
            guard w > 0, h > 0 else { return }
            let scale = side / min(w, h) * CGFloat(min(max(zoom, 1), 3))
            let drawW = w * scale
            let drawH = h * scale
            let left = (side - drawW) * CGFloat(min(max(cropX, 0), 1))
            let top = (side - drawH) * CGFloat(min(max(cropOffset, 0), 1))
            image.draw(in: CGRect(x: left, y: top, width: drawW, height: drawH))
            // Fade out below the visible fraction (destination-out, alpha gradient),
            // matching the game's mask.
            let fadeStart = max(visible - 0.08, 0) * side
            let fadeEnd = visible * side
            guard let gradient = CGGradient(
                colorsSpace: CGColorSpaceCreateDeviceRGB(),
                colors: [UIColor.black.cgColor, UIColor.clear.cgColor] as CFArray,
                locations: [0, 1]) else { return }
            cg.setBlendMode(.destinationOut)
            cg.drawLinearGradient(
                gradient,
                start: CGPoint(x: 0, y: fadeStart),
                end: CGPoint(x: 0, y: fadeEnd),
                options: [.drawsAfterEndLocation])
            cg.setBlendMode(.normal)
        }
        return UIGraphicsImageRenderer(size: CGSize(width: side, height: side), format: format).image { _ in
            cardBackground.setFill()
            UIRectFill(CGRect(x: 0, y: 0, width: side, height: side))
            masked.draw(at: .zero)
        }
    }
}

private final class GradientView: UIView {
    override class var layerClass: AnyClass { CAGradientLayer.self }

    override init(frame: CGRect) {
        super.init(frame: frame)
        isUserInteractionEnabled = false
        if let layer = layer as? CAGradientLayer {
            layer.colors = [UIColor.clear.cgColor, UIColor.black.withAlphaComponent(0.85).cgColor]
        }
    }

    required init?(coder: NSCoder) { fatalError("init(coder:) has no implementation") }
}
