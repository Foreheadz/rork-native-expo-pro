import SwiftUI

struct HomeView: View {
    @Environment(Router.self) private var router
    @Environment(ScoreStore.self) private var store
    @State private var purchases = StoreService.shared
    @State private var appeared: Bool = false
    @State private var contentHeight: CGFloat = 0

    private let features: [(emoji: String, title: String, subtitle: String)] = [
        ("🧠", "Name it", "Guess the forehead"),
        ("💡", "Hints", "Clues tick in"),
        ("⚡", "Speed", "Faster = more pts")
    ]

    var body: some View {
        ZStack {
            GameBackground()
            GeometryReader { geo in
                let metrics = HomeMetrics(size: geo.size)
                // Fixed, non-scrolling layout: if the content is taller than the screen
                // (small phones, large text), shrink it uniformly so everything fits.
                let fit = contentHeight > 0 ? min(1, geo.size.height / contentHeight) : 1
                VStack(spacing: 0) {
                        hero(metrics)
                            .padding(.top, metrics.topGap)

                        featureRow(metrics)
                            .padding(.top, metrics.sectionGap)

                        if store.highScore > 0 {
                            StatPill(text: "Best: \(store.highScore) pts", icon: "trophy.fill", tint: Theme.amber)
                                .scaleEffect(metrics.scale)
                                .padding(.top, metrics.sectionGap * 0.6)
                        }

                        StatPill(text: "\(purchases.unlockedCount) / \(purchases.rosterCount) Foreheadz", icon: "person.2.fill", tint: Theme.emerald)
                            .scaleEffect(metrics.scale)
                            .padding(.top, store.highScore > 0 ? 10 : metrics.sectionGap * 0.6)

                        buttons(metrics)
                            .padding(.top, metrics.sectionGap)

                        Text("Images are stylized artwork for entertainment. No endorsement or affiliation is implied.")
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(.white.opacity(0.25))
                            .multilineTextAlignment(.center)
                            .padding(.top, metrics.sectionGap * 0.7)
                            .padding(.bottom, 12)
                    }
                    .padding(.horizontal, metrics.horizontalPadding)
                    .frame(maxWidth: 480)
                    .fixedSize(horizontal: false, vertical: true)
                    .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { contentHeight = $0 }
                    .scaleEffect(fit, anchor: .center)
                    .frame(width: geo.size.width, height: geo.size.height)
            }
            .ignoresSafeArea(.keyboard)
            .overlay(alignment: .topTrailing) {
                TVCastButton()
                    .padding(.trailing, 16)
                    .padding(.top, 4)
                    .opacity(appeared ? 1 : 0)
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .onAppear {
            CelebrityCatalog.shared.refresh()
            RoundProvider.shared.prefetch()
            withAnimation(.spring(response: 0.6, dampingFraction: 0.75).delay(0.15)) { appeared = true }
        }
    }

    private func hero(_ metrics: HomeMetrics) -> some View {
        VStack(spacing: 0) {
            FloatingLogo(size: metrics.logoSize)
                .frame(height: metrics.logoSize * 1.45)

            Text("FOREHEADZ")
                .font(Theme.display(metrics.titleSize))
                .tracking(metrics.titleSize * 0.08)
                .foregroundStyle(Theme.titleGradient)
                .shadow(color: Color(hex: 0xC084FA).opacity(0.9), radius: 26)
                .minimumScaleFactor(0.6)
                .lineLimit(1)
                .padding(.top, metrics.sectionGap * 0.35)

            Text("★ GUESSING GAME ★")
                .font(.system(size: 13 * metrics.scale, weight: .black, design: .rounded))
                .tracking(5)
                .foregroundStyle(Theme.purple.opacity(0.8))
                .shadow(color: Theme.purple.opacity(0.5), radius: 8)
                .padding(.top, 6)
        }
    }

    private func featureRow(_ metrics: HomeMetrics) -> some View {
        HStack(spacing: 10) {
            ForEach(features, id: \.title) { feature in
                VStack(spacing: 4 * metrics.scale) {
                    Text(feature.emoji)
                        .font(.system(size: 24 * metrics.scale))
                    Text(feature.title)
                        .font(.system(size: 13 * metrics.scale, weight: .heavy, design: .rounded))
                        .foregroundStyle(.white.opacity(0.9))
                    Text(feature.subtitle)
                        .font(.system(size: 11 * metrics.scale, weight: .semibold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.5))
                        .multilineTextAlignment(.center)
                        .lineLimit(2)
                        .minimumScaleFactor(0.8)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .padding(.vertical, 14 * metrics.scale)
                .padding(.horizontal, 6)
                .background(.white.opacity(0.04), in: .rect(cornerRadius: 18, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(.white.opacity(0.1)))
            }
        }
        // Uniform height so all three boxes match regardless of subtitle line wrapping.
        .frame(height: metrics.featureHeight)
        .opacity(appeared ? 1 : 0)
        .scaleEffect(appeared ? 1 : 0.94)
    }

    private func buttons(_ metrics: HomeMetrics) -> some View {
        VStack(spacing: metrics.buttonSpacing) {
            Button {
                Haptics.tap()
                router.push(.soloSetup)
            } label: {
                Label("Single Player", systemImage: "play.fill")
            }
            .buttonStyle(ArcadeButtonStyle.arcadePurple.height(metrics.buttonHeight))

            Button {
                Haptics.tap()
                router.push(.teamSetup)
            } label: {
                Label("Head to Head", systemImage: "figure.fencing")
            }
            .buttonStyle(ArcadeButtonStyle.arcadeCoral.height(metrics.buttonHeight))

            Rectangle()
                .fill(.white.opacity(0.08))
                .frame(height: 1)
                .padding(.vertical, metrics.buttonSpacing * 0.35)

            Button {
                Haptics.tap()
                router.push(.leaderboard)
            } label: {
                Label("Leaderboard", systemImage: "list.number")
                    .font(.system(size: 15 * metrics.scale, weight: .heavy, design: .rounded))
                    .foregroundStyle(.white.opacity(0.75))
                    .frame(maxWidth: .infinity)
                    .frame(height: metrics.buttonHeight * 0.86)
                    .background(.white.opacity(0.06), in: .rect(cornerRadius: 16))
                    .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(.white.opacity(0.12)))
            }
            .buttonStyle(PressableStyle())

            Button {
                Haptics.tap()
                router.push(.store)
            } label: {
                Label("Store", systemImage: "cart.fill")
                    .font(.system(size: 15 * metrics.scale, weight: .heavy, design: .rounded))
                    .foregroundStyle(Theme.amber)
                    .frame(maxWidth: .infinity)
                    .frame(height: metrics.buttonHeight * 0.86)
                    .background(Theme.amber.opacity(0.1), in: .rect(cornerRadius: 16))
                    .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(Theme.amber.opacity(0.3)))
            }
            .buttonStyle(PressableStyle())
        }
        .offset(y: appeared ? 0 : 30)
        .opacity(appeared ? 1 : 0)
    }
}

/// Size-dependent layout values so the home screen fills small and large phones alike.
private struct HomeMetrics {
    let scale: CGFloat
    let logoSize: CGFloat
    let titleSize: CGFloat
    let buttonHeight: CGFloat
    let buttonSpacing: CGFloat
    let sectionGap: CGFloat
    let topGap: CGFloat
    let featureHeight: CGFloat
    let horizontalPadding: CGFloat

    init(size: CGSize) {
        // 780pt ≈ usable height of a standard 6.1" iPhone; clamp so SE and Pro Max both look balanced.
        let raw = size.height / 780
        let scale = min(max(raw, 0.78), 1.2)
        self.scale = scale
        logoSize = 128 * scale
        titleSize = min(56 * scale, size.width * 0.14)
        buttonHeight = 60 * min(max(scale, 0.9), 1.12)
        buttonSpacing = 20 * scale
        sectionGap = 32 * scale
        topGap = 12 * scale
        featureHeight = 108 * scale
        horizontalPadding = size.width < 360 ? 18 : 24
    }
}
