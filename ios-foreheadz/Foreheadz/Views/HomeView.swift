import SwiftUI

struct HomeView: View {
    @Environment(Router.self) private var router
    @Environment(ScoreStore.self) private var store
    @State private var purchases = StoreService.shared
    @State private var appeared: Bool = false
    @State private var contentHeight: CGFloat = 0
    @State private var monitor = ExternalDisplayMonitor.shared
    @State private var showPromo: Bool = false
    @State private var promoOpenGuide: Bool = false
    @AppStorage("tvPromoShownAt") private var promoShownAt: Double = 0

    private let features: [(emoji: String, title: String, subtitle: String)] = [
        ("🧠", "Name it", "Guess the forehead"),
        ("💡", "Hints", "Clues tick in"),
        ("⚡", "Speed", "Faster = more pts")
    ]

    var body: some View {
        ZStack {
            GameBackground()
            GeometryReader { geo in
                if geo.size.width > geo.size.height {
                    wideLayout(WideHomeMetrics(size: geo.size))
                        .frame(width: geo.size.width, height: geo.size.height)
                } else {
                    portraitLayout(geo)
                }
            }
            .ignoresSafeArea(.keyboard)
            .overlay(alignment: .topTrailing) {
                if monitor.isConnected {
                    TVOnTvBadge()
                        .padding(.trailing, 16)
                        .padding(.top, 4)
                        .transition(.move(edge: .trailing).combined(with: .opacity))
                }
            }
            .animation(.spring(response: 0.45, dampingFraction: 0.8), value: monitor.isConnected)
            .sensoryFeedback(.impact(weight: .light), trigger: monitor.isConnected) { _, new in new }
            .overlay {
                if showPromo {
                    TVStreamPromoView(
                        onSetItUp: {
                            withAnimation(.spring(response: 0.4, dampingFraction: 0.85)) { showPromo = false }
                            promoOpenGuide = true
                        },
                        onDismiss: {
                            withAnimation(.spring(response: 0.4, dampingFraction: 0.85)) { showPromo = false }
                        }
                    )
                    .transition(.opacity)
                }
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .onAppear {
            CelebrityCatalog.shared.refresh()
            RoundProvider.shared.prefetch()
            withAnimation(.spring(response: 0.6, dampingFraction: 0.75).delay(0.15)) { appeared = true }
        }
        .tvGuideSheet(isPresented: $promoOpenGuide)
        .task { await maybeShowPromo() }
    }

    /// Shows the daily TV popup once per calendar day, only while no TV is connected.
    private func maybeShowPromo() async {
        guard !monitor.isConnected else { return }
        try? await Task.sleep(for: .seconds(1.2))
        guard !Task.isCancelled, !monitor.isConnected else { return }
        guard !Calendar.current.isDateInToday(Date(timeIntervalSince1970: promoShownAt)) else { return }
        promoShownAt = Date().timeIntervalSince1970
        withAnimation(.spring(response: 0.5, dampingFraction: 0.75)) { showPromo = true }
    }

    // MARK: Portrait

    private func portraitLayout(_ geo: GeometryProxy) -> some View {
                let metrics = HomeMetrics(size: geo.size)
                // Fixed, non-scrolling layout: if the content is taller than the screen
                // (small phones, large text), shrink it uniformly so everything fits.
                let fit = contentHeight > 0 ? min(1, geo.size.height / contentHeight) : 1
                return VStack(spacing: 0) {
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

    // MARK: Landscape (TV)

    /// Sideways Home for TV play: brand on the left, big buttons on the right, chips along the bottom.
    private func wideLayout(_ m: WideHomeMetrics) -> some View {
        VStack(spacing: m.gap) {
            HStack(spacing: m.gap * 1.6) {
                wideHero(m)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .opacity(appeared ? 1 : 0)
                    .scaleEffect(appeared ? 1 : 0.94)

                wideButtons(m)
                    .frame(maxWidth: m.buttonColumnWidth)
                    // Keep the column clear of the corner cast icon (and its ON TV badge).
                    .padding(.top, WideHomeMetrics.castClearance)
                    .frame(maxHeight: .infinity)
                    .offset(x: appeared ? 0 : 40)
                    .opacity(appeared ? 1 : 0)
            }
            .frame(maxHeight: .infinity)

            wideFooter(m)
                .opacity(appeared ? 1 : 0)
        }
        .padding(.horizontal, m.sidePadding)
        .padding(.top, m.topPadding)
        .padding(.bottom, 6)
        .frame(maxWidth: 1200)
    }

    private func wideHero(_ m: WideHomeMetrics) -> some View {
        VStack(spacing: 0) {
            FloatingLogo(size: m.logoSize)
                .frame(height: m.logoSize * 1.35)

            Text("FOREHEADZ")
                .font(Theme.display(m.titleSize))
                .tracking(m.titleSize * 0.08)
                .foregroundStyle(Theme.titleGradient)
                .shadow(color: Color(hex: 0xC084FA).opacity(0.9), radius: 26)
                .lineLimit(1)
                .minimumScaleFactor(0.5)
                .padding(.top, m.gap * 0.4)

            Text("★ GUESS THE FOREHEAD ★")
                .font(.system(size: m.taglineSize, weight: .black, design: .rounded))
                .tracking(5)
                .foregroundStyle(Theme.purple.opacity(0.8))
                .shadow(color: Theme.purple.opacity(0.5), radius: 8)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
                .padding(.top, 4)
        }
    }

    private func wideButtons(_ m: WideHomeMetrics) -> some View {
        VStack(spacing: m.buttonSpacing) {
            // Narrow columns (iPhone SE sideways) fall back to short pill labels.
            ViewThatFits(in: .horizontal) {
                widePills(compact: false)
                widePills(compact: true)
            }
            .lineLimit(1)

            Button {
                Haptics.tap()
                router.push(.teamSetup)
            } label: {
                Label("Head to Head", systemImage: "figure.fencing")
            }
            .buttonStyle(ArcadeButtonStyle.arcadeCoral.height(m.buttonHeight))

            Button {
                Haptics.tap()
                router.push(.soloSetup)
            } label: {
                Label("Single Player", systemImage: "play.fill")
            }
            .buttonStyle(ArcadeButtonStyle.arcadePurple.height(m.buttonHeight))

            HStack(spacing: m.buttonSpacing * 0.8) {
                Button {
                    Haptics.tap()
                    router.push(.leaderboard)
                } label: {
                    Label("Leaderboard", systemImage: "list.number")
                        .font(.system(size: 15, weight: .heavy, design: .rounded))
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                        .foregroundStyle(.white.opacity(0.75))
                        .frame(maxWidth: .infinity)
                        .frame(height: m.secondaryHeight)
                        .background(.white.opacity(0.06), in: .rect(cornerRadius: 16))
                        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(.white.opacity(0.12)))
                }
                .buttonStyle(PressableStyle())

                Button {
                    Haptics.tap()
                    router.push(.store)
                } label: {
                    Label("Store", systemImage: "cart.fill")
                        .font(.system(size: 15, weight: .heavy, design: .rounded))
                        .lineLimit(1)
                        .foregroundStyle(Theme.amber)
                        .frame(maxWidth: .infinity)
                        .frame(height: m.secondaryHeight)
                        .background(Theme.amber.opacity(0.1), in: .rect(cornerRadius: 16))
                        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(Theme.amber.opacity(0.3)))
                }
                .buttonStyle(PressableStyle())
            }
            .padding(.top, 4)
        }
    }

    private func widePills(compact: Bool) -> some View {
        HStack(spacing: 8) {
            if store.highScore > 0 {
                StatPill(text: compact ? "Best \(store.highScore)" : "Best: \(store.highScore) pts", icon: "trophy.fill", tint: Theme.amber)
            }
            StatPill(
                text: compact ? "\(purchases.unlockedCount) / \(purchases.rosterCount)" : "\(purchases.unlockedCount) / \(purchases.rosterCount) Foreheadz",
                icon: "person.2.fill",
                tint: Theme.emerald
            )
        }
        .fixedSize()
    }

    private func wideFooter(_ m: WideHomeMetrics) -> some View {
        VStack(spacing: 4) {
            HStack(spacing: 10) {
                ForEach(features, id: \.title) { feature in
                    HStack(spacing: 8) {
                        Text(feature.emoji).font(.system(size: 16))
                        Text(feature.title)
                            .font(.system(size: 13, weight: .heavy, design: .rounded))
                            .foregroundStyle(.white.opacity(0.9))
                        Text(feature.subtitle)
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                            .foregroundStyle(.white.opacity(0.5))
                    }
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                    .padding(.horizontal, 10)
                    .frame(maxWidth: .infinity)
                    .frame(height: m.chipHeight)
                    .background(.white.opacity(0.04), in: .capsule)
                    .overlay(Capsule().strokeBorder(.white.opacity(0.1)))
                }
            }
            Text("Images are stylized artwork for entertainment. No endorsement or affiliation is implied.")
                .font(.system(size: 9, weight: .medium))
                .foregroundStyle(.white.opacity(0.25))
                .lineLimit(1)
                .minimumScaleFactor(0.7)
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

            Text("★ GUESS THE FOREHEAD ★")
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
                router.push(.teamSetup)
            } label: {
                Label("Head to Head", systemImage: "figure.fencing")
            }
            .buttonStyle(ArcadeButtonStyle.arcadeCoral.height(metrics.buttonHeight))

            Button {
                Haptics.tap()
                router.push(.soloSetup)
            } label: {
                Label("Single Player", systemImage: "play.fill")
            }
            .buttonStyle(ArcadeButtonStyle.arcadePurple.height(metrics.buttonHeight))

            Rectangle()
                .fill(.white.opacity(0.08))
                .frame(height: 1)
                .padding(.vertical, metrics.buttonSpacing * 0.35)

            // Leaderboard + Store share a row so the column stays compact.
            HStack(spacing: metrics.buttonSpacing * 0.6) {
                Button {
                    Haptics.tap()
                    router.push(.leaderboard)
                } label: {
                    Label("Leaderboard", systemImage: "list.number")
                        .font(.system(size: 15 * metrics.scale, weight: .heavy, design: .rounded))
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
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
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)
                        .foregroundStyle(Theme.amber)
                        .frame(maxWidth: .infinity)
                        .frame(height: metrics.buttonHeight * 0.86)
                        .background(Theme.amber.opacity(0.1), in: .rect(cornerRadius: 16))
                        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(Theme.amber.opacity(0.3)))
                }
                .buttonStyle(PressableStyle())
            }
        }
        .offset(y: appeared ? 0 : 30)
        .opacity(appeared ? 1 : 0)
    }
}

