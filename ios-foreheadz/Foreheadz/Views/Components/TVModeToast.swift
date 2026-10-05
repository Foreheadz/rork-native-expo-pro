import SwiftUI

/// Brief "Switched to TV mode" pill that slides in from the top each time a TV connects.
struct TVModeToast: ViewModifier {
    @State private var monitor = ExternalDisplayMonitor.shared
    @State private var isVisible: Bool = false

    func body(content: Content) -> some View {
        content
            .overlay(alignment: .top) {
                if isVisible {
                    HStack(spacing: 10) {
                        Image(systemName: "tv.fill")
                            .font(.system(size: 15, weight: .bold))
                            .foregroundStyle(Theme.emerald)
                        VStack(alignment: .leading, spacing: 1) {
                            Text("SWITCHED TO TV MODE")
                                .font(.system(size: 11, weight: .black, design: .rounded))
                                .tracking(1.4)
                                .foregroundStyle(Theme.emerald)
                            if let name = monitor.deviceName {
                                Text(name)
                                    .font(.system(size: 13, weight: .bold, design: .rounded))
                                    .foregroundStyle(.white.opacity(0.85))
                                    .lineLimit(1)
                            }
                        }
                    }
                    .padding(.horizontal, 18)
                    .padding(.vertical, 10)
                    .background(Theme.indigoNight.opacity(0.95), in: .capsule)
                    .overlay(Capsule().strokeBorder(Theme.emerald.opacity(0.5)))
                    .shadow(color: Theme.emerald.opacity(0.35), radius: 16)
                    .padding(.top, 8)
                    .transition(.move(edge: .top).combined(with: .opacity))
                    .allowsHitTesting(false)
                }
            }
            .task(id: monitor.connectCount) {
                guard monitor.connectCount > 0 else { return }
                withAnimation(.spring(response: 0.45, dampingFraction: 0.8).delay(0.5)) { isVisible = true }
                try? await Task.sleep(for: .seconds(3.5))
                withAnimation(.easeInOut(duration: 0.3)) { isVisible = false }
            }
            .onChange(of: monitor.isConnected) { _, connected in
                if !connected { withAnimation(.easeInOut(duration: 0.2)) { isVisible = false } }
            }
    }
}

extension View {
    /// Shows the TV-mode toast whenever mirroring starts.
    func tvModeToast() -> some View {
        modifier(TVModeToast())
    }
}
