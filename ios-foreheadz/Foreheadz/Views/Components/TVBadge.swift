import SwiftUI

/// Compact green "ON TV" capsule for Home, shown only while mirroring or casting. Tapping opens the TV guide.
struct TVBadge: View {
    @State private var monitor = ExternalDisplayMonitor.shared
    @State private var showGuide: Bool = false

    var body: some View {
        ZStack {
            if monitor.isConnected {
                Button {
                    Haptics.tap()
                    showGuide = true
                } label: {
                    HStack(spacing: 7) {
                        Image(systemName: "tv.fill")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(Theme.emerald)
                            .symbolEffect(.pulse)
                        Text("ON TV")
                            .font(.system(size: 11, weight: .black, design: .rounded))
                            .tracking(1.2)
                            .foregroundStyle(Theme.emerald)
                    }
                    .padding(.horizontal, 13)
                    .frame(height: 36)
                    .background(Theme.emerald.opacity(0.14), in: .capsule)
                    .overlay(Capsule().strokeBorder(Theme.emerald.opacity(0.5)))
                    .shadow(color: Theme.emerald.opacity(0.4), radius: 12)
                }
                .buttonStyle(PressableStyle())
                .accessibilityLabel("Connected to TV. Show TV options")
                .transition(.move(edge: .trailing).combined(with: .opacity))
            }
        }
        .animation(.spring(response: 0.45, dampingFraction: 0.8), value: monitor.isConnected)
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
