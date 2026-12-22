import UIKit
import QuickLook

/// Quick Look preview for `.foreheadz` files: shows the forehead photo and a hint,
/// instead of iOS's default wall of JSON text.
final class PreviewViewController: UIViewController, QLPreviewingController {
    private struct Payload: Decodable {
        var name: String
        var photoData: Data
    }

    private let imageView = UIImageView()
    private let titleLabel = UILabel()
    private let hintLabel = UILabel()

    override func viewDidLoad() {
        super.viewDidLoad()
        view.backgroundColor = UIColor(red: 0.09, green: 0.08, blue: 0.08, alpha: 1)

        imageView.contentMode = .scaleAspectFill
        imageView.clipsToBounds = true
        imageView.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(imageView)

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
                imageView.image = image
                titleLabel.text = payload.name
            } else {
                imageView.image = nil
                titleLabel.text = "Foreheadz forehead"
            }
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

    required init?(coder: NSCoder) { fatalError("init(coder:) has not been implemented") }
}
