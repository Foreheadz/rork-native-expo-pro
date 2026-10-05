import SwiftUI

/// Hosts the whole daily ritual: ready → 3-2-1 → the 7-second face → result.
struct DailyChallengeView: View {
    @Environment(Router.self) private var router
    @State private var viewModel = DailyGameViewModel()
    @State private var shake: CGFloat = 0

    var body: some View {
        ZStack {
            GameBackground()
            content
            ConfettiView(trigger: viewModel.confettiTrigger)
            if let flash = viewModel.flash {
                AnswerFlashView(flash: flash).id(flash.id).transition(.opacity)
            }
        }
        .toolbar(.hidden, for: .navigationBar)
        .task { await viewModel.prepare() }
        .onDisappear {
            viewModel.abandonIfUnfinished()
            viewModel.stop()
        }
        .onChange(of: viewModel.timeLeft) { _, newValue in
            if viewModel.phase == .playing && newValue <= 3 {
                withAnimation(.linear(duration: 0.3)) { shake += 1 }
            }
        }
        .animation(.spring(response: 0.45, dampingFraction: 0.8), value: viewModel.phase)
    }

    @ViewBuilder
    private var content: some View {
        switch viewModel.phase {
        case .loading:
            ProgressView().tint(Theme.amber).controlSize(.large)
        case .ready:
            DailyReadySection(viewModel: viewModel)
        case .countdown(let count):
            DailyCountdownView(count: count)
        case .playing, .resolving:
            DailyPlaySection(viewModel: viewModel, shake: shake)
        case .result:
            DailyResultSection(viewModel: viewModel)
        }
    }
}

// MARK: - Ready

private struct DailyReadySection: View {
    let viewModel: DailyGameViewModel
    @Environment(Router.self) private var router

    private static let dayParser: DateFormatter = {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM-dd"
        formatter.timeZone = TimeZone(secondsFromGMT: 0)
        return formatter
    }()

    var body: some View {
        VStack(spacing: 0) {
            Button {
                Haptics.tap()
                router.pop()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(.white.opacity(0.7))
                    .frame(width: 36, height: 36)
                    .background(.white.opacity(0.08), in: .circle)
            }
            .frame(minWidth: 44, minHeight: 44)
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.horizontal, 18)
            .padding(.top, 6)

            ScrollView {
                VStack(spacing: 20) {
                    VStack(spacing: 6) {
                        Text("TODAY'S CHALLENGE")
                            .font(.system(size: 12, weight: .heavy, design: .rounded))
                            .tracking(3)
                            .foregroundStyle(Theme.amber)
                        if let face = viewModel.face {
                            Text("DAILY #\(face.day)")
                                .font(Theme.display(40))
                                .foregroundStyle(Theme.titleGradient)
                                .shadow(color: Theme.amber.opacity(0.5), radius: 18)
                            Text(Self.dayParser.date(from: face.date)?.formatted(date: .long, time: .omitted) ?? face.date)
                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                                .foregroundStyle(.white.opacity(0.45))
                        }
                    }
                    .padding(.top, 8)

                    frostedCard

                    HStack(spacing: 8) {
                        rulePill(icon: "clock.fill", text: "7 SECONDS")
                        rulePill(icon: "hand.raised.fill", text: "ONE ATTEMPT")
                        rulePill(icon: "globe", text: "SAME FOR ALL")
                    }

                    if viewModel.isUnavailable {
                        Text("Couldn't load today's face. Check your connection and try again.")
                            .font(.system(size: 14, weight: .medium, design: .rounded))
                            .foregroundStyle(.white.opacity(0.6))
                            .multilineTextAlignment(.center)
                        Button("Try Again") {
                            Haptics.tap()
                            Task { await viewModel.retry() }
                        }
                        .buttonStyle(.arcadeGold.height(52))
                        .frame(maxWidth: 260)
                    } else {
                        Button {
                            Haptics.thump()
                            viewModel.start()
                        } label: {
                            Label("Start", systemImage: "play.fill")
                        }
                        .buttonStyle(.arcadeGold.height(58))
                        .frame(maxWidth: 300)
                    }

                    Text("Everyone worldwide gets the same face. A new one lands at midnight UTC.")
                        .font(.system(size: 12, weight: .medium, design: .rounded))
                        .foregroundStyle(.white.opacity(0.35))
                        .multilineTextAlignment(.center)
                }
                .padding(.horizontal, 22)
                .padding(.bottom, 20)
                .frame(maxWidth: 440)
                .frame(maxWidth: .infinity)
            }
            .scrollBounceBehavior(.basedOnSize)
        }
    }

    /// The face hides behind this frosted card until Start lifts it away.
    private var frostedCard: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 28, style: .continuous)
                .fill(.white.opacity(0.05))
            VStack(spacing: 10) {
                Image(systemName: "eye.slash.fill")
                    .font(.system(size: 48))
                    .foregroundStyle(.white.opacity(0.25))
                Text("WHO'S THE FACE?")
                    .font(.system(size: 11, weight: .heavy, design: .rounded))
                    .tracking(2)
                    .foregroundStyle(.white.opacity(0.4))
            }
        }
        .frame(width: 200, height: 200)
        .overlay { DailyShine() }
        .clipShape(.rect(cornerRadius: 28, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 28, style: .continuous)
                .strokeBorder(Theme.amber.opacity(0.4), lineWidth: 1.5)
        )
        .shadow(color: Theme.amber.opacity(0.25), radius: 30)
    }

    private func rulePill(icon: String, text: String) -> some View {
        HStack(spacing: 6) {
            Image(systemName: icon)
                .font(.system(size: 11, weight: .bold))
            Text(text)
                .font(.system(size: 11, weight: .heavy, design: .rounded))
                .tracking(0.5)
        }
        .foregroundStyle(Theme.amber.opacity(0.9))
        .padding(.horizontal, 12)
        .padding(.vertical, 7)
        .background(Theme.amber.opacity(0.1), in: .capsule)
        .overlay(Capsule().strokeBorder(Theme.amber.opacity(0.25)))
    }
}

