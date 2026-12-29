import SwiftUI

struct TeamGameView: View {
    @Environment(Router.self) private var router
    @State private var viewModel: TeamGameViewModel
    @State private var confirmQuit: Bool = false
    @State private var shake: CGFloat = 0
    @State private var isWide: Bool = false
    @State private var isBigScreenLocked: Bool = ExternalDisplayMonitor.shared.isConnected || OrientationController.isLandscapeLocked
    @State private var tvMonitor = ExternalDisplayMonitor.shared

    private let teamColors: [Color] = [Theme.purple, Color(hex: 0xEC4899)]

    init(team1: String, team2: String, rounds: Int) {
        _viewModel = State(initialValue: TeamGameViewModel(team1: team1, team2: team2, rounds: rounds))
    }

    private var tint: Color { teamColors[viewModel.activeTeam] }

    var body: some View {
        ZStack {
            GameBackground(mood: viewModel.mood)

            switch viewModel.phase {
            case .preparing:
                ProgressView().tint(Theme.purple).controlSize(.large)
            case .handoff:
                Group { if isWide { wideHandoff } else { handoff } }
                    .transition(.scale(scale: 0.9).combined(with: .opacity))
            case .playing:
                Group {
                    if isWide {
                        widePlayfield
                    } else {
                        FitToScreen(minScale: 0.6, topAligned: true) { playfield }
                    }
                }
                    .transition(.opacity)
            case .turnResult:
                Group { if isWide { wideTurnResult } else { turnResult } }
                    .transition(.scale(scale: 0.9).combined(with: .opacity))
            case .gameOver:
                Group { if isWide { wideGameOver } else { gameOver } }
                    .transition(.scale(scale: 0.9).combined(with: .opacity))
                    .onAppear { AdsService.shared.registerGameOver() }
                    .task { await OfferCenter.shared.offerBundleAfterGame(hasSneakPeek: false) }
            }

            if viewModel.isUrgent { UrgencyVignette() }
            ConfettiView(trigger: viewModel.confettiTrigger)

            if let flash = viewModel.flash {
                AnswerFlashView(flash: flash).id(flash.id).transition(.opacity)
            }
            if let milestone = viewModel.milestone {
                MilestoneBanner(milestone: milestone) { viewModel.milestone = nil }.id(milestone.id)
            }
        }
        .animation(.easeOut(duration: 0.15), value: viewModel.flash)
        .animation(.spring(response: 0.45, dampingFraction: 0.8), value: viewModel.phase)
        .animation(.spring(response: 0.5, dampingFraction: 0.85), value: isWide)
        .bigScreenSupport(isWide: $isWide)
        .onChange(of: tvMonitor.isConnected) { _, connected in isBigScreenLocked = connected }
        .toolbar(.hidden, for: .navigationBar)
        .task { viewModel.prepare() }
        .onDisappear { viewModel.stop() }
        .onChange(of: viewModel.timeLeft) { _, _ in
            if viewModel.isUrgent { withAnimation(.linear(duration: 0.4)) { shake += 1 } }
        }
        .confirmationDialog("Quit this battle?", isPresented: $confirmQuit, titleVisibility: .visible) {
            Button("Quit", role: .destructive) { viewModel.stop(); router.popToRoot() }
            Button("Keep Playing", role: .cancel) {}
        }
    }

    // MARK: Handoff

    private var handoff: some View {
        VStack(spacing: 22) {
            HStack {
                closeButton
                tvButton
                Spacer()
            }
            Spacer()
            Text("ROUND \(viewModel.currentRound) OF \(viewModel.totalRounds)")
                .font(.system(size: 13, weight: .black, design: .rounded))
                .tracking(3)
                .foregroundStyle(.white.opacity(0.5))
            Text("PASS THE PHONE TO")
                .font(.system(size: 15, weight: .bold, design: .rounded))
                .tracking(2)
                .foregroundStyle(.white.opacity(0.7))
            Text(viewModel.teams[viewModel.activeTeam])
                .font(Theme.display(46))
                .foregroundStyle(tint)
                .shadow(color: tint.opacity(0.8), radius: 24)
                .multilineTextAlignment(.center)
                .lineLimit(2)
                .minimumScaleFactor(0.6)
            scoreboard
            Spacer()
            goButton
        }
        .padding(.horizontal, 24)
        .padding(.bottom, 20)
        .frame(maxWidth: 460)
    }

    private var goButton: some View {
        Button {
            viewModel.startTurn()
        } label: {
            Label("Go! 30 seconds", systemImage: "bolt.fill")
        }
        .buttonStyle(viewModel.activeTeam == 0 ? .arcadePurple : .arcadeCoral)
    }

