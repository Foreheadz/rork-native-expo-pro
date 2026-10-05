import SwiftUI

/// Slim "Stream to TV" row under the Play button on setup screens. Opens the "Play on your TV" guide.
struct TVStreamRow: View {
    @State private var monitor = ExternalDisplayMonitor.shared
    @State private var showGuide: Bool = false

    var body: some View {
        Button {
            Haptics.tap()
            showGuide = true
        } label: {
            VStack(spacing: 8) {
                HStack(spacing: 10) {
                    Image(systemName: monitor.isConnected ? "tv.fill" : "airplayvideo")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(monitor.isConnected ? Theme.emerald : .white.opacity(0.75))
                        .symbolEffect(.pulse, isActive: monitor.isConnected)
                        .contentTransition(.symbolEffect(.replace))
                    Text(monitor.isConnected ? streamingText : "Stream to TV")
                        .font(.system(size: 14, weight: .heavy, design: .rounded))
                        .foregroundStyle(monitor.isConnected ? Theme.emerald : .white.opacity(0.85))
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                    Spacer(minLength: 0)
                    Image(systemName: "chevron.right")
                        .font(.system(size: 12, weight: .bold))
                        .foregroundStyle(.white.opacity(0.3))
                }
                if !monitor.isConnected {
                    Text("Play on a TV so the whole room can see")
                        .font(.system(size: 12, weight: .medium, design: .rounded))
                        .foregroundStyle(.white.opacity(0.4))
                        .frame(maxWidth: .infinity, alignment: .leading)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .background(
                monitor.isConnected ? Theme.emerald.opacity(0.1) : .white.opacity(0.05),
                in: .rect(cornerRadius: 14, style: .continuous)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .strokeBorder(monitor.isConnected ? Theme.emerald.opacity(0.45) : .white.opacity(0.12))
            )
            .animation(.spring(response: 0.4, dampingFraction: 0.85), value: monitor.isConnected)
        }
        .buttonStyle(PressableStyle())
        .accessibilityLabel(monitor.isConnected ? streamingText : "Stream to TV")
        .sheet(isPresented: $showGuide) {
            TVConnectGuideView()
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationContentInteraction(.scrolls)
                .presentationBackground(Theme.indigoNight)
                .preferredColorScheme(.dark)
        }
    }

    private var streamingText: String {
        if let name = monitor.deviceName { return "Streaming to \(name)" }
        return "Streaming to TV"
    }
}
