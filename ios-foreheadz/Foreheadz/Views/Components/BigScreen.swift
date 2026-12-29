import SwiftUI
import UIKit

/// Round TV button in the game header: flips into (or out of) the landscape big-screen layout.
struct BigScreenButton: View {
    let isOn: Bool
    let action: () -> Void

    var body: some View {
        Button {
            Haptics.tap()
            action()
        } label: {
            Image(systemName: isOn ? "tv.fill" : "tv")
                .font(.system(size: 14, weight: .bold))
                .foregroundStyle(isOn ? Theme.amber : .white.opacity(0.7))
                .frame(width: 36, height: 36)
                .background(isOn ? Theme.amber.opacity(0.18) : .white.opacity(0.08), in: .circle)
                .overlay(Circle().strokeBorder(isOn ? Theme.amber.opacity(0.55) : .clear, lineWidth: 1))
                .contentTransition(.symbolEffect(.replace))
        }
        .frame(minWidth: 44, minHeight: 44)
        .accessibilityLabel(isOn ? "Exit big-screen mode" : "Play on TV")
    }
}

/// Short, non-blocking tip explaining how to mirror the phone to a TV. Dismisses itself.
struct MirrorTipBanner: View {
    let onDismiss: () -> Void

    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "rectangle.on.rectangle")
                .font(.system(size: 18, weight: .bold))
                .foregroundStyle(Theme.amber)
            VStack(alignment: .leading, spacing: 2) {
                Text("PLAYING ON A TV?")
                    .font(.system(size: 10, weight: .black, design: .rounded))
                    .tracking(1.5)
                    .foregroundStyle(Theme.amber)
                Text("Control Center → Screen Mirroring → pick your TV")
                    .font(.system(size: 13, weight: .bold, design: .rounded))
                    .foregroundStyle(.white)
                    .lineLimit(2)
                    .minimumScaleFactor(0.85)
            }
            Button(action: onDismiss) {
                Image(systemName: "xmark")
                    .font(.system(size: 11, weight: .bold))
                    .foregroundStyle(.white.opacity(0.6))
                    .frame(width: 32, height: 32)
            }
            .accessibilityLabel("Dismiss tip")
        }
        .padding(.leading, 16)
        .padding(.trailing, 6)
        .padding(.vertical, 8)
        .background(Theme.indigoNight.opacity(0.94), in: .capsule)
        .overlay(Capsule().strokeBorder(Theme.amber.opacity(0.45)))
        .shadow(color: Theme.amber.opacity(0.25), radius: 16)
        .padding(.horizontal, 20)
        .task {
            try? await Task.sleep(for: .seconds(7))
            onDismiss()
        }
    }
}

/// Everything a game screen needs for TV play: tracks landscape, keeps the screen awake,
/// shows the one-time mirroring tip and releases the landscape lock when leaving the game.
struct BigScreenSupport: ViewModifier {
    @Binding var isWide: Bool
    @AppStorage("didShowMirrorTip") private var didShowMirrorTip: Bool = false
    @State private var showTip: Bool = false

    func body(content: Content) -> some View {
        content
            .onGeometryChange(for: Bool.self) { proxy in
                proxy.size.width > proxy.size.height
            } action: { newValue in
                isWide = newValue
            }
            .overlay(alignment: .top) {
                if showTip {
                    MirrorTipBanner { withAnimation(.spring(response: 0.4, dampingFraction: 0.85)) { showTip = false } }
                        // Narrow enough that the game's quit, TV and score controls stay visible.
                        .frame(maxWidth: 420)
                        .padding(.top, 6)
                        .transition(.move(edge: .top).combined(with: .opacity))
                }
            }
            .onChange(of: isWide) { _, wide in
                guard wide, !didShowMirrorTip else { return }
                didShowMirrorTip = true
                withAnimation(.spring(response: 0.45, dampingFraction: 0.8).delay(0.4)) { showTip = true }
            }
            .onAppear {
                UIApplication.shared.isIdleTimerDisabled = true
                OrientationController.isInGame = true
                // Mirroring: the game flips sideways for the TV the moment it starts.
                if ExternalDisplayMonitor.shared.isConnected && !OrientationController.isLandscapeLocked {
                    OrientationController.setLandscape(true)
                }
            }
            .onDisappear {
                // Back to setup or Home: upright again so names are easy to type; stay awake while mirroring.
                OrientationController.isInGame = false
                UIApplication.shared.isIdleTimerDisabled = ExternalDisplayMonitor.shared.isConnected
                if OrientationController.isLandscapeLocked {
                    OrientationController.setLandscape(false)
                }
            }
    }
}

extension View {
    /// Adds landscape tracking, keep-awake and the mirroring tip to a game screen.
    func bigScreenSupport(isWide: Binding<Bool>) -> some View {
        modifier(BigScreenSupport(isWide: isWide))
    }
}

/// Sizes for the landscape round: a square picture on the left, tiles sized to fill the right.
struct WideMetrics {
    let cardSide: CGFloat
    let tileHeight: CGFloat

    init(size: CGSize) {
        cardSide = max(120, min(size.height - 20, size.width * 0.44, 560))
        tileHeight = min(max((size.height - 4 - 30) / 4, 48), 92)
    }
}