    private var wideHandoff: some View {
        VStack(spacing: 0) {
            HStack {
                closeButton
                tvButton
                Spacer()
            }
            HStack(spacing: 40) {
                VStack(spacing: 10) {
                    Text("ROUND \(viewModel.currentRound) OF \(viewModel.totalRounds)")
                        .font(.system(size: 14, weight: .black, design: .rounded))
                        .tracking(3)
                        .foregroundStyle(.white.opacity(0.5))
                    Text("PASS THE PHONE TO")
                        .font(.system(size: 16, weight: .bold, design: .rounded))
                        .tracking(2)
                        .foregroundStyle(.white.opacity(0.7))
                    Text(viewModel.teams[viewModel.activeTeam])
                        .font(Theme.display(56))
                        .foregroundStyle(tint)
                        .shadow(color: tint.opacity(0.8), radius: 24)
                        .multilineTextAlignment(.center)
                        .lineLimit(2)
                        .minimumScaleFactor(0.5)
                }
                .frame(maxWidth: .infinity)
                VStack(spacing: 22) {
                    scoreboard
                    goButton
                }
                .frame(maxWidth: 380)
            }
            .frame(maxHeight: .infinity)
        }
        .padding(.horizontal, 24)
        .padding(.bottom, 12)
        .frame(maxWidth: 1000)
    }

