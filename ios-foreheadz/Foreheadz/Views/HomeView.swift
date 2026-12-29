import SwiftUI

struct HomeView: View {
    @Environment(Router.self) private var router
    @Environment(ScoreStore.self) private var store
    @Environment(\.verticalSizeClass) private var verticalSizeClass
    @State private var purchases = StoreService.shared
    @State private var customs = CustomForeheadStore.shared
    @State private var appeared: Bool = false
    @State private var contentHeight: CGFloat = 0
    @State private var monitor = ExternalDisplayMonitor.shared
    @State private var showPromo: Bool = false
    @State private var promoOpenGuide: Bool = false
    @AppStorage("tvPromoShownAt") private var promoShownAt: Double = 0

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
                TVCornerButton(style: .floating)
                    .padding(.trailing, 14)
                    .padding(.top, 4)
                    .opacity(appeared ? 1 : 0)
            }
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
        // The immersive TV layout covers the whole screen; the tab bar returns in portrait.
        .toolbar(verticalSizeClass == .compact ? .hidden : .visible, for: .tabBar)
        .onAppear {
            CelebrityCatalog.shared.refresh()
            RoundProvider.shared.prefetch()
            withAnimation(.spring(response: 0.6, dampingFraction: 0.75).delay(0.15)) { appeared = true }
        }
        .tvGuideSheet(isPresented: $promoOpenGuide)
        .task { await maybeShowPromo() }
        .task { await dailyRolloverLoop() }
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

    /// Flips the Daily Challenge to a fresh face exactly at the next local noon.
    private func dailyRolloverLoop() async {
        DailyChallengeService.shared.revalidate()
        while !Task.isCancelled {
            let seconds = DailySchedule.nextNoon().timeIntervalSinceNow + 1
            try? await Task.sleep(for: .seconds(max(1, seconds)))
            DailyChallengeService.shared.revalidate()
        }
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

                        HStack(spacing: 10) {
                            if store.highScore > 0 {
                                StatPill(text: "Best: \(store.highScore) pts", icon: "trophy.fill", tint: Theme.amber)
                                    .scaleEffect(metrics.scale)
                            }
                        }
                        .padding(.top, metrics.sectionGap * 0.6)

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
            Text("FOREHEADZ")
                .font(Theme.display(m.titleSize))
                .tracking(m.titleSize * 0.08)
                .foregroundStyle(Theme.titleGradient)
                .shadow(color: Color(hex: 0xC084FA).opacity(0.9), radius: 26)
                .lineLimit(1)
                .minimumScaleFactor(0.5)
                .padding(.bottom, m.gap * 0.4)

            // The logo keeps floating up and down inside this fixed-height slot.
            FloatingLogo(size: m.logoSize)
                .frame(height: m.logoSize * 1.35)

            Text("★ GUESS THAT FOREHEAD ★")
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
                    // Narrow columns drop the icon, then shorten, rather than truncate.
                    ViewThatFits(in: .horizontal) {
                        Label("Leaderboard", systemImage: "list.number").fixedSize()
                        Text("Leaderboard").fixedSize()
                        Text("Ranks")
                    }
                        .font(.system(size: 15, weight: .heavy, design: .rounded))
                        .lineLimit(1)
                        .foregroundStyle(.white.opacity(0.75))
                        .frame(maxWidth: .infinity)
                        .frame(height: m.secondaryHeight)
                        .accessibilityLabel("Leaderboard")
                        .background(.white.opacity(0.06), in: .rect(cornerRadius: 16))
                        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(.white.opacity(0.12)))
                }
                .buttonStyle(PressableStyle())

                myForeheadzButton(height: m.secondaryHeight, compact: true)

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

            // Sits under the other buttons instead of stretching across the footer.
            DailyChallengeButton(height: m.chipHeight * 1.05, compact: true, mini: m.buttonColumnWidth < 320)
        }
    }

    /// Opens the player's own faces; the badge shows how many they have made.
    private func myForeheadzButton(height: CGFloat, compact: Bool) -> some View {
        Button {
            Haptics.tap()
            router.push(.myForeheadz)
        } label: {
            HStack(spacing: 8) {
                // Mini Foreheadz logo, sized to match the symbol it replaced.
                Image("Logo")
                    .resizable()
                    .aspectRatio(contentMode: .fill)
                    .frame(width: 20, height: 20)
                    .clipShape(.rect(cornerRadius: 5, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 5, style: .continuous).strokeBorder(Theme.pink.opacity(0.6), lineWidth: 1))
                    .accessibilityHidden(true)
                Text(compact ? "Mine" : "My Foreheadz")
                if customs.items.count > 0 {
                    Text("\(customs.items.count)")
                        .font(.system(size: 12, weight: .black, design: .rounded))
                        .foregroundStyle(Theme.night)
                        .padding(.horizontal, 7)
                        .padding(.vertical, 2)
                        .background(Theme.pink.mix(with: .white, by: 0.35), in: .capsule)
                }
            }
            .font(.system(size: compact ? 15 : 15.5, weight: .heavy, design: .rounded))
            .lineLimit(1)
            .minimumScaleFactor(0.7)
            .foregroundStyle(Theme.pink.mix(with: .white, by: 0.3))
            .frame(maxWidth: .infinity)
            .frame(height: height)
            .background(Theme.pink.opacity(0.1), in: .rect(cornerRadius: 16))
            .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(Theme.pink.opacity(0.4)))
        }
        .buttonStyle(PressableStyle())
        .accessibilityLabel("My Foreheadz")
    }

    private func widePills(compact: Bool) -> some View {
        HStack(spacing: 8) {
            if store.highScore > 0 {
                StatPill(text: compact ? "Best \(store.highScore)" : "Best: \(store.highScore) pts", icon: "trophy.fill", tint: Theme.amber)
            }
        }
        .fixedSize()
    }

    private func wideFooter(_ m: WideHomeMetrics) -> some View {
        VStack(spacing: 4) {
            Text("Images are stylized artwork for entertainment. No endorsement or affiliation is implied.")
                .font(.system(size: 9, weight: .medium))
                .foregroundStyle(.white.opacity(0.25))
                .lineLimit(1)
                .minimumScaleFactor(0.7)
        }
    }

    private func hero(_ metrics: HomeMetrics) -> some View {
        VStack(spacing: 0) {
            Text("FOREHEADZ")
                .font(Theme.display(metrics.titleSize))
                .tracking(metrics.titleSize * 0.08)
                .foregroundStyle(Theme.titleGradient)
                .shadow(color: Color(hex: 0xC084FA).opacity(0.9), radius: 26)
                .minimumScaleFactor(0.6)
                .lineLimit(1)
                .padding(.bottom, metrics.sectionGap * 0.35)

            // The logo keeps floating up and down inside this fixed-height slot.
            FloatingLogo(size: metrics.logoSize)
                .frame(height: metrics.logoSize * 1.45)

            Text("★ GUESS THAT FOREHEAD ★")
                .font(.system(size: 13 * metrics.scale, weight: .black, design: .rounded))
                .tracking(5)
                .foregroundStyle(Theme.purple.opacity(0.8))
                .shadow(color: Theme.purple.opacity(0.5), radius: 8)
                .padding(.top, 6)
        }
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

            myForeheadzButton(height: max(metrics.buttonHeight * 0.66, 40), compact: false)
                .padding(.horizontal, 28 * metrics.scale)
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
        // Height left for the hero/buttons row after the footer (disclaimer) and padding.
        let rowHeight = size.height - 14 - gap - topPadding - 6
        // Buttons column: pills (~30) + 2 arcade + 1 secondary + Daily chip + 4 gaps + lip must fit rowHeight.
        buttonSpacing = 10 * scale
        let available = rowHeight - 30 - chipHeight * 1.05 - buttonSpacing * 4 - 12 - Self.castClearance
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
        buttonSpacing = 30 * scale
        sectionGap = 32 * scale
        topGap = 12 * scale
        featureHeight = 108 * scale
        horizontalPadding = size.width < 360 ? 18 : 24
    }
}