/// 3 · 2 · 1 with a punchy scale-in.
private struct DailyCountdownView: View {
    let count: Int

    var body: some View {
        Text("\(count)")
            .font(Theme.display(140))
            .foregroundStyle(
                LinearGradient(colors: [Color(hex: 0xFCD34D), .white, Color(hex: 0xFDE047)], startPoint: .top, endPoint: .bottom)
            )
            .shadow(color: Theme.amber.opacity(0.7), radius: 40)
            .id(count)
            .transition(.scale(scale: 1.7).combined(with: .opacity))
    }
}

// MARK: - Play

private struct DailyPlaySection: View {
    let viewModel: DailyGameViewModel
    let shake: CGFloat
    @Environment(Router.self) private var router
    @State private var confirmLeave = false

    var body: some View {
        VStack(spacing: 14) {
            header

            TimerBar(timeLeft: viewModel.timeLeft, totalTime: DailyGameViewModel.roundSeconds)
                .padding(.horizontal, 6)

            if let round = viewModel.round {
                ForeheadCard(portrait: round.portrait, look: round.look, label: "DAILY FACE")
                    .frame(maxWidth: 250)
                    .padding(.top, 4)
                    .modifier(ShakeEffect(amount: 3, animatableData: shake))

                AnswerGrid(
                    options: round.options,
                    correctName: round.celebrity.name,
                    selected: viewModel.selected,
                    disabled: viewModel.phase != .playing,
                    tileHeight: 58,
                    onSelect: { Haptics.tap(); viewModel.answer($0) }
                )
            } else {
                Spacer()
                ProgressView().tint(Theme.amber).controlSize(.large)
            }
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 18)
        .padding(.top, 8)
        .frame(maxWidth: 460)
        .confirmationDialog("Leave now and today's attempt is spent.", isPresented: $confirmLeave, titleVisibility: .visible) {
            Button("Leave", role: .destructive) { router.pop() }
            Button("Keep Playing", role: .cancel) {}
        }
    }

    private var header: some View {
        HStack(spacing: 10) {
            Button { confirmLeave = true } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(.white.opacity(0.7))
                    .frame(width: 36, height: 36)
                    .background(.white.opacity(0.08), in: .circle)
            }
            .frame(minWidth: 44, minHeight: 44)

            VStack(alignment: .leading, spacing: 1) {
                Text("DAILY #\(viewModel.face?.day ?? 0)")
                    .font(.system(size: 13, weight: .heavy, design: .rounded))
                    .tracking(1.5)
                    .foregroundStyle(.white)
                Text("ONE SHOT")
                    .font(.system(size: 9, weight: .heavy, design: .rounded))
                    .tracking(2)
                    .foregroundStyle(Theme.amber.opacity(0.8))
            }

            Spacer()

            Text("\(viewModel.timeLeft)")
                .font(Theme.display(36))
                .monospacedDigit()
                .foregroundStyle(viewModel.timeLeft <= 3 ? Color(hex: 0xF87171) : .white)
                .contentTransition(.numericText(countsDown: true))
                .animation(.snappy, value: viewModel.timeLeft)
                .shadow(color: viewModel.timeLeft <= 3 ? Theme.red.opacity(0.8) : .clear, radius: 12)
        }
    }
}

// MARK: - Result

private struct DailyResultSection: View {
    let viewModel: DailyGameViewModel
    @Environment(Router.self) private var router
    @State private var daily = DailyStore.shared

    private var solved: Bool { viewModel.result?.solved == true }

