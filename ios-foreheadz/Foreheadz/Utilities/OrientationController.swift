import UIKit
import UserNotifications

/// Locks the interface to landscape for big-screen (TV mirroring) play and releases it again.
enum OrientationController {
    private(set) static var mask: UIInterfaceOrientationMask = .allButUpsideDown

    static var isLandscapeLocked: Bool { mask == .landscape }

    static func setLandscape(_ isOn: Bool) {
        mask = isOn ? .landscape : .allButUpsideDown
        guard let scene = activeScene else { return }
        scene.keyWindow?.rootViewController?.setNeedsUpdateOfSupportedInterfaceOrientations()
        scene.requestGeometryUpdate(.iOS(interfaceOrientations: isOn ? .landscapeRight : .portrait))
    }

    private static var activeScene: UIWindowScene? {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        return scenes.first { $0.activationState == .foregroundActive } ?? scenes.first
    }
}

/// Feeds the current orientation lock to UIKit and handles Daily reminder taps.
final class AppDelegate: NSObject, UIApplicationDelegate, UNUserNotificationCenterDelegate {
    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        UNUserNotificationCenter.current().delegate = self
        return true
    }

    func application(_ application: UIApplication, supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask {
        OrientationController.mask
    }

    // MARK: Notifications (Daily reminder)

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .sound])
    }

    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        if response.notification.request.identifier == DailyReminder.notificationID {
            Task { @MainActor in DeepLink.openDaily() }
        }
        completionHandler()
    }
}
