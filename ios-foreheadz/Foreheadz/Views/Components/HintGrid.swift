import SwiftUI

/// Four hint slots that flip open as time passes (or blur in Gauntlet).
struct HintGrid: View {
    let hints: [String]
    let revealed: Int
    var blurred: Bool = false
    var tileHeight: CGFloat = 66

    private let columns = [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)]

    var body: some View {
        LazyVGrid(columns: columns, spacing: 10) {
            ForEach(Array(hints.prefix(4).enumerated()), id: \.offset) { index, hint in
                HintTile(hint: hint, isRevealed: !blurred && index < revealed, isBlurred: blurred, height: tileHeight)
            }
        }
    }
}

private struct HintTile: View {
    let hint: String
    let isRevealed: Bool
    let isBlurred: Bool
    let height: CGFloat

    private var textSize: CGFloat { height > 76 ? 17 : 13 }

    var body: some View {
        ZStack {
            if isRevealed {
                VStack(spacing: 5) {
                    Image(systemName: "lightbulb.fill")
                        .font(.system(size: 12))
                        .foregroundStyle(Theme.amber)
                    Text(hint)
                        .font(.system(size: textSize, weight: .bold, design: .rounded))
                        .foregroundStyle(Color(hex: 0xFEF3C7))
                        .multilineTextAlignment(.center)
                        .minimumScaleFactor(0.8)
                }
                .transition(.scale(scale: 0.7).combined(with: .opacity))
            } else if isBlurred {
                VStack(spacing: 5) {
                    Image(systemName: "lightbulb").font(.system(size: 12)).foregroundStyle(.white.opacity(0.15))
                    Text(hint)
                        .font(.system(size: 13, weight: .bold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.6))
                        .blur(radius: 5)
                        .multilineTextAlignment(.center)
                }
            } else {
                HStack(spacing: 6) {
                    Image(systemName: "lightbulb")
                    Text("???")
                }
                .font(.system(size: 14, weight: .bold, design: .rounded))
                .foregroundStyle(.white.opacity(0.2))
            }
        }
        .padding(.horizontal, 10)
        .frame(maxWidth: .infinity)
        .frame(height: height)
        .background {
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .fill(isRevealed
                      ? AnyShapeStyle(LinearGradient(colors: [Color(hex: 0xF59E0B, opacity: 0.2), Color(hex: 0xD97706, opacity: 0.1)], startPoint: .topLeading, endPoint: .bottomTrailing))
                      : AnyShapeStyle(Color.white.opacity(0.05)))
        }
        .overlay {
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .strokeBorder(isRevealed ? Theme.amber.opacity(0.4) : .white.opacity(0.06), lineWidth: 1)
        }
        .shadow(color: isRevealed ? Theme.amber.opacity(0.18) : .clear, radius: 12)
        .scaleEffect(isRevealed ? 1 : 0.98)
        .animation(.spring(response: 0.4, dampingFraction: 0.55), value: isRevealed)
    }
}
