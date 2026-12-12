import UIKit
import AVFoundation
import Observation

/// Watches for a TV / external screen (AirPlay Screen Mirroring, HDMI adapter) and drives TV mode:
/// the app stays awake while connected, games turn landscape, and everything returns to portrait on disconnect.
/// Setup screens stay upright while connected so names are easy to type.
@Observable
final class ExternalDisplayMonitor {
    static let shared = ExternalDisplayMonitor()

    private(set) var isConnected: Bool = false
    /// AirPlay receiver name when known (e.g. "Living Room TV").
    private(set) var deviceName: String? = nil
    /// Increments every time a TV connects; drives the "Switched to TV mode" toast.
    private(set) var connectCount: Int = 0

    @ObservationIgnored private var observers: [NSObjectProtocol] = []

    private init() {
        let names: [Notification.Name] = [
            UIScreen.didConnectNotification,
            UIScreen.didDisconnectNotification,
            UIScreen.capturedDidChangeNotification,
            AVAudioSession.routeChangeNotification,
            UIApplication.didBecomeActiveNotification
        ]
        for name in names {
            let token = NotificationCenter.default.addObserver(forName: name, object: nil, queue: .main) { [weak self] _ in
                MainActor.assumeIsolated { self?.refresh() }
            }
            observers.append(token)
        }
        refresh()
    }

    func refresh() {
        let airPlayOutput = AVAudioSession.sharedInstance().currentRoute.outputs.first { $0.portType == .airPlay }
        // Wired adapters and some mirroring sessions appear as an extra screen; AirPlay mirroring
        // otherwise shows up as a captured main screen while the route goes to an AirPlay device.
        // (A captured screen alone could just be a screen recording, so it needs the AirPlay route too.)
        let hasExternalScreen = UIScreen.screens.count > 1
        let isMirroringToAirPlay = (activeScene?.screen.isCaptured ?? false) && airPlayOutput != nil
        let connected = hasExternalScreen || isMirroringToAirPlay

        deviceName = connected ? airPlayOutput?.portName : nil
        guard connected != isConnected else { return }
        isConnected = connected
        applyTVMode(connected)
    }

    private func applyTVMode(_ isOn: Bool) {
        if isOn { connectCount += 1 }
        UIApplication.shared.isIdleTimerDisabled = isOn
        // Only a game on screen flips sideways; a disconnect always releases the lock.
        if !isOn || OrientationController.isInGame {
            OrientationController.setLandscape(isOn)
        }
    }

    private var activeScene: UIWindowScene? {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        return scenes.first { $0.activationState == .foregroundActive } ?? scenes.first
    }
}