    private var scoreboard: some View {
        HStack(spacing: 12) {
            ForEach(0..<2, id: \.self) { index in
                VStack(spacing: 4) {
                    Text(viewModel.teams[index])
                        .font(.system(size: 13, weight: .heavy, design: .rounded))
                        .foregroundStyle(teamColors[index])
                        .lineLimit(1)
                    Text("\(viewModel.scores[index])")
                        .font(Theme.display(28))
                        .foregroundStyle(.white)
                        .contentTransition(.numericText())
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 14)
                .background(teamColors[index].opacity(index == viewModel.activeTeam ? 0.18 : 0.06), in: .rect(cornerRadius: 18))
                .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(teamColors[index].opacity(index == viewModel.activeTeam ? 0.7 : 0.2), lineWidth: 1.5))
            }
        }
    }

    // MARK: Playing

    private var playHeader: some View {
            HStack(spacing: 10) {
                closeButton
                tvButton
                VStack(alignment: .leading, spacing: 0) {
                    Text(viewModel.teams[viewModel.activeTeam])
                        .font(.system(size: 16, weight: .black, design: .rounded))
                        .foregroundStyle(tint)
                        .lineLimit(1)
                    Text("ROUND \(viewModel.currentRound)/\(viewModel.totalRounds)")
                        .font(.system(size: 10, weight: .bold, design: .rounded))
                        .tracking(1)
                        .foregroundStyle(.white.opacity(0.45))
                }
                Spacer()
                VStack(alignment: .trailing, spacing: 0) {
                    Text("\(viewModel.scores[viewModel.activeTeam])")
                        .font(.system(size: 22, weight: .black, design: .rounded))
                        .foregroundStyle(.white)
                        .contentTransition(.numericText())
                        .monospacedDigit()
                        .animation(.snappy, value: viewModel.scores)
                    Text(viewModel.streak >= 2 ? "🔥 \(viewModel.streak)" : "PTS")
                        .font(.system(size: 10, weight: .heavy, design: .rounded))
                        .foregroundStyle(viewModel.streak >= 2 ? Theme.amber : .white.opacity(0.45))
                }
            }
    }

    private var card: some View {
        ForeheadCard(portrait: viewModel.round?.portrait, look: viewModel.round?.look ?? .original, isLoading: viewModel.round == nil || viewModel.isAdvancing && viewModel.flash == nil)
            .id(viewModel.round?.id)
            .transition(.asymmetric(insertion: .scale(scale: 0.85).combined(with: .opacity), removal: .opacity))
    }

    /// Landscape / TV layout: picture on the left, hints and answers on the right.
    private var widePlayfield: some View {
        VStack(spacing: 8) {
            HStack(spacing: 16) {
                playHeader
                miniScores
            }
            TimerBar(timeLeft: viewModel.timeLeft, totalTime: TeamGameViewModel.turnTime)
                .padding(.horizontal, 4)
            GeometryReader { geo in
                let metrics = WideMetrics(size: geo.size)
                HStack(spacing: 24) {
                    card
                        .frame(width: metrics.cardSide, height: metrics.cardSide)
                        .padding(.bottom, 14)
                    VStack(spacing: 10) {
                        if let round = viewModel.round {
                            HintGrid(hints: round.hints, revealed: viewModel.isAdvancing ? 0 : viewModel.revealedHints, tileHeight: metrics.tileHeight)
                            AnswerGrid(
                                options: round.options,
                                correctName: round.celebrity.name,
                                selected: nil,
                                disabled: viewModel.isAdvancing,
                                tileHeight: metrics.tileHeight,
                                onSelect: { viewModel.answer($0) }
                            )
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

    /// Both team totals, always visible on the big screen.
    private var miniScores: some View {
        HStack(spacing: 8) {
            ForEach(0..<2, id: \.self) { index in
                HStack(spacing: 6) {
                    Circle().fill(teamColors[index]).frame(width: 8, height: 8)
                    Text(viewModel.teams[index])
                        .font(.system(size: 12, weight: .heavy, design: .rounded))
                        .foregroundStyle(.white.opacity(0.75))
                        .lineLimit(1)
                        .frame(maxWidth: 90)
                    Text("\(viewModel.scores[index])")
                        .font(.system(size: 15, weight: .black, design: .rounded))
                        .foregroundStyle(.white)
                        .monospacedDigit()
                        .contentTransition(.numericText())
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(teamColors[index].opacity(index == viewModel.activeTeam ? 0.22 : 0.07), in: .capsule)
                .overlay(Capsule().strokeBorder(teamColors[index].opacity(index == viewModel.activeTeam ? 0.7 : 0.2)))
            }
        }
        .animation(.snappy, value: viewModel.scores)
    }

    private var playfield: some View {
        VStack(spacing: 14) {
            playHeader

            TimerBar(timeLeft: viewModel.timeLeft, totalTime: TeamGameViewModel.turnTime)
                .padding(.horizontal, 4)

            card
                .frame(maxWidth: 270)
                .padding(.top, 4)
                .padding(.bottom, 18)

            if let round = viewModel.round {
                HintGrid(hints: round.hints, revealed: viewModel.isAdvancing ? 0 : viewModel.revealedHints)
                AnswerGrid(
                    options: round.options,
                    correctName: round.celebrity.name,
                    selected: nil,
                    disabled: viewModel.isAdvancing,
                    onSelect: { viewModel.answer($0) }
                )
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 18)
        .padding(.top, 6)
        .frame(maxWidth: 480)
        .modifier(ShakeEffect(amount: 3, animatableData: shake))
        .animation(.spring(response: 0.4, dampingFraction: 0.8), value: viewModel.round?.id)
    }

    // MARK: Turn result

    private var turnResult: some View {
        VStack(spacing: 18) {
            Spacer(minLength: 10)
            Text("TIME'S UP!")
                .font(Theme.display(40))
                .foregroundStyle(.white)
                .shadow(color: tint.opacity(0.8), radius: 20)
            Text(viewModel.teams[viewModel.activeTeam])
                .font(.system(size: 20, weight: .black, design: .rounded))
                .foregroundStyle(tint)
            HStack(alignment: .firstTextBaseline, spacing: 6) {
                Text(viewModel.turnScore >= 0 ? "+\(viewModel.turnScore)" : "\(viewModel.turnScore)")
                    .font(Theme.display(60))
                    .foregroundStyle(.white)
                Text("pts")
                    .font(.system(size: 22, weight: .bold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.5))
            }

            resultsList
                .frame(maxHeight: 260)

            scoreboard
            Button(nextLabel) { tapNextTurn() }
                .buttonStyle(.arcadePurple)
        }
        .padding(.horizontal, 24)
        .padding(.bottom, 20)
        .frame(maxWidth: 460)
    }

    private var resultsList: some View {
        ScrollView {
            VStack(spacing: 8) {
                ForEach(Array(viewModel.turnResults.enumerated()), id: \.offset) { _, result in
                    HStack {
                        Image(systemName: result.correct ? "checkmark.circle.fill" : "xmark.circle.fill")
                            .foregroundStyle(result.correct ? Theme.emerald : Theme.red)
                        Text(result.name)
                            .font(.system(size: 15, weight: .semibold, design: .rounded))
                            .foregroundStyle(.white.opacity(0.85))
                        Spacer()
                    }
                    .padding(.horizontal, 14).padding(.vertical, 10)
                    .background(.white.opacity(0.05), in: .rect(cornerRadius: 12))
                }
                if viewModel.turnResults.isEmpty {
                    Text("No guesses this turn")
                        .font(.system(size: 14, weight: .medium, design: .rounded))
                        .foregroundStyle(.white.opacity(0.4))
                }
            }
        }
    }

    private var wideTurnResult: some View {
        HStack(spacing: 36) {
            VStack(spacing: 12) {
                Text("TIME'S UP!")
                    .font(Theme.display(44))
                    .foregroundStyle(.white)
                    .shadow(color: tint.opacity(0.8), radius: 20)
                Text(viewModel.teams[viewModel.activeTeam])
                    .font(.system(size: 22, weight: .black, design: .rounded))
                    .foregroundStyle(tint)
                    .lineLimit(1)
                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    Text(viewModel.turnScore >= 0 ? "+\(viewModel.turnScore)" : "\(viewModel.turnScore)")
                        .font(Theme.display(64))
                        .foregroundStyle(.white)
                    Text("pts")
                        .font(.system(size: 22, weight: .bold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.5))
                }
                scoreboard
            }
            .frame(maxWidth: .infinity)
            VStack(spacing: 14) {
                resultsList
                Button(nextLabel) { tapNextTurn() }
                    .buttonStyle(.arcadePurple)
            }
            .frame(maxWidth: 380)
        }
        .padding(.horizontal, 28)
        .padding(.vertical, 12)
        .frame(maxWidth: 1000)
    }

    /// Next Round after Team 2 finished a round shows an ad first (both teams done), then the next round starts.
    private func tapNextTurn() {
        if viewModel.activeTeam == 1 && viewModel.currentRound < viewModel.totalRounds {
            AdsService.shared.showInterstitialNow { viewModel.nextTurn() }
        } else {
            viewModel.nextTurn()
        }
    }

    private var nextLabel: String {
        if viewModel.activeTeam == 0 { return "\(viewModel.teams[1])'s Turn" }
        return viewModel.currentRound >= viewModel.totalRounds ? "See Results" : "Next Round"
    }

    // MARK: Game over

    private var gameOver: some View {
        VStack(spacing: 20) {
            Spacer()
            Text(viewModel.winnerIndex == nil ? "🤝" : "👑")
                .font(.system(size: 80))
                .shadow(color: Theme.amber.opacity(0.7), radius: 30)
            if let winner = viewModel.winnerIndex {
                Text(viewModel.teams[winner])
                    .font(Theme.display(42))
                    .foregroundStyle(teamColors[winner])
                    .shadow(color: teamColors[winner].opacity(0.8), radius: 24)
                    .multilineTextAlignment(.center)
                    .minimumScaleFactor(0.6)
                Text("WINS!")
                    .font(Theme.display(36))
                    .foregroundStyle(LinearGradient(colors: [Color(hex: 0xFCD34D), .white, Color(hex: 0xFDE047)], startPoint: .leading, endPoint: .trailing))
            } else {
                Text("IT'S A TIE!")
                    .font(Theme.display(42))
                    .foregroundStyle(.white)
            }
            scoreboard
            Spacer()
            gameOverButtons
        }
        .padding(.horizontal, 24)
        .padding(.bottom, 20)
        .frame(maxWidth: 460)
    }

    private var gameOverButtons: some View {
        VStack(spacing: 16) {
            Button {
                AdsService.shared.maybeShowInterstitial { viewModel.rematch() }
            } label: {
                Label("Rematch", systemImage: "arrow.counterclockwise")
            }
            .buttonStyle(.arcadeCoral)
            Button("Home") { AdsService.shared.maybeShowInterstitial { router.popToRoot() } }
                .font(.system(size: 15, weight: .bold, design: .rounded))
                .foregroundStyle(.white.opacity(0.6))
                .frame(minHeight: 44)
        }
    }

    private var wideGameOver: some View {
        HStack(spacing: 40) {
            VStack(spacing: 10) {
                Text(viewModel.winnerIndex == nil ? "🤝" : "👑")
                    .font(.system(size: 64))
                    .shadow(color: Theme.amber.opacity(0.7), radius: 30)
                if let winner = viewModel.winnerIndex {
                    Text(viewModel.teams[winner])
                        .font(Theme.display(48))
                        .foregroundStyle(teamColors[winner])
                        .shadow(color: teamColors[winner].opacity(0.8), radius: 24)
                        .multilineTextAlignment(.center)
                        .lineLimit(2)
                        .minimumScaleFactor(0.5)
                    Text("WINS!")
                        .font(Theme.display(40))
                        .foregroundStyle(LinearGradient(colors: [Color(hex: 0xFCD34D), .white, Color(hex: 0xFDE047)], startPoint: .leading, endPoint: .trailing))
                } else {
                    Text("IT'S A TIE!")
                        .font(Theme.display(48))
                        .foregroundStyle(.white)
                }
            }
            .frame(maxWidth: .infinity)
            VStack(spacing: 22) {
                scoreboard
                gameOverButtons
            }
            .frame(maxWidth: 380)
        }
        .padding(.horizontal, 28)
        .padding(.vertical, 12)
        .frame(maxWidth: 1000)
    }

    private var tvButton: some View {
        BigScreenButton(isOn: isBigScreenLocked) {
            isBigScreenLocked.toggle()
            OrientationController.setLandscape(isBigScreenLocked)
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
    }
}
