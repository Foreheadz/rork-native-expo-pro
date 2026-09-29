import SwiftUI

/// Shared logo sizing: matches HomeView.HomeMetrics so every screen shows the same logo size.
enum LogoScale {
    static func size(forHeight height: CGFloat) -> CGFloat {
        128 * min(max(height / 780, 0.78), 1.2)
    }
}

/// Floating logo with pulsing purple halo.
struct FloatingLogo: View {
    var size: CGFloat = 116
    var glow: Color = Theme.purple
    @State private var float: Bool = false
    @State private var pulse: Bool = false

    var body: some View {
        ZStack {
            Circle()
                .fill(RadialGradient(colors: [glow.opacity(0.55), .clear], center: .center, startRadius: 0, endRadius: size * 0.85))
                .frame(width: size * 1.7, height: size * 1.7)
                .scaleEffect(pulse ? 1.1 : 0.95)
                .opacity(pulse ? 0.95 : 0.5)
            Image("Logo")
                .resizable()
                .aspectRatio(contentMode: .fill)
                .frame(width: size, height: size)
                .clipShape(.rect(cornerRadius: size * 0.24, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: size * 0.24, style: .continuous).strokeBorder(glow.opacity(0.6), lineWidth: 2))
                .shadow(color: glow.opacity(0.6), radius: 24)
        }
        .offset(y: float ? -8 : 4)
        .onAppear {
            withAnimation(.easeInOut(duration: 3).repeatForever(autoreverses: true)) { float = true }
            withAnimation(.easeInOut(duration: 2).repeatForever(autoreverses: true)) { pulse = true }
        }
    }
}

/// Pill with a subtle border, used for header stats.
struct StatPill: View {
    let text: String
    var icon: String?
    var tint: Color = .white

    var body: some View {
        HStack(spacing: 6) {
            if let icon { Image(systemName: icon).font(.system(size: 12, weight: .bold)) }
            Text(text).font(.system(size: 13, weight: .heavy, design: .rounded))
        }
        .foregroundStyle(tint)
        .padding(.horizontal, 12).padding(.vertical, 7)
        .background(tint.opacity(0.1), in: .capsule)
        .overlay(Capsule().strokeBorder(tint.opacity(0.25)))
    }
}
