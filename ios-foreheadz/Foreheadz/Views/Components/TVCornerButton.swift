import SwiftUI

/// Top-right "Stream to TV" control. `.toolbar` renders a plain nav-bar icon (setup screens);
/// `.floating` renders a glowing circle that turns into the green ON TV badge while connected (Home).
struct TVCornerButton: View {
    enum Style { case toolbar, floating }

    var style: Style = .floating
    @State private var monitor = ExternalDisplayMonitor.shared
    @State private var showGuide: Bool = false

    var body: some View {
        Group {
            switch style {
            case .toolbar: toolbarIcon
            case .floating: floating
            }
        }
        .animation(.spring(response: 0.45, dampingFraction: 0.8), value: monitor.isConnected)
        .sensoryFeedback(.impact(weight: .light), trigger: monitor.isConnected) { _, new in new }
        .tvGuideSheet(isPresented: $showGuide)
    }

    private var toolbarIcon: some View {
        Button {
            Haptics.tap()
            showGuide = true
        } label: {
            Image(systemName: monitor.isConnected ? "tv.fill" : "airplayvideo")
                .font(.system(size: 16, weight: .bold))
                .foregroundStyle(monitor.isConnected ? Theme.emerald : .white.opacity(0.85))
                .symbolEffect(.pulse, isActive: monitor.isConnected)
                .contentTransition(.symbolEffect(.replace))
        }
        .accessibilityLabel(monitor.isConnected ? "Streaming to TV. Show TV options" : "Stream to TV")
    }

    @ViewBuilder
    private var floating: some View {
        if monitor.isConnected {
            TVOnTvBadge()
                .transition(.move(edge: .trailing).combined(with: .opacity))
        } else {
            Button {
                Haptics.tap()
                showGuide = true
            } label: {
                Image(systemName: "airplayvideo")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(.white.opacity(0.85))
                    .frame(width: 40, height: 40)
                    .background(.white.opacity(0.08), in: .circle)
                    .overlay(Circle().strokeBorder(.white.opacity(0.14)))
                    .shadow(color: Theme.purple.opacity(0.35), radius: 10)
            }
            .buttonStyle(PressableStyle())
            .frame(width: 44, height: 44)
            .accessibilityLabel("Stream to TV")
            .transition(.scale(scale: 0.6).combined(with: .opacity))
        }
    }
}
