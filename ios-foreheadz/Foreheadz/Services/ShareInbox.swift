import Observation
import UIKit

/// Receives `.foreheadz` files from every entry point (AirDrop, Messages, Mail, Files,
/// the in-app Import button) and holds the result until the UI shows it. A file that
/// arrives while the app is still launching waits here instead of being dropped.
@Observable
final class ShareInbox {
    static let shared = ShareInbox()

    /// A forehead sent by someone else, awaiting the player's confirmation.
    struct Incoming: Identifiable {
        let id = UUID()
        let item: CustomForehead
        let photo: UIImage
    }

    var pending: Incoming?
    /// Set when a received file can't be read; the UI shows a short banner.
    var errorMessage: String?

    private init() {}

    /// Handles any URL the system opens the app with. Non-file URLs are ignored so other
    /// links keep working; any file that is not a readable forehead shows the error banner.
    func receive(_ url: URL) {
        guard url.isFileURL else { return }
        #if DEBUG
        print("share_inbox_receive ext=\(url.pathExtension.lowercased())")
        #endif
        // Share files are small (one downscaled photo), so reading them here is quick.
        if let shared = ForeheadShare.read(from: url) {
            errorMessage = nil
            pending = Incoming(item: shared.item, photo: shared.photo)
        } else {
            showError()
        }
    }

    func showError(_ message: String = "That file isn't a forehead") {
        errorMessage = message
        Haptics.warning()
        Task {
            try? await Task.sleep(for: .seconds(3.5))
            if errorMessage == message { errorMessage = nil }
        }
    }
}
