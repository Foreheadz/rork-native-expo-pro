import UIKit
import UserNotifications

/// Locks the interface to landscape for big-screen (TV mirroring) play and releases it again.
/// The lock only applies inside games: setup and typing screens stay upright even while mirroring.
enum OrientationController {
    private(set) static var mask: UIInterfaceOrientationMask = .allButUpsideDown

    /// True while a game screen is on screen (set by `BigScreenSupport`).
    static var isInGame: Bool = false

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

/// Feeds the current orientation lock to UIKit and the Daily reminder taps to the router.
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

    /// Show the noon reminder as a banner even while the app is in the foreground.
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .sound])
    }

    /// Tapping the noon reminder opens today's challenge. The completion-handler
    /// variant is answered synchronously: the async variant hops actors during a
    /// cold launch and iOS kills the app for responding on the wrong thread.
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        let isDailyReminder = response.notification.request.identifier == DailyChallengeService.reminderID
        completionHandler()
        guard isDailyReminder else { return }
        DispatchQueue.main.async {
            MainActor.assumeIsolated { DailyLaunch.shared.requestOpen() }
        }
    }
}
