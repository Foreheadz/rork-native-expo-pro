import SwiftUI

/// Slim "Stream to TV" pill under the Play button on both setup screens, with a live connection status.
struct TVStreamRow: View {
    @State private var monitor = ExternalDisplayMonitor.shared
    @State private var showGuide: Bool = false

    private var statusText: String {
        guard monitor.isConnected else { return "Stream to TV" }
        if let name = monitor.deviceName { return "Streaming to \(name)" }
        return "Streaming to TV"
    }

    var body: some View {
        VStack(spacing: 8) {
            Button {
                Haptics.tap()
                showGuide = true
            } label: {
                HStack(spacing: 10) {
                    Image(systemName: monitor.isConnected ? "tv.fill" : "airplayvideo")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(monitor.isConnected ? Theme.emerald : .white.opacity(0.7))
                        .symbolEffect(.pulse, isActive: monitor.isConnected)
                        .contentTransition(.symbolEffect(.replace))
                        .frame(width: 22)
                    Text(statusText)
                        .font(.system(size: 14, weight: .heavy, design: .rounded))
                        .foregroundStyle(monitor.isConnected ? Theme.emerald : .white.opacity(0.85))
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.right")
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(.white.opacity(0.35))
                }
                .padding(.horizontal, 14)
                .frame(maxWidth: .infinity)
                .frame(height: 46)
                .background(
                    monitor.isConnected ? Theme.emerald.opacity(0.1) : .white.opacity(0.05),
                    in: .rect(cornerRadius: 16, style: .continuous)
                )
                .overlay(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .strokeBorder(monitor.isConnected ? Theme.emerald.opacity(0.35) : .white.opacity(0.1))
                )
                .animation(.spring(response: 0.4, dampingFraction: 0.85), value: monitor.isConnected)
            }
            .buttonStyle(PressableStyle())
            .accessibilityLabel(monitor.isConnected ? "Streaming to TV. Show TV options" : "Stream to TV")

            if !monitor.isConnected {
                Text("Play on a TV so the whole room can see")
                    .font(.system(size: 11, weight: .medium))
                    .foregroundStyle(.white.opacity(0.35))
                    .transition(.opacity)
            }
        }
        .animation(.easeInOut(duration: 0.25), value: monitor.isConnected)
        .tvGuideSheet(isPresented: $showGuide)
    }
}