/// Layout values for the sideways (TV) Home, derived from the available landscape height.
private struct WideHomeMetrics {
    let logoSize: CGFloat
    let titleSize: CGFloat
    let taglineSize: CGFloat
    let buttonHeight: CGFloat
    let secondaryHeight: CGFloat
    let buttonSpacing: CGFloat
    let buttonColumnWidth: CGFloat
    let chipHeight: CGFloat
    let gap: CGFloat
    let sidePadding: CGFloat
    let topPadding: CGFloat

    /// Room reserved above the button column for the 44pt corner cast icon.
    static let castClearance: CGFloat = 44

    init(size: CGSize) {
        // ~340pt is the usable landscape height of a 6.1" iPhone; SE is ~320, iPad/Max much more.
        let scale = min(max(size.height / 340, 0.85), 1.6)
        chipHeight = 34 * min(scale, 1.2)
        gap = 12 * scale
        topPadding = 8 * scale
        // Height left for the hero/buttons row after the footer (chips + disclaimer) and padding.
        let rowHeight = size.height - chipHeight - 14 - gap - topPadding - 6
        // Buttons column: pills (~30) + 2 arcade + 1 secondary + 3 gaps + lip must fit rowHeight.
        buttonSpacing = 10 * scale
        let available = rowHeight - 30 - buttonSpacing * 3 - 12 - Self.castClearance
        buttonHeight = min(max(available * 0.36, 42), 76)
        secondaryHeight = min(max(available * 0.26, 38), 60)
        // Hero: logo (x1.35) + title + tagline must fit rowHeight.
        logoSize = min(max(rowHeight * 0.44, 60), 200)
        taglineSize = min(max(12 * scale, 11), 18)
        let columnWidth = min(size.width * 0.42, 460)
        buttonColumnWidth = columnWidth
        let side: CGFloat = size.width > 900 ? 48 : 28
        sidePadding = side
        // "FOREHEADZ" in black rounded caps (with tracking) is ~7.6x its point size wide.
        let heroWidth = min(size.width, 1200) - side * 2 - columnWidth - gap * 1.6
        titleSize = max(min(rowHeight * 0.19, heroWidth / 7.6, 84), 26)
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