    var body: some View {
        ScrollView {
            VStack(spacing: 18) {
                verdict
                reveal
                stats

                if let shareText = viewModel.shareText {
                    ShareLink(item: shareText) {
                        Label("Share", systemImage: "square.and.arrow.up")
                    }
                    .buttonStyle(.arcadePurple.height(52))
                    .frame(maxWidth: 300)
                    .padding(.top, 2)
                }

                reminderRow
                nextFace

                HStack(spacing: 12) {
                    Button {
                        Haptics.tap()
                        router.popToRoot()
                    } label: {
                        Label("Home", systemImage: "house.fill")
                    }
                    .buttonStyle(.arcadeCoral.height(50))
                    .frame(maxWidth: .infinity)

                    Button {
                        Haptics.tap()
                        router.push(.leaderboard)
                    } label: {
                        Label("Scores", systemImage: "list.number")
                            .font(.system(size: 15, weight: .heavy, design: .rounded))
                            .foregroundStyle(.white.opacity(0.75))
                            .frame(maxWidth: .infinity)
                            .frame(height: 50)
                            .background(.white.opacity(0.06), in: .rect(cornerRadius: 16))
                            .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(.white.opacity(0.12)))
                    }
                    .buttonStyle(PressableStyle())
                }
            }
            .padding(.horizontal, 20)
            .padding(.vertical, 18)
            .frame(maxWidth: 460)
            .frame(maxWidth: .infinity)
        }
        .scrollBounceBehavior(.basedOnSize)
        .task { await DailyReminder.promptAfterFirstPlayIfNeeded() }
    }

    private var verdict: some View {
        VStack(spacing: 6) {
            Text(solved ? "NAILED IT!" : "MISSED IT!")
                .font(Theme.display(40))
                .foregroundStyle(LinearGradient(
                    colors: solved
                        ? [Color(hex: 0xFCD34D), .white, Color(hex: 0xFDE047)]
                        : [Color(hex: 0xFDA4AF), Color(hex: 0xFB7185)],
                    startPoint: .top, endPoint: .bottom
                ))
                .shadow(color: solved ? Theme.amber.opacity(0.6) : Theme.coral.opacity(0.6), radius: 22)
            Text(solved ? "You named today's face." : "The face is revealed below.")
                .font(.system(size: 15, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.6))
        }
    }

    private var reveal: some View {
        VStack(spacing: 12) {
            if let image = viewModel.round?.portrait?.image {
                Image(uiImage: image)
                    .resizable()
                    .aspectRatio(contentMode: .fill)
                    .frame(width: 170, height: 170)
                    .clipShape(.rect(cornerRadius: 24, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 24, style: .continuous).strokeBorder(.white.opacity(0.15)))
                    .shadow(color: .black.opacity(0.5), radius: 16, y: 8)
            }
            if let name = viewModel.face?.name {
                Text(name)
                    .font(Theme.display(26))
                    .foregroundStyle(.white)
                    .shadow(color: Theme.purple.opacity(0.6), radius: 14)
            }
        }
    }

    @ViewBuilder
    private var stats: some View {
        if let result = viewModel.result {
            HStack(spacing: 10) {
                StatPill(text: "\(result.score) pts", icon: "trophy.fill", tint: Theme.amber)
                if result.solved {
                    StatPill(text: DailyGameViewModel.reactionText(result.reactionSeconds), icon: "bolt.fill", tint: Theme.emerald)
                }
            }
        }
    }

    private var reminderRow: some View {
        Button {
            Haptics.tap()
            Task { await DailyReminder.setEnabled(!daily.remindersEnabled) }
        } label: {
            HStack(spacing: 12) {
                Image(systemName: daily.remindersEnabled ? "bell.fill" : "bell.slash.fill")
                    .font(.system(size: 16, weight: .bold))
                    .foregroundStyle(Theme.amber)
                    .frame(width: 24)
                VStack(alignment: .leading, spacing: 2) {
                    Text("Daily reminder")
                        .font(.system(size: 14, weight: .heavy, design: .rounded))
                        .foregroundStyle(.white)
                    Text(daily.remindersEnabled ? "On — 9:00 AM every day" : "Off — miss days quietly")
                        .font(.system(size: 12, weight: .medium, design: .rounded))
                        .foregroundStyle(.white.opacity(0.5))
                }
                Spacer()
                Text(daily.remindersEnabled ? "ON" : "OFF")
                    .font(.system(size: 11, weight: .heavy, design: .rounded))
                    .tracking(1)
                    .foregroundStyle(daily.remindersEnabled ? Theme.emerald : .white.opacity(0.4))
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 12)
            .background(.white.opacity(0.05), in: .rect(cornerRadius: 16))
            .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(.white.opacity(0.1)))
        }
        .buttonStyle(PressableStyle())
    }

    private var nextFace: some View {
        TimelineView(.everyMinute) { context in
            Text("Next face in \(DailyGameViewModel.nextFaceCountdownText(at: context.date))")
                .font(.system(size: 12, weight: .heavy, design: .rounded))
                .tracking(1)
                .textCase(.uppercase)
                .foregroundStyle(.white.opacity(0.45))
        }
    }
}
