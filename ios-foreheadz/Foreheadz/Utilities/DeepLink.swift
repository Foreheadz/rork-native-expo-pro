import Foundation

/// Routes the app into a screen from outside the UI (notification taps). Warm taps
/// publish an event the active view hears; cold launches leave a flag that the root
/// view consumes on appear.
@MainActor
enum DeepLink {
    static let dailyOpened = Notification.Name("daily.link.opened")

    private static var pendingDaily = false

    static func openDaily() {
        pendingDaily = true
        NotificationCenter.default.post(name: dailyOpened, object: nil)
    }

    /// True (and consumes) when a daily open is waiting.
    static func consumeDaily() -> Bool {
        guard pendingDaily else { return false }
        pendingDaily = false
        return true
    }
}
