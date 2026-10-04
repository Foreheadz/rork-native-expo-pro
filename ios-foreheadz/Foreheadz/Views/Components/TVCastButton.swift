import SwiftUI

/// Corner cast icon for Home: opens the "Play on your TV" guide and lights up with an ON TV badge while mirroring.
struct TVCastButton: View {
    @State private var monitor = ExternalDisplayMonitor.shared
    @State private var showGuide: Bool = false

    var body: some View {
        Button {
            Haptics.tap()
            showGuide = true
        } label: {
            HStack(spacing: 6) {
                if monitor.isConnected {
                    Text("ON TV")
                        .font(.system(size: 11, weight: .black, design: .rounded))
                        .tracking(1.2)
                        .foregroundStyle(Theme.emerald)
                        .padding(.leading, 12)
                        .transition(.move(edge: .trailing).combined(with: .opacity))
                }
                Image(systemName: monitor.isConnected ? "tv.fill" : "airplayvideo")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(monitor.isConnected ? Theme.emerald : .white.opacity(0.8))
                    .symbolEffect(.pulse, isActive: monitor.isConnected)
                    .contentTransition(.symbolEffect(.replace))
                    .frame(width: 40, height: 40)
            }
            .background(
                monitor.isConnected ? Theme.emerald.opacity(0.14) : .white.opacity(0.07),
                in: .capsule
            )
            .overlay(
                Capsule().strokeBorder(monitor.isConnected ? Theme.emerald.opacity(0.5) : .white.opacity(0.12))
            )
            .shadow(color: monitor.isConnected ? Theme.emerald.opacity(0.4) : .clear, radius: 12)
            .frame(minHeight: 44)
            .animation(.spring(response: 0.4, dampingFraction: 0.8), value: monitor.isConnected)
        }
        .buttonStyle(PressableStyle())
        .accessibilityLabel(monitor.isConnected ? "Connected to TV. Show TV options" : "Play on TV")
        .sensoryFeedback(.success, trigger: monitor.isConnected) { _, new in new }
        .sheet(isPresented: $showGuide) {
            TVConnectGuideView()
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationContentInteraction(.scrolls)
                .presentationBackground(Theme.indigoNight)
                .preferredColorScheme(.dark)
        }
    }
}
