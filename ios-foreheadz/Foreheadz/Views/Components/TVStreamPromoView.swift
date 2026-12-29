import SwiftUI

/// Once-a-day "Stream to your TV for family fun" card shown over Home.
/// The guide sheet itself is presented by the parent so it survives the card's dismissal.
struct TVStreamPromoView: View {
    let onSetItUp: () -> Void
    let onDismiss: () -> Void

    var body: some View {
        ZStack {
            Button(action: onDismiss) {
                Color.black.opacity(0.55)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .contentShape(.rect)
                    .ignoresSafeArea()
            }
            .buttonStyle(.plain)
            .accessibilityLabel("Dismiss")

            // Shrinks when the screen is short (phone turned sideways, large text).
            FitToScreen(minScale: 0.6) {
                card
                    .padding(.horizontal, 24)
                    .padding(.vertical, 12)
            }
        }
    }

    private var card: some View {
        VStack(spacing: 16) {
            Image(systemName: "tv.fill")
                .font(.system(size: 32, weight: .bold))
                .foregroundStyle(Theme.emerald)
                .shadow(color: Theme.emerald.opacity(0.6), radius: 14)
                .frame(width: 76, height: 76)
                .background(Theme.emerald.opacity(0.12), in: .circle)
                .overlay(Circle().strokeBorder(Theme.emerald.opacity(0.35)))

            VStack(spacing: 4) {
                Text("STREAM TO YOUR TV")
                    .font(Theme.display(26))
                    .foregroundStyle(Theme.titleGradient)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                Text("for family fun")
                    .font(.system(size: 15, weight: .heavy, design: .rounded))
                    .foregroundStyle(Theme.emerald)
                Text("Mirror the game so the whole room can guess together.")
                    .font(.system(size: 13, weight: .semibold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.55))
                    .multilineTextAlignment(.center)
                    .fixedSize(horizontal: false, vertical: true)
            }

            Button {
                Haptics.tap()
                onSetItUp()
            } label: {
                Label("Set It Up", systemImage: "airplayvideo")
            }
            .buttonStyle(ArcadeButtonStyle.arcadeCoral.height(54))

            Button("Maybe later", action: onDismiss)
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.45))
        }
        .padding(24)
        .frame(maxWidth: 340)
        .background(Theme.indigoNight, in: .rect(cornerRadius: 28, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).strokeBorder(.white.opacity(0.12)))
        .shadow(color: .black.opacity(0.45), radius: 32)
    }
}
