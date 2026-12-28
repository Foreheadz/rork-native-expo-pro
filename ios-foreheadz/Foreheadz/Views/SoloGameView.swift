import SwiftUI
import RevenueCat

struct SoloGameView: View {
    @Environment(Router.self) private var router
    @Environment(ScoreStore.self) private var store
    @State private var viewModel: SoloGameViewModel
    @State private var shake: CGFloat = 0
    @State private var isWide: Bool = false
    @State private var isBigScreenLocked: Bool = ExternalDisplayMonitor.shared.isConnected || OrientationController.isLandscapeLocked
    @State private var tvMonitor = ExternalDisplayMonitor.shared
    @State private var confirmQuit: Bool = false

    init(mode: GameMode, playerName: String) {
        _viewModel = State(initialValue: SoloGameViewModel(mode: mode, playerName: playerName))
    }

    var body: some View {
        ZStack {
            GameBackground(mood: viewModel.mood)

            if viewModel.phase == .gameOver {
                SoloGameOverView(viewModel: viewModel, isWide: isWide)
                    .transition(.scale(scale: 0.92).combined(with: .opacity))
            } else if isWide {
                widePlayfield
            } else {
                FitToScreen(minScale: 0.6, topAligned: true) { playfield }
            }

            if viewModel.showVignette { UrgencyVignette() }

            ConfettiView(trigger: viewModel.confettiTrigger)

            if let flash = viewModel.flash {
                AnswerFlashView(flash: flash)
                    .id(flash.id)
                    .transition(.opacity)
            }

            if let milestone = viewModel.milestone {
                MilestoneBanner(milestone: milestone) { viewModel.milestone = nil }
                    .id(milestone.id)
            }

            if viewModel.showHighScoreBanner {
                VStack {
                    HighScoreBanner { viewModel.showHighScoreBanner = false }
                    Spacer()
                }
                .padding(.top, 8)
            }

            if viewModel.phase == .continueOffer {
                ExtraLifeOfferView(
                    isBeatTheClock: viewModel.mode == .beatTheClock,
                    secondsLeft: viewModel.offerSecondsLeft,
                    totalSeconds: SoloGameViewModel.offerDuration,
                    livesLeftToday: AdsService.shared.extraLivesLeftToday,
                    isWatching: viewModel.isWatchingAd,
                    onWatch: { Haptics.thump(); viewModel.acceptExtraLife() },
                    onDecline: { viewModel.declineExtraLife() }
                )
                .transition(.opacity)
            }
        }
        .animation(.easeOut(duration: 0.15), value: viewModel.flash)
        .animation(.spring(response: 0.45, dampingFraction: 0.8), value: viewModel.phase)
        .animation(.spring(response: 0.5, dampingFraction: 0.85), value: isWide)
        .bigScreenSupport(isWide: $isWide)
        .onChange(of: tvMonitor.isConnected) { _, connected in isBigScreenLocked = connected }
        .toolbar(.hidden, for: .navigationBar)
        .task { viewModel.start(store: store) }
        .onDisappear { viewModel.stop() }
        .onChange(of: viewModel.timeLeft) { _, _ in
            if viewModel.isUrgent {
                withAnimation(.linear(duration: 0.4)) { shake += 1 }
            }
        }
        .confirmationDialog("Quit this game?", isPresented: $confirmQuit, titleVisibility: .visible) {
            Button("Quit", role: .destructive) { viewModel.stop(); router.popToRoot() }
            Button("Keep Playing", role: .cancel) {}
        }
    }

    private var closeButton: some View {
        Button { confirmQuit = true } label: {
            Image(systemName: "xmark")
                .font(.system(size: 14, weight: .bold))
                .foregroundStyle(.white.opacity(0.7))
                .frame(width: 36, height: 36)
                .background(.white.opacity(0.08), in: .circle)
        }
        .frame(minWidth: 44, minHeight: 44)
        .accessibilityLabel("Quit game")
    }

