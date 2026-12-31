import SwiftUI

/// The Daily Challenge round: same playfield as Single Player, one face, 8 seconds.
struct DailyGameView: View {
    @Environment(Router.self) private var router
    @Environment(ScoreStore.self) private var store
    @State private var viewModel = DailyGameViewModel()
    @State private var shake: CGFloat = 0
    @State private var confirmQuit: Bool = false
    @State private var askName = false
    @State private var nameDraft = ""
    @State private var isWide: Bool = false
    @State private var isBigScreenLocked: Bool = ExternalDisplayMonitor.shared.isConnected || OrientationController.isLandscapeLocked
    @State private var tvMonitor = ExternalDisplayMonitor.shared

    var body: some View {
        ZStack {
            GameBackground(mood: viewModel.mood)

            if viewModel.phase == .result {
                if let result = viewModel.result, let puzzle = viewModel.puzzle {
                    DailyResultView(result: result, celebrity: puzzle.celebrity, look: puzzle.look)
                        .transition(.scale(scale: 0.94).combined(with: .opacity))
                }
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
        }
        .animation(.easeOut(duration: 0.15), value: viewModel.flash)
        .animation(.spring(response: 0.45, dampingFraction: 0.8), value: viewModel.phase)
        .animation(.spring(response: 0.5, dampingFraction: 0.85), value: isWide)
        .bigScreenSupport(isWide: $isWide)
        .onChange(of: tvMonitor.isConnected) { _, connected in isBigScreenLocked = connected }
        .toolbar(viewModel.phase == .result ? .visible : .hidden, for: .navigationBar)
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
        // Asked before the round, so the clock and today's try haven't started yet.
        .task {
            if store.playerName.isEmpty { askName = true } else { viewModel.start() }
        }
        .alert("Your name on the board", isPresented: $askName) {
            TextField("Name", text: $nameDraft)
                .textInputAutocapitalization(.words)
            Button("Play") {
                store.playerName = String(nameDraft.trimmingCharacters(in: .whitespacesAndNewlines).prefix(20))
                viewModel.start()
            }
            Button("Skip", role: .cancel) { viewModel.start() }
        } message: {
            Text("Everyone sees this next to your Daily score. Keep it friendly.")
        }
        // Time running out ends the round, so a pending quit question no longer applies.
        .onChange(of: viewModel.phase) { _, phase in if phase == .result { confirmQuit = false } }
        .onDisappear { viewModel.abandon() }
        .onChange(of: viewModel.timeLeft) { _, _ in
            if viewModel.isUrgent {
                withAnimation(.linear(duration: 0.4)) { shake += 1 }
            }
        }
        .confirmationDialog("Quit the Daily? Today's try will be used.", isPresented: $confirmQuit, titleVisibility: .visible) {
            Button("Quit", role: .destructive) { viewModel.abandon(); router.popToRoot() }
            Button("Keep Playing", role: .cancel) {}
        }
    }

    // MARK: Portrait playfield (same structure as SoloGameView)

    private var playfield: some View {
        VStack(spacing: 14) {
            header

            TimerBar(timeLeft: viewModel.timeLeft, totalTime: viewModel.totalTime)
                .padding(.horizontal, 4)

            card
                .frame(maxWidth: 270)
                .padding(.top, 4)
                .padding(.bottom, 18)

            if let round = viewModel.round {
                HintGrid(hints: round.hints, revealed: viewModel.revealedHints)
                AnswerGrid(
                    options: round.options,
                    correctName: round.celebrity.name,
                    selected: viewModel.selectedOption,
                    disabled: viewModel.phase != .playing,
                    onSelect: { viewModel.answer($0) }
                )
            } else {
                Spacer()
                Text("Loading today's forehead…")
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
            TimerBar(timeLeft: viewModel.timeLeft, totalTime: viewModel.totalTime)
                .padding(.horizontal, 4)
            GeometryReader { geo in
                let metrics = WideMetrics(size: geo.size)
                HStack(spacing: 24) {
                    card
                        .frame(width: metrics.cardSide, height: metrics.cardSide)
                        .padding(.bottom, 14)
                    VStack(spacing: 10) {
                        if let round = viewModel.round {
                            HintGrid(hints: round.hints, revealed: viewModel.revealedHints, tileHeight: metrics.tileHeight)
                            AnswerGrid(
                                options: round.options,
                                correctName: round.celebrity.name,
                                selected: viewModel.selectedOption,
                                disabled: viewModel.phase != .playing,
                                tileHeight: metrics.tileHeight,
                                onSelect: { viewModel.answer($0) }
                            )
                        } else {
                            Text("Loading today's forehead…")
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

    private func toggleBigScreen() {
        isBigScreenLocked.toggle()
        OrientationController.setLandscape(isBigScreenLocked)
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

            BigScreenButton(isOn: isBigScreenLocked) { toggleBigScreen() }

            Text("DAILY #\(viewModel.puzzle?.number ?? 0)")
                .font(.system(size: 14, weight: .black, design: .rounded))
                .tracking(1.5)
                .foregroundStyle(Theme.amber)
                .padding(.horizontal, 12)
                .padding(.vertical, 7)
                .background(Theme.amber.opacity(0.14), in: .capsule)
                .overlay(Capsule().strokeBorder(Theme.amber.opacity(0.35)))

            Spacer()

            VStack(spacing: 0) {
                Text(store.playerName.isEmpty ? "Daily" : store.playerName)
                    .font(.system(size: 15, weight: .black, design: .rounded))
                    .foregroundStyle(.white)
                    .lineLimit(1)
                Text("8 SECONDS · ONE TRY")
                    .font(.system(size: 10, weight: .bold, design: .rounded))
                    .tracking(1)
                    .foregroundStyle(.white.opacity(0.45))
            }

            Spacer()

            VStack(alignment: .trailing, spacing: 0) {
                Text("--")
                    .font(.system(size: 22, weight: .black, design: .rounded))
                    .foregroundStyle(.white)
                Text("PTS")
                    .font(.system(size: 10, weight: .bold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.45))
            }
        }
    }
}

/// Route entry: shows today's stored result (from the Daily button after playing,
/// or the noon reminder).
struct DailyResultRouteView: View {
    @Environment(Router.self) private var router
    @State private var service = DailyChallengeService.shared
    @State private var look: ForeheadLook = .original

    var body: some View {
        ZStack {
            GameBackground()
            if let result = service.todayResult {
                DailyResultView(
                    result: result,
                    celebrity: CelebrityCatalog.shared.celebrities.first { $0.id == result.celebrityID },
                    look: look
                )
            } else {
                Text("No Daily played yet today.")
                    .font(.system(size: 15, weight: .bold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.6))
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
        .onAppear {
            service.revalidate()
            look = DailyChallengeService.shared.makePuzzle()?.look ?? .original
        }
    }
}

/// Daily result: verdict, the face still hidden with its name, points, Share and the next-noon countdown.
struct DailyResultView: View {
    @Environment(Router.self) private var router
    @Environment(\.verticalSizeClass) private var verticalSizeClass
    let result: DailyResult
    let celebrity: Celebrity?
    var look: ForeheadLook = .original

    @State private var loadedPortrait: Portrait?
    @State private var appeared: Bool = false

    private var revealCard: some View {
        ForeheadCard(
            portrait: loadedPortrait,
            look: look,
            label: result.correct ? result.celebrityName : "IT WAS… \(result.celebrityName)"
        )
        .frame(maxWidth: 240)
    }

    private var shareText: String {
        if result.correct {
            if let standing = WorldBoardService.shared.standings[result.number], let rank = standing.rank, standing.total > 1 {
                return "Foreheadz Daily #\(result.number) — got it in \(String(format: "%.1f", result.seconds))s, #\(rank) of \(standing.total) worldwide 🌍🧠 Can you beat that?"
            }
            return "Foreheadz Daily #\(result.number) — got it in \(String(format: "%.1f", result.seconds))s 🧠 Can you beat that?"
        }
        return "Foreheadz Daily #\(result.number) — missed it! Can you name today's forehead? 🧠"
    }

    private var verdict: some View {
        Text(result.correct ? "GOT IT!" : "MISSED IT!")
            .font(Theme.display(46))
            .tracking(2)
            .foregroundStyle(result.correct
                ? AnyShapeStyle(LinearGradient(colors: [Color(hex: 0xFCD34D), .white, Color(hex: 0xFDE047)], startPoint: .leading, endPoint: .trailing))
                : AnyShapeStyle(Color.white.opacity(0.85)))
            .shadow(color: result.correct ? Theme.amber.opacity(0.5) : .black.opacity(0.4), radius: 24)
            .padding(.top, 8)
    }

    @ViewBuilder private var details: some View {
        if result.correct {
            HStack(spacing: 8) {
                Image(systemName: "trophy.fill").foregroundStyle(Theme.amber)
                Text("\(result.points) pts · \(String(format: "%.1f", result.seconds))s")
                    .font(.system(size: 22, weight: .black, design: .rounded))
                    .foregroundStyle(Theme.amber)
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 9)
            .background(Theme.amber.opacity(0.16), in: .capsule)
            .overlay(Capsule().strokeBorder(Theme.amber.opacity(0.4)))
        } else {
            Text("There's always tomorrow.")
                .font(.system(size: 15, weight: .bold, design: .rounded))
                .foregroundStyle(.white.opacity(0.55))
        }

        WorldStandingCard(daily: result.number)

        TimelineView(.everyMinute) { _ in
            Text("Next forehead in \(DailySchedule.countdownText())")
                .font(.system(size: 13, weight: .heavy, design: .rounded))
                .tracking(1)
                .foregroundStyle(.white.opacity(0.5))
        }

        HStack(spacing: 12) {
            ShareLink(item: shareText) {
                Label("Share", systemImage: "square.and.arrow.up")
            }
            .buttonStyle(.arcadePurple)
            .frame(maxWidth: 150)

            Button {
                Haptics.tap()
                router.popToRoot()
            } label: {
                Label("Done", systemImage: "house.fill")
            }
            .buttonStyle(.arcadeCoral)
            .frame(maxWidth: 150)
        }
        .padding(.top, 6)

        Button {
            Haptics.tap()
            router.popToRoot()
            router.tab = .leaderboard
        } label: {
            Label("See worldwide board", systemImage: "globe.americas.fill")
                .font(.system(size: 15, weight: .heavy, design: .rounded))
                .foregroundStyle(.white.opacity(0.85))
        }
        .buttonStyle(PressableStyle())
    }

    var body: some View {
        FitToScreen {
            // Sideways there isn't room for one column, so the face sits beside the details.
            if verticalSizeClass == .compact {
                HStack(spacing: 24) {
                    VStack(spacing: 12) {
                        verdict
                        revealCard
                    }
                    .frame(maxWidth: 260)
                    VStack(spacing: 12) { details }
                        .frame(maxWidth: 440)
                }
                .padding(.horizontal, 24)
                .padding(.bottom, 8)
            } else {
                VStack(spacing: 18) {
                    verdict
                    revealCard
                    details
                }
                .padding(.horizontal, 24)
                .padding(.bottom, 16)
                .frame(maxWidth: 440)
            }
        }
        .opacity(appeared ? 1 : 0)
        .scaleEffect(appeared ? 1 : 0.96)
        .onAppear {
            withAnimation(.spring(response: 0.4, dampingFraction: 0.8)) { appeared = true }
            if !result.correct { Haptics.warning() }
        }
        .task {
            guard loadedPortrait == nil, let celebrity else { return }
            loadedPortrait = await PortraitService.shared.portrait(for: celebrity)
        }
    }
}
