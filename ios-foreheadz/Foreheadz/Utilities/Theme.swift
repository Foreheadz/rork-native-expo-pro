import SwiftUI

extension Color {
    init(hex: UInt32, opacity: Double = 1) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: opacity
        )
    }
}

/// Design tokens mirrored from the Foreheadz web source.
enum Theme {
    static let night = Color(hex: 0x0F0A1E)
    static let indigoNight = Color(hex: 0x1A1035)
    static let navyNight = Color(hex: 0x0D1B2A)

    static let pink = Color(hex: 0xFF006E)
    static let violet = Color(hex: 0x8338EC)
    static let blue = Color(hex: 0x3A86FF)
    static let purple = Color(hex: 0xA855F7)
    static let indigo = Color(hex: 0x6366F1)
    static let amber = Color(hex: 0xFBBF24)
    static let coral = Color(hex: 0xFB7185)
    static let orange = Color(hex: 0xEA580C)
    static let emerald = Color(hex: 0x34D399)
    static let red = Color(hex: 0xEF4444)

    static let neon = LinearGradient(colors: [pink, violet, blue], startPoint: .leading, endPoint: .trailing)
    static let titleGradient = LinearGradient(
        colors: [.white, Color(hex: 0xE9D5FF), Color(hex: 0xC4B5FD)],
        startPoint: .top, endPoint: .bottom
    )

    static func display(_ size: CGFloat) -> Font {
        .system(size: size, weight: .black, design: .rounded)
    }
}

/// Chunky arcade button with glow and a pressed "lip".
struct ArcadeButtonStyle: ButtonStyle {
    var top: Color
    var bottom: Color
    var lip: Color
    var glow: Color
    var height: CGFloat = 58

    func makeBody(configuration: Configuration) -> some View {
        let pressed = configuration.isPressed
        configuration.label
            .font(Theme.display(18))
            .tracking(2.5)
            .textCase(.uppercase)
            .foregroundStyle(.white)
            .shadow(color: .black.opacity(0.45), radius: 2, y: 1)
            .frame(maxWidth: .infinity)
            .frame(height: height)
            .background {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(lip)
                    .offset(y: pressed ? 1 : 4)
            }
            .background {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(LinearGradient(colors: [top, bottom], startPoint: .top, endPoint: .bottom))
                    .overlay(alignment: .top) {
                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                            .stroke(.white.opacity(0.22), lineWidth: 1)
                            .mask(LinearGradient(colors: [.white, .clear], startPoint: .top, endPoint: .center))
                    }
            }
            .shadow(color: glow.opacity(pressed ? 0.3 : 0.6), radius: pressed ? 10 : 22)
            .offset(y: pressed ? 3 : 0)
            .scaleEffect(pressed ? 0.97 : 1)
            .animation(.spring(response: 0.25, dampingFraction: 0.6), value: pressed)
    }
}

extension ButtonStyle where Self == ArcadeButtonStyle {
    static var arcadePurple: ArcadeButtonStyle {
        ArcadeButtonStyle(top: Theme.purple, bottom: Color(hex: 0x4F46E5), lip: Color(hex: 0x3730A3), glow: Theme.purple)
    }
    static var arcadeCoral: ArcadeButtonStyle {
        ArcadeButtonStyle(top: Theme.coral, bottom: Theme.orange, lip: Color(hex: 0x9A3412), glow: Theme.coral)
    }
    static var arcadeGold: ArcadeButtonStyle {
        ArcadeButtonStyle(top: Color(hex: 0xFBBF24), bottom: Color(hex: 0xF97316), lip: Color(hex: 0x92400E), glow: Theme.amber)
    }
    static var arcadeDisabled: ArcadeButtonStyle {
        ArcadeButtonStyle(top: Color(hex: 0x6B7280), bottom: Color(hex: 0x4B5563), lip: Color(hex: 0x374151), glow: .clear)
    }
}

extension ArcadeButtonStyle {
    /// Returns a copy of the style with a custom button height.
    func height(_ value: CGFloat) -> ArcadeButtonStyle {
        var copy = self
        copy.height = value
        return copy
    }
}

/// Soft press-scale feedback for cards and chips.
struct PressableStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(configuration.isPressed ? 0.95 : 1)
            .brightness(configuration.isPressed ? 0.08 : 0)
            .animation(.spring(response: 0.22, dampingFraction: 0.6), value: configuration.isPressed)
    }
}

/// Horizontal shake driven by an incrementing counter.
struct ShakeEffect: GeometryEffect {
    var amount: CGFloat = 4
    var animatableData: CGFloat

    func effectValue(size: CGSize) -> ProjectionTransform {
        ProjectionTransform(CGAffineTransform(translationX: amount * sin(animatableData * .pi * 4), y: 0))
    }
}
