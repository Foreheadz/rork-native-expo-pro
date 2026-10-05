import UIKit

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

/// Feeds the current orientation lock to UIKit.
final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, supportedInterfaceOrientationsFor window: UIWindow?) -> UIInterfaceOrientationMask {
        OrientationController.mask
    }
}
