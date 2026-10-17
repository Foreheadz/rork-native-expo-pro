import SwiftUI

struct SoloGameView: View {
    @Environment(Router.self) private var router
    @Environment(ScoreStore.self) private var store
    @State private var viewModel: SoloGameViewModel
    @State private var shake: CGFloat = 0
    @State private var confirmQuit: Bool = false
    @State private var isWide: Bool = false
    @State private var isBigScreenLocked: Bool = OrientationController.isLandscapeLocked
    @State private var tvMonitor = ExternalDisplayMonitor.shared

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
                    coinsBalance: CoinService.shared.balance,
                    onWatch: { Haptics.thump(); viewModel.acceptExtraLife() },
                    onUseCoins: { viewModel.acceptExtraLifeWithCoins() },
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

    private var playfield: some View {
        VStack(spacing: 14) {
            header

            HStack {
                FreeCoinsButton()
                Spacer()
                CoinPill(glow: true)
            }
            .padding(.horizontal, 4)

            card
                .frame(maxWidth: 270)
                .padding(.top, 4)
                .padding(.bottom, 14)

            if viewModel.mode != .beatTheClock {
                HStack(spacing: 8) {
                    TimerBar(timeLeft: viewModel.timeLeft, totalTime: viewModel.totalTime)
                    TimeBoostPill(viewModel: viewModel)
                        .frame(width: 86)
                }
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

            HStack {
                FreeCoinsButton()
                Spacer()
                CoinPill(glow: true)
            }
            .padding(.horizontal, 4)

            GeometryReader { geo in
                let metrics = WideMetrics(size: geo.size)
                HStack(spacing: 24) {
                    VStack(spacing: 8) {
                        card
                            .frame(width: metrics.cardSide, height: metrics.cardSide)

                        if viewModel.mode != .beatTheClock {
                            HStack(spacing: 8) {
                                TimerBar(timeLeft: viewModel.timeLeft, totalTime: viewModel.totalTime)
                                TimeBoostPill(viewModel: viewModel)
                                    .frame(width: 86)
                            }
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
            Button { confirmQuit = true } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(.white.opacity(0.7))
                    .frame(width: 36, height: 36)
                    .background(.white.opacity(0.08), in: .circle)
            }
            .frame(minWidth: 44, minHeight: 44)

            Group {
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

            Spacer()

            Text(roundLabel)
                .font(.system(size: 10, weight: .bold, design: .rounded))
                .tracking(1)
                .foregroundStyle(.white.opacity(0.45))

            Spacer()

            VStack(alignment: .trailing, spacing: 0) {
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

                if viewModel.coinsEarned > 0 {
                    CoinsEarnedRow(earned: viewModel.coinsEarned)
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
