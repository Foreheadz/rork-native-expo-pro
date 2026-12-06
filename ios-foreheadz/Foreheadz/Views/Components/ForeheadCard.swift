import SwiftUI

/// The masked portrait: only the top slice (hair + forehead) is visible.
struct ForeheadCard: View {
    let portrait: Portrait?
    var look: ForeheadLook = .original
    var isLoading: Bool = false
    var label: String = "WHO IS IT?"
    /// Shows the amber "My Foreheadz" tag for a player-made face.
    var isCustom: Bool = false

    @State private var pulse: Bool = false

    var body: some View {
        let visible = portrait?.visibleFraction ?? 0.36
        ZStack(alignment: .bottom) {
            RoundedRectangle(cornerRadius: 30, style: .continuous)
                .fill(LinearGradient(colors: [Theme.purple, Theme.indigo], startPoint: .topLeading, endPoint: .bottomTrailing))
                .blur(radius: 28)
                .opacity(0.35)

            Color.white.opacity(0.05)
                .overlay {
                    if let image = portrait?.image {
                        GeometryReader { geo in
                            Image(uiImage: image)
                                .resizable()
                                .aspectRatio(contentMode: .fill)
                                .frame(width: geo.size.width, height: geo.size.height)
                                .contrast(1.1)
                                .lookEffect(look)
                                .mask(alignment: .top) {
                                    LinearGradient(
                                        stops: [
                                            .init(color: .black, location: 0),
                                            .init(color: .black, location: max(0, visible - 0.08)),
                                            .init(color: .clear, location: visible),
                                        ],
                                        startPoint: .top, endPoint: .bottom
                                    )
                                }
                        }
                        .allowsHitTesting(false)
                        .transition(.opacity.combined(with: .scale(scale: 1.06)))
                    } else if isLoading {
                        ProgressView().tint(Theme.purple).controlSize(.large)
                    } else {
                        Image(systemName: "person.crop.square")
                            .font(.system(size: 60))
                            .foregroundStyle(.white.opacity(0.2))
                    }
                }
                .overlay {
                    if portrait != nil {
                        VStack(spacing: 6) {
                            Spacer()
                            Text("?")
                                .font(Theme.display(64))
                                .foregroundStyle(.white.opacity(0.08))
                            Spacer().frame(height: 18)
                        }
                        .allowsHitTesting(false)
                    }
                }
                .clipShape(.rect(cornerRadius: 30, style: .continuous))
                .overlay {
                    RoundedRectangle(cornerRadius: 30, style: .continuous)
                        .strokeBorder(.white.opacity(0.12), lineWidth: 2)
                }
                .shadow(color: .black.opacity(0.5), radius: 20, y: 10)
                .overlay(alignment: .topLeading) {
                    if isCustom && portrait != nil {
                        Label("MY FOREHEADZ", systemImage: "star.fill")
                            .font(.system(size: 11, weight: .black, design: .rounded))
                            .tracking(1)
                            .foregroundStyle(Theme.night)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 6)
                            .background(Theme.amber, in: .capsule)
                            .shadow(color: Theme.amber.opacity(0.6), radius: 8)
                            .padding(12)
                            .transition(.scale.combined(with: .opacity))
                    }
                }

            Text(label)
                .font(.system(size: 12, weight: .heavy, design: .rounded))
                .tracking(1.5)
                .foregroundStyle(.white)
                .padding(.horizontal, 16)
                .padding(.vertical, 7)
                .background(LinearGradient(colors: [Theme.purple, Theme.indigo], startPoint: .leading, endPoint: .trailing), in: .capsule)
                .shadow(color: Theme.purple.opacity(0.6), radius: 10)
                .opacity(pulse ? 1 : 0.6)
                .offset(y: 14)
        }
        .aspectRatio(1, contentMode: .fit)
        .animation(.spring(response: 0.45, dampingFraction: 0.8), value: portrait?.image)
        .onAppear {
            withAnimation(.easeInOut(duration: 1).repeatForever(autoreverses: true)) { pulse = true }
        }
    }
}

/// Look transforms applied inside the mask: a mirror flip, a top-anchored zoom, or a soft
/// blur. Each one keeps the image covering the card, so no corners or edges ever show.
private extension View {
    @ViewBuilder func lookEffect(_ look: ForeheadLook) -> some View {
        switch look {
        case .original: self
        case .mirrored: scaleEffect(x: -1, y: 1)
        case .closeUp: scaleEffect(1.35, anchor: .top)
        case .blurred: blur(radius: 9)
        }
    }
}
