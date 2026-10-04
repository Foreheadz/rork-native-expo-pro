import UIKit
import AVFoundation
import Observation

/// Watches for a TV / external screen (AirPlay Screen Mirroring, HDMI adapter) so the UI can show "ON TV".
@Observable
final class ExternalDisplayMonitor {
    static let shared = ExternalDisplayMonitor()

    private(set) var isConnected: Bool = false
    /// AirPlay receiver name when known (e.g. "Living Room TV").
    private(set) var deviceName: String? = nil

    @ObservationIgnored private var observers: [NSObjectProtocol] = []

    private init() {
        let names: [Notification.Name] = [
            UIScreen.didConnectNotification,
            UIScreen.didDisconnectNotification,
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
        // Screen Mirroring and wired adapters both appear as an extra UIScreen.
        let hasExternalScreen = UIScreen.screens.count > 1
        let airPlayOutput = AVAudioSession.sharedInstance().currentRoute.outputs.first { $0.portType == .airPlay }
        isConnected = hasExternalScreen
        deviceName = hasExternalScreen ? airPlayOutput?.portName : nil
    }
}
