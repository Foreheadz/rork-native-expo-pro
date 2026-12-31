import SwiftUI

/// Leaderboard tab: the worldwide Daily board, the worldwide Streaks board, and the local scores.
struct LeaderboardView: View {
    enum Section: Hashable { case daily, streaks, solo, mine }

    @Environment(ScoreStore.self) private var store
    @State private var daily = DailyChallengeService.shared
    @State private var world = WorldBoardService.shared
    @State private var section: Section = .daily
    @State private var filter: GameMode?

    @State private var viewedDaily: Int = DailyChallengeService.shared.dailyNumber
    @State private var dailyBoard: WorldDailyBoard?
    @State private var streakBoard: WorldStreakBoard?
    @State private var soloMode: GameMode = .infinite
    @State private var soloBoard: WorldSoloBoard?
    @State private var loading = false
    @State private var loadFailed = false
    @State private var renaming = false
    @State private var nameDraft = ""

    var body: some View {
        ZStack {
            GameBackground()
            ScrollView {
                VStack(spacing: 16) {
                    Text("LEADERBOARD")
                        .font(Theme.display(36))
                        .tracking(2)
                        .foregroundStyle(Theme.titleGradient)
                        .shadow(color: Theme.purple.opacity(0.8), radius: 20)

                    sectionPicker

                    Text(section == .mine ? "Your own history, saved on this phone."
                         : section == .solo ? "All-time best per player, worldwide."
                         : "Head to Head scores stay on this phone.")
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.55))
                        .multilineTextAlignment(.center)

                    switch section {
                    case .daily: dailySection
                    case .streaks: streakSection
                    case .solo: soloSection
                    case .mine: localSection
                    }
                }
                .padding(.horizontal, 18)
                .padding(.bottom, 30)
                .frame(maxWidth: 480)
                .frame(maxWidth: .infinity)
            }
            .refreshable { await load() }
        }
        .safeAreaInset(edge: .bottom) { pinnedRow }
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
        .task(id: "\(section)-\(viewedDaily)-\(soloMode.rawValue)") { await load() }
        .onAppear {
            daily.revalidate()
            if viewedDaily > daily.dailyNumber { viewedDaily = daily.dailyNumber }
        }
        .alert("Your name on the board", isPresented: $renaming) {
            TextField("Name", text: $nameDraft)
                .textInputAutocapitalization(.words)
            Button("Save") {
                let name = String(nameDraft.trimmingCharacters(in: .whitespacesAndNewlines).prefix(20))
                store.playerName = name
                Task {
                    await world.rename(name)
                    await load()
                }
            }
            Button("Cancel", role: .cancel) {}
        } message: {
            Text("Everyone sees this next to your scores. Keep it friendly.")
        }
    }

    // MARK: Sections

    private var sectionPicker: some View {
        HStack(spacing: 6) {
            segment("Daily", .daily)
            segment("Streaks", .streaks)
            segment("Solo", .solo)
            segment("My scores", .mine)
        }
        .padding(4)
        .background(.white.opacity(0.06), in: .capsule)
        .overlay(Capsule().strokeBorder(.white.opacity(0.08)))
    }

    private func segment(_ title: String, _ value: Section) -> some View {
        let selected = section == value
        return Button {
            Haptics.tap()
            withAnimation(.snappy) { section = value }
        } label: {
            Text(title)
                .font(.system(size: 14, weight: .heavy, design: .rounded))
                .lineLimit(1)
                .minimumScaleFactor(0.8)
                .foregroundStyle(selected ? .white : .white.opacity(0.55))
                .frame(maxWidth: .infinity)
                .padding(.vertical, 10)
                .background(selected ? Theme.purple.opacity(0.55) : .clear, in: .capsule)
                .overlay(Capsule().strokeBorder(selected ? Theme.purple : .clear))
        }
        .buttonStyle(PressableStyle())
    }

    @ViewBuilder
    private var dailySection: some View {
        HStack {
            dayArrow("chevron.left", enabled: viewedDaily > 1) { viewedDaily -= 1 }
            Spacer()
            VStack(spacing: 2) {
                Text(viewedDaily == daily.dailyNumber ? "TODAY" : "DAILY #\(viewedDaily)")
                    .font(.system(size: 12, weight: .black, design: .rounded))
                    .tracking(3)
                    .foregroundStyle(Theme.amber)
                if let board = dailyBoard, board.daily == viewedDaily {
                    Text("\(board.total.formatted()) players worldwide · \(board.solvedPercent)% got it")
                        .font(.system(size: 13, weight: .semibold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.6))
                        .contentTransition(.numericText())
                }
            }
            Spacer()
            dayArrow("chevron.right", enabled: viewedDaily < daily.dailyNumber) { viewedDaily += 1 }
        }

        if let board = dailyBoard, board.daily == viewedDaily {
            if board.top.isEmpty {
                emptyState(
                    icon: "globe.americas",
                    title: "No one has solved it yet",
                    subtitle: viewedDaily == daily.dailyNumber && !daily.hasPlayedToday
                        ? "Play today's Daily to take the top spot."
                        : "Check back as more players finish."
                )
            } else {
                LazyVStack(spacing: 8) {
                    ForEach(board.top) { entry in
                        worldRow(rank: entry.rank, country: entry.country, name: entry.name,
                                 detail: "\(String(format: "%.1f", entry.seconds))s",
                                 value: "\(entry.points)", me: entry.me)
                    }
                }
            }
        } else {
            statusView
        }
    }

    @ViewBuilder
    private var streakSection: some View {
        Text("Most Dailies solved in a row, worldwide")
            .font(.system(size: 13, weight: .semibold, design: .rounded))
            .foregroundStyle(.white.opacity(0.6))
        if let board = streakBoard {
            if board.top.isEmpty {
                emptyState(icon: "flame", title: "No streaks yet", subtitle: "Solve the Daily two days running to start one.")
            } else {
                LazyVStack(spacing: 8) {
                    ForEach(board.top) { entry in
                        worldRow(rank: entry.rank, country: entry.country, name: entry.name,
                                 detail: "Best \(entry.best)",
                                 value: "🔥 \(entry.streak)", me: entry.me)
                    }
                }
            }
        } else {
            statusView
        }
    }

    @ViewBuilder
    private var soloSection: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                ForEach(GameMode.allCases) { mode in
                    soloChip(mode)
                }
            }
        }
        .scrollIndicators(.hidden)
        .contentMargins(.horizontal, 2)

        if let board = soloBoard, board.mode == soloMode.rawValue {
            if board.top.isEmpty {
                emptyState(icon: "globe.americas", title: "No scores yet", subtitle: "Play \(soloMode.label) to take the top spot.")
            } else {
                LazyVStack(spacing: 8) {
                    ForEach(board.top) { entry in
                        worldRow(rank: entry.rank, country: entry.country, name: entry.name,
                                 detail: "\(entry.correct) correct", value: "\(entry.score)", me: entry.me)
                    }
                }
            }
        } else {
            statusView
        }
    }

    private func soloChip(_ mode: GameMode) -> some View {
        let selected = soloMode == mode
        return Button {
            Haptics.tap()
            withAnimation(.snappy) { soloMode = mode }
        } label: {
            Text("\(mode.emoji) \(mode.label)")
                .font(.system(size: 13, weight: .heavy, design: .rounded))
                .foregroundStyle(selected ? .white : .white.opacity(0.6))
                .padding(.horizontal, 14).padding(.vertical, 9)
                .background(selected ? Theme.purple.opacity(0.5) : .white.opacity(0.08), in: .capsule)
                .overlay(Capsule().strokeBorder(selected ? Theme.purple : .clear))
        }
        .buttonStyle(PressableStyle())
    }

    @ViewBuilder
    private var statusView: some View {
        if loadFailed {
            VStack(spacing: 12) {
                emptyState(icon: "wifi.slash", title: "Couldn't load the board", subtitle: "Check your connection and try again.")
                Button("Try again") { Task { await load() } }
                    .buttonStyle(.arcadePurple)
                    .frame(maxWidth: 180)
            }
        } else {
            ProgressView()
                .tint(.white)
                .padding(.top, 50)
        }
    }

    /// Your own row, pinned above the tab bar when it isn't in view.
    @ViewBuilder
    private var pinnedRow: some View {
        if section == .daily, let board = dailyBoard, board.daily == viewedDaily, let me = board.me {
            meBar(rank: me.correct ? me.rank : nil, country: me.country, name: me.name,
                  value: me.correct ? "\(me.points)" : "Missed",
                  detail: me.correct ? "\(String(format: "%.1f", me.seconds))s" + (board.percentBeaten.map { " · beat \($0)%" } ?? "") : "Better luck tomorrow")
        } else if section == .streaks, let me = streakBoard?.me {
            meBar(rank: me.rank > 0 ? me.rank : nil, country: me.country, name: me.name,
                  value: "🔥 \(me.streak)", detail: "Best \(me.best)")
        } else if section == .solo, let board = soloBoard, board.mode == soloMode.rawValue, let me = board.me {
            meBar(rank: me.rank, country: me.country, name: me.name, value: "\(me.score)", detail: "\(me.correct) correct")
        } else if section == .solo ? world.pendingSolo[soloMode.rawValue] != nil : (section != .mine && world.isPending(viewedDaily)) {
            Text("Your score will appear once you're back online")
                .font(.system(size: 13, weight: .bold, design: .rounded))
                .foregroundStyle(.white.opacity(0.7))
                .frame(maxWidth: .infinity)
                .padding(.vertical, 12)
                .background(.ultraThinMaterial)
        }
    }

    private func meBar(rank: Int?, country: String?, name: String, value: String, detail: String) -> some View {
        HStack(spacing: 12) {
            Text(rank.map { "#\($0.formatted())" } ?? "—")
                .font(.system(size: 15, weight: .black, design: .rounded))
                .foregroundStyle(.white)
                .monospacedDigit()
                .frame(minWidth: 44)
            Text(CountryFlag.emoji(country)).font(.system(size: 20))
            VStack(alignment: .leading, spacing: 1) {
                Button {
                    nameDraft = store.playerName
                    renaming = true
                } label: {
                    HStack(spacing: 4) {
                        Text("You (\(name))")
                            .lineLimit(1)
                        Image(systemName: "pencil").font(.system(size: 11, weight: .bold))
                    }
                    .font(.system(size: 15, weight: .heavy, design: .rounded))
                    .foregroundStyle(.white)
                }
                Text(detail)
                    .font(.system(size: 11, weight: .semibold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.65))
                    .lineLimit(1)
            }
            Spacer()
            Text(value)
                .font(.system(size: 19, weight: .black, design: .rounded))
                .foregroundStyle(Theme.amber)
                .monospacedDigit()
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(
            LinearGradient(colors: [Theme.purple.opacity(0.85), Theme.indigo.opacity(0.85)], startPoint: .leading, endPoint: .trailing),
            in: .rect(cornerRadius: 18)
        )
        .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(.white.opacity(0.2)))
        .shadow(color: Theme.purple.opacity(0.5), radius: 16)
        .padding(.horizontal, 18)
        .padding(.bottom, 8)
        .frame(maxWidth: 480)
        .frame(maxWidth: .infinity)
    }

    private func dayArrow(_ icon: String, enabled: Bool, action: @escaping () -> Void) -> some View {
        Button {
            Haptics.tap()
            action()
        } label: {
            Image(systemName: icon)
                .font(.system(size: 15, weight: .black))
                .foregroundStyle(.white.opacity(enabled ? 0.85 : 0.2))
                .frame(width: 40, height: 40)
                .background(.white.opacity(enabled ? 0.08 : 0.03), in: .circle)
        }
        .buttonStyle(PressableStyle())
        .disabled(!enabled)
    }

    private func worldRow(rank: Int, country: String?, name: String, detail: String, value: String, me: Bool) -> some View {
        let medal: String? = rank == 1 ? "🥇" : rank == 2 ? "🥈" : rank == 3 ? "🥉" : nil
        return HStack(spacing: 12) {
            Group {
                if let medal { Text(medal).font(.system(size: 24)) }
                else {
                    Text("\(rank)")
                        .font(.system(size: 16, weight: .black, design: .rounded))
                        .foregroundStyle(.white.opacity(0.5))
                        .monospacedDigit()
                }
            }
            .frame(width: 34)
            Text(CountryFlag.emoji(country)).font(.system(size: 20))
            VStack(alignment: .leading, spacing: 1) {
                Text(me ? "\(name) (you)" : name)
                    .font(.system(size: 16, weight: .heavy, design: .rounded))
                    .foregroundStyle(.white)
                    .lineLimit(1)
                Text(detail)
                    .font(.system(size: 11, weight: .semibold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.45))
            }
            Spacer()
            Text(value)
                .font(.system(size: 20, weight: .black, design: .rounded))
                .foregroundStyle(rank <= 3 ? Theme.amber : .white)
                .monospacedDigit()
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 11)
        .background(me ? Theme.purple.opacity(0.3) : .white.opacity(rank <= 3 ? 0.08 : 0.04), in: .rect(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(me ? Theme.purple : rank <= 3 ? Theme.amber.opacity(0.25) : .white.opacity(0.06)))
    }

    private func emptyState(icon: String, title: String, subtitle: String) -> some View {
        VStack(spacing: 10) {
            Image(systemName: icon)
                .font(.system(size: 44))
                .foregroundStyle(.white.opacity(0.25))
            Text(title)
                .font(.system(size: 17, weight: .bold, design: .rounded))
                .foregroundStyle(.white.opacity(0.6))
            Text(subtitle)
                .font(.system(size: 14, weight: .medium, design: .rounded))
                .foregroundStyle(.white.opacity(0.4))
                .multilineTextAlignment(.center)
        }
        .padding(.top, 40)
    }

    // MARK: Loading

    private func load() async {
        guard section != .mine else { return }
        await world.flush()
        loadFailed = false
        do {
            switch section {
            case .daily:
                let target = viewedDaily
                let board = try await world.loadDaily(target)
                if target == viewedDaily { withAnimation(.snappy) { dailyBoard = board } }
            case .streaks:
                let board = try await world.loadStreaks()
                withAnimation(.snappy) { streakBoard = board }
            case .solo:
                let board = try await world.loadSolo(soloMode)
                if board.mode == soloMode.rawValue { withAnimation(.snappy) { soloBoard = board } }
            case .mine:
                break
            }
        } catch {
            if !(error is CancellationError) { loadFailed = true }
        }
    }

    // MARK: My scores (local, unchanged)

    @ViewBuilder
    private var localSection: some View {
        let entries = store.top(for: filter)
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                chip(title: "All", mode: nil)
                ForEach(GameMode.allCases) { mode in
                    chip(title: "\(mode.emoji) \(mode.label)", mode: mode)
                }
            }
        }
        .scrollIndicators(.hidden)
        .contentMargins(.horizontal, 2)

        if entries.isEmpty {
            emptyState(icon: "trophy", title: "No scores yet", subtitle: "Play a round to claim the top spot.")
        } else {
            VStack(spacing: 10) {
                ForEach(Array(entries.enumerated()), id: \.element.id) { index, entry in
                    row(rank: index + 1, entry: entry)
                }
            }
        }

        if !daily.history.isEmpty {
            VStack(alignment: .leading, spacing: 10) {
                Text("DAILY HISTORY")
                    .font(.system(size: 12, weight: .bold, design: .rounded))
                    .tracking(3)
                    .foregroundStyle(.white.opacity(0.5))
                ForEach(daily.history.reversed()) { result in
                    dailyRow(result)
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(.top, 8)
        }
    }

    private func chip(title: String, mode: GameMode?) -> some View {
        let selected = filter == mode
        return Button {
            Haptics.tap()
            withAnimation(.snappy) { filter = mode }
        } label: {
            Text(title)
                .font(.system(size: 13, weight: .heavy, design: .rounded))
                .foregroundStyle(selected ? .white : .white.opacity(0.6))
                .padding(.horizontal, 14).padding(.vertical, 9)
                .background(selected ? Theme.purple.opacity(0.5) : .white.opacity(0.08), in: .capsule)
                .overlay(Capsule().strokeBorder(selected ? Theme.purple : .clear))
        }
        .buttonStyle(PressableStyle())
    }

    /// One past Daily attempt in the history section.
    private func dailyRow(_ result: DailyResult) -> some View {
        HStack(spacing: 14) {
            Text(result.correct ? "✅" : "❌")
                .font(.system(size: 22))
                .frame(width: 34)
            VStack(alignment: .leading, spacing: 2) {
                Text("Daily #\(result.number) · \(result.celebrityName)")
                    .font(.system(size: 16, weight: .heavy, design: .rounded))
                    .foregroundStyle(.white)
                    .lineLimit(1)
                Text(result.correct
                     ? "Got it in \(String(format: "%.1f", result.seconds))s · \(result.date.formatted(date: .abbreviated, time: .omitted))"
                     : "Missed · \(result.date.formatted(date: .abbreviated, time: .omitted))")
                    .font(.system(size: 11, weight: .medium, design: .rounded))
                    .foregroundStyle(.white.opacity(0.45))
                    .lineLimit(1)
            }
            Spacer()
            Text("\(result.points)")
                .font(.system(size: 20, weight: .black, design: .rounded))
                .foregroundStyle(result.correct ? Theme.amber : .white.opacity(0.4))
                .monospacedDigit()
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(.white.opacity(0.04), in: .rect(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(.white.opacity(0.06)))
    }

    private func row(rank: Int, entry: ScoreEntry) -> some View {
        let medal: String? = rank == 1 ? "🥇" : rank == 2 ? "🥈" : rank == 3 ? "🥉" : nil
        return HStack(spacing: 14) {
            Group {
                if let medal { Text(medal).font(.system(size: 24)) }
                else {
                    Text("\(rank)")
                        .font(.system(size: 16, weight: .black, design: .rounded))
                        .foregroundStyle(.white.opacity(0.5))
                }
            }
            .frame(width: 34)

            VStack(alignment: .leading, spacing: 2) {
                Text(entry.playerName)
                    .font(.system(size: 16, weight: .heavy, design: .rounded))
                    .foregroundStyle(.white)
                    .lineLimit(1)
                Text("\(entry.mode.emoji) \(entry.mode.label) · \(entry.correct) correct · \(entry.date.formatted(.relative(presentation: .named)))")
                    .font(.system(size: 11, weight: .medium, design: .rounded))
                    .foregroundStyle(.white.opacity(0.45))
                    .lineLimit(1)
            }
            Spacer()
            Text("\(entry.score)")
                .font(.system(size: 20, weight: .black, design: .rounded))
                .foregroundStyle(rank <= 3 ? Theme.amber : .white)
                .monospacedDigit()
        }
        .padding(.horizontal, 14).padding(.vertical, 12)
        .background(.white.opacity(rank <= 3 ? 0.08 : 0.04), in: .rect(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(rank <= 3 ? Theme.amber.opacity(0.25) : .white.opacity(0.06)))
    }
}