    private var playfield: some View {
        VStack(spacing: 14) {
            header

            card
                .frame(maxWidth: 270)
                .padding(.top, 4)
                .padding(.bottom, 14)

            if viewModel.mode != .beatTheClock {
                TimerBar(timeLeft: viewModel.timeLeft, totalTime: viewModel.totalTime)
                    .padding(.horizontal, 4)
            }

            if let round = viewModel.round {
                HintGrid(hints: round.hints, revealed: viewModel.revealedHints, blurred: viewModel.mode == .gauntlet)
                AnswerGrid(
                    options: round.options,
                    correctName: round.celebrity.name,
                    selected: viewModel.selectedOption,
                    disabled: viewModel.phase != .playing,
                    onSelect: { viewModel.answer($0) }
                )
            } else {
                Spacer()
                Text("Loading round…")
                    .font(.system(size: 14, weight: .medium, design: .rounded))
                    .foregroundStyle(.white.opacity(0.5))
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 18)
        .padding(.top, 6)
        .frame(maxWidth: 480)
        .modifier(ShakeEffect(amount: 3, animatableData: shake))
        .animation(.spring(response: 0.4, dampingFraction: 0.8), value: viewModel.round?.id)
    }

    /// Landscape / TV layout: picture on the left, hints and answers on the right.
    private var widePlayfield: some View {
        VStack(spacing: 8) {
            header

            GeometryReader { geo in
                let metrics = WideMetrics(size: geo.size)
                HStack(spacing: 24) {
                    VStack(spacing: 8) {
                        card
                            .frame(width: metrics.cardSide, height: metrics.cardSide)

                        if viewModel.mode != .beatTheClock {
                            TimerBar(timeLeft: viewModel.timeLeft, totalTime: viewModel.totalTime)
                        }
                    }
                    .padding(.bottom, 14)
                    VStack(spacing: 10) {
                        if let round = viewModel.round {
                            HintGrid(hints: round.hints, revealed: viewModel.revealedHints, blurred: viewModel.mode == .gauntlet, tileHeight: metrics.tileHeight)
                            AnswerGrid(
                                options: round.options,
                                correctName: round.celebrity.name,
                                selected: viewModel.selectedOption,
                                disabled: viewModel.phase != .playing,
                                tileHeight: metrics.tileHeight,
                                onSelect: { viewModel.answer($0) }
                            )
                        } else {
                            Text("Loading round…")
                                .font(.system(size: 16, weight: .medium, design: .rounded))
                                .foregroundStyle(.white.opacity(0.5))
                        }
                    }
                    .frame(maxWidth: .infinity)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
        }
        .padding(.horizontal, 20)
        .padding(.top, 4)
        .padding(.bottom, 6)
        .frame(maxWidth: 1100)
        .modifier(ShakeEffect(amount: 3, animatableData: shake))
        .animation(.spring(response: 0.4, dampingFraction: 0.8), value: viewModel.round?.id)
    }

    private var card: some View {
        ForeheadCard(portrait: viewModel.round?.portrait, look: viewModel.round?.look ?? .original, isLoading: viewModel.phase == .loading)
            .id(viewModel.round?.id)
            .transition(.asymmetric(insertion: .scale(scale: 0.85).combined(with: .opacity), removal: .opacity))
    }

    private var header: some View {
        HStack(spacing: 10) {
            HStack(spacing: 6) {
                closeButton
                if viewModel.mode == .beatTheClock {
                    HStack(spacing: 4) {
                        Image(systemName: "stopwatch.fill")
                        Text("\(viewModel.timeLeft)s")
                            .contentTransition(.numericText(countsDown: true))
                            .monospacedDigit()
                    }
                    .font(.system(size: 20, weight: .black, design: .rounded))
                    .foregroundStyle(viewModel.timeLeft <= 10 ? Color(hex: 0xF87171) : .white)
                    .shadow(color: viewModel.timeLeft <= 10 ? Theme.red.opacity(0.8) : .clear, radius: 10)
                    .animation(.snappy, value: viewModel.timeLeft)
                } else {
                    HStack(spacing: 2) {
                        ForEach(0..<3, id: \.self) { index in
                            Image(systemName: index < viewModel.lives ? "heart.fill" : "heart")
                                .foregroundStyle(index < viewModel.lives ? Color(hex: 0xF43F5E) : .white.opacity(0.25))
                                .scaleEffect(index < viewModel.lives ? 1 : 0.85)
                                .animation(.spring(response: 0.3, dampingFraction: 0.4), value: viewModel.lives)
                        }
                    }
                    .font(.system(size: 17, weight: .bold))
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)

            VStack(spacing: 0) {
                Text("\(viewModel.score)")
                    .font(.system(size: 22, weight: .black, design: .rounded))
                    .foregroundStyle(.white)
                    .contentTransition(.numericText())
                    .monospacedDigit()
                    .animation(.snappy, value: viewModel.score)
                if viewModel.streak >= 2 {
                    Text("🔥 \(viewModel.streak)")
                        .font(.system(size: 11, weight: .heavy, design: .rounded))
                        .foregroundStyle(Theme.amber)
                } else {
                    Text("PTS")
                        .font(.system(size: 10, weight: .bold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.45))
                }
            }
            .frame(maxWidth: .infinity)

            Text(roundLabel)
                .font(.system(size: 10, weight: .bold, design: .rounded))
                .tracking(1)
                .foregroundStyle(.white.opacity(0.45))
                .frame(maxWidth: .infinity, alignment: .trailing)
        }
    }

    private var roundLabel: String {
        if let max = viewModel.mode.maxRounds { return "ROUND \(viewModel.roundNumber)/\(max)" }
        return "ROUND \(viewModel.roundNumber)"
    }
}

private struct SoloGameOverView: View {
    @Environment(Router.self) private var router
    @Environment(ScoreStore.self) private var store
    let viewModel: SoloGameViewModel
    var isWide: Bool = false
    @State private var trophyBounce: Bool = false

    var body: some View {
        Group {
            if isWide {
                HStack(spacing: 40) {
                    VStack(spacing: 14) {
                        trophy
                        title
                        scoreCard
                    }
                    .frame(maxWidth: .infinity)
                    VStack(spacing: 16) {
                        stats
                        sneakPeekCard
                        buttons
                    }
                    .frame(maxWidth: 380)
                }
                .padding(.horizontal, 32)
                .padding(.vertical, 12)
                .frame(maxWidth: 1000)
            } else {
                FitToScreen {
                    VStack(spacing: 20) {
                        trophy.padding(.top, 12)
                        title
                        scoreCard
                        stats
                        sneakPeekCard
                        buttons.padding(.top, 10)
                    }
                    .padding(.horizontal, 24)
                    .padding(.bottom, 16)
                    .frame(maxWidth: 440)
                }
            }
        }
        .onAppear {
            withAnimation(.easeInOut(duration: 1.2).repeatForever(autoreverses: true)) { trophyBounce = true }
            AdsService.shared.registerGameOver()
        }
        .task { await OfferCenter.shared.offerBundleAfterGame(hasSneakPeek: viewModel.sneakPeek != nil) }
    }

    private var sneakPeekCard: some View {
        Group {
            if let peek = viewModel.sneakPeek,
               let pack = peek.sneakPackID.flatMap({ PackCatalog.pack(withID: $0) }) {
                SneakPeekUnlockCard(
                    pack: pack,
                    metName: peek.celebrity.name,
                    price: Self.sneakPrice(for: pack.id),
                    isPurchasing: StoreService.shared.isPurchasing,
                    onUnlock: { Task { await viewModel.purchaseSneakPeekPack() } },
                    onDecline: { viewModel.declineSneakPeek() }
                )
            }
        }
    }

    /// US-style price with a period decimal separator; falls back to the list price.
    private static func sneakPrice(for packID: String) -> String {
        guard let offering = StoreService.shared.offerings?.current,
              let pkg = offering.availablePackages.first(where: { $0.identifier == packID }) else { return "$0.99" }
        return pkg.storeProduct.localizedPriceString
    }

    private var trophy: some View {
        Text("🏆")
            .font(.system(size: isWide ? 60 : 76))
            .shadow(color: Theme.amber.opacity(0.7), radius: 30)
            .scaleEffect(trophyBounce ? 1.06 : 0.94)
    }

    private var title: some View {
        VStack(spacing: 4) {
            Text("GAME OVER")
                .font(Theme.display(isWide ? 40 : 48))
                .foregroundStyle(LinearGradient(colors: [Color(hex: 0xFCD34D), .white, Color(hex: 0xFDE047)], startPoint: .leading, endPoint: .trailing))
                .shadow(color: Theme.amber.opacity(0.5), radius: 24)
            Text(viewModel.playerName)
                .font(.system(size: 13, weight: .bold, design: .rounded))
                .tracking(1)
                .foregroundStyle(.white.opacity(0.5))
                .lineLimit(1)
        }
    }

    private var scoreCard: some View {
                VStack(spacing: 2) {
                    Text("FINAL SCORE")
                        .font(.system(size: 11, weight: .bold, design: .rounded))
                        .tracking(3)
                        .foregroundStyle(.white.opacity(0.45))
                    Text("\(viewModel.score)")
                        .font(Theme.display(54))
                        .foregroundStyle(.white)
                        .contentTransition(.numericText())
                    Text("pts").font(.system(size: 12, weight: .medium)).foregroundStyle(.white.opacity(0.35))
                }
                .padding(.horizontal, 40).padding(.vertical, isWide ? 12 : 18)
                .background(.white.opacity(0.05), in: .rect(cornerRadius: 24))
                .overlay(RoundedRectangle(cornerRadius: 24).strokeBorder(.white.opacity(0.1)))
    }

    private var stats: some View {
        VStack(spacing: 20) {
                HStack(spacing: 10) {
                    StatPill(text: "\(viewModel.correctCount) correct", icon: "checkmark.circle.fill", tint: Theme.emerald)
                    StatPill(text: "Best streak \(viewModel.bestStreak)", icon: "flame.fill", tint: Theme.amber)
                }

                if viewModel.isNewHighScore && viewModel.score > 0 {
                    Text("🎉 NEW HIGH SCORE!")
                        .font(.system(size: 15, weight: .black, design: .rounded))
                        .tracking(1.5)
                        .foregroundStyle(Theme.amber)
                } else if store.highScore > 0 {
                    Text("Best: \(store.highScore) pts")
                        .font(.system(size: 13, weight: .bold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.4))
                }
        }
    }

    private var buttons: some View {
                VStack(spacing: isWide ? 10 : 16) {
                    Button {
                        Haptics.thump()
                        AdsService.shared.maybeShowInterstitial { viewModel.restart() }
                    } label: {
                        Label("Play Again", systemImage: "arrow.counterclockwise")
                    }
                    .buttonStyle(.arcadePurple)

                    Rectangle()
                        .fill(.white.opacity(0.08))
                        .frame(height: 1)
                        .padding(.vertical, 2)

                    Button {
                        AdsService.shared.maybeShowInterstitial { router.replaceTop(with: .teamSetup) }
                    } label: {
                        Label("Head to Head", systemImage: "figure.fencing")
                    }
                    .buttonStyle(.arcadeCoral)

                    Button("Home") { AdsService.shared.maybeShowInterstitial { router.popToRoot() } }
                        .font(.system(size: 15, weight: .bold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.6))
                        .frame(minHeight: 44)
                }
    }
}

/// The game-over offer to unlock the pack the round's sneak peek came from.
private struct SneakPeekUnlockCard: View {
    let pack: PackCatalog.Pack
    let metName: String
    let price: String
    let isPurchasing: Bool
    let onUnlock: () -> Void
    let onDecline: () -> Void
    @State private var greeted = false

    var body: some View {
        VStack(spacing: 10) {
            Text("SNEAK PEEK \u{2022} \(pack.title.uppercased()) \(pack.emoji)")
                .font(.system(size: 11, weight: .black, design: .rounded))
                .tracking(1.5)
                .foregroundStyle(Theme.amber)
            Text("You met \(metName)")
                .font(.system(size: 17, weight: .black, design: .rounded))
                .foregroundStyle(.white)
                .lineLimit(1)
                .minimumScaleFactor(0.7)
            Text("Unlock all \(pack.names.count) faces for \(price)")
                .font(.system(size: 13, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.6))

            Button {
                Haptics.thump()
                onUnlock()
            } label: {
                Label("Unlock", systemImage: "lock.open.fill")
            }
            .buttonStyle(.arcadeCoral)
            .disabled(isPurchasing)

            Button("Not now") {
                Haptics.tick(heavy: false)
                onDecline()
            }
            .font(.system(size: 13, weight: .bold, design: .rounded))
            .foregroundStyle(.white.opacity(0.4))
            .frame(minHeight: 32)
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 14)
        .frame(maxWidth: .infinity)
        .background(.white.opacity(0.05), in: .rect(cornerRadius: 20))
        .overlay(RoundedRectangle(cornerRadius: 20).strokeBorder(Theme.amber.opacity(0.35)))
        .onAppear {
            guard !greeted else { return }
            greeted = true
            Haptics.tick(heavy: false)
        }
    }
}
