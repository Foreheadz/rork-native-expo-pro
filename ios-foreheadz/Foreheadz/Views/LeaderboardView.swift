import SwiftUI

struct LeaderboardView: View {
    private enum BoardFilter: Hashable {
        case all, daily, mode(GameMode)
    }

    @Environment(ScoreStore.self) private var store
    @State private var daily = DailyStore.shared
    @State private var filter: BoardFilter = .all

    var body: some View {
        ZStack {
            GameBackground()
            ScrollView {
                VStack(spacing: 18) {
                    Text("LEADERBOARD")
                        .font(Theme.display(36))
                        .tracking(2)
                        .foregroundStyle(Theme.titleGradient)
                        .shadow(color: Theme.purple.opacity(0.8), radius: 20)

                    ScrollView(.horizontal) {
                        HStack(spacing: 8) {
                            chip(title: "All", chipFilter: .all)
                            chip(title: "Daily", chipFilter: .daily, tint: Theme.amber)
                            ForEach(GameMode.allCases) { mode in
                                chip(title: "\(mode.emoji) \(mode.label)", chipFilter: .mode(mode))
                            }
                        }
                    }
                    .scrollIndicators(.hidden)
                    .contentMargins(.horizontal, 2)

                    if filter == .daily {
                        dailySection
                    } else {
                        scoreSection
                    }
                }
                .padding(.horizontal, 18)
                .padding(.bottom, 30)
                .frame(maxWidth: 480)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
    }

    // MARK: Score boards (solo modes)

    @ViewBuilder
    private var scoreSection: some View {
        let mode: GameMode? = if case let .mode(value) = filter { value } else { nil }
        let entries = store.top(for: mode)
        if entries.isEmpty {
            VStack(spacing: 10) {
                Image(systemName: "trophy")
                    .font(.system(size: 44))
                    .foregroundStyle(.white.opacity(0.25))
                Text("No scores yet")
                    .font(.system(size: 17, weight: .bold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.6))
                Text("Play a round to claim the top spot.")
                    .font(.system(size: 14, weight: .medium, design: .rounded))
                    .foregroundStyle(.white.opacity(0.4))
            }
            .padding(.top, 60)
        } else {
            VStack(spacing: 10) {
                ForEach(Array(entries.enumerated()), id: \.element.id) { index, entry in
                    row(rank: index + 1, entry: entry)
                }
            }
        }
    }

    // MARK: Daily history

    @ViewBuilder
    private var dailySection: some View {
        if daily.history.isEmpty {
            VStack(spacing: 10) {
                Image(systemName: "sparkles")
                    .font(.system(size: 44))
                    .foregroundStyle(Theme.amber.opacity(0.4))
                Text("No dailies yet")
                    .font(.system(size: 17, weight: .bold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.6))
                Text("Today's face is waiting — 7 seconds, one shot.")
                    .font(.system(size: 14, weight: .medium, design: .rounded))
                    .foregroundStyle(.white.opacity(0.4))
            }
            .padding(.top, 60)
        } else {
            VStack(spacing: 10) {
                ForEach(daily.history) { record in
                    dailyRow(record)
                }
            }
        }
    }

    private func dailyRow(_ record: DailyRecord) -> some View {
        HStack(spacing: 14) {
            Image(systemName: record.solved ? "checkmark.circle.fill" : "xmark.circle.fill")
                .font(.system(size: 24))
                .foregroundStyle(record.solved ? Theme.emerald : Theme.red)
                .frame(width: 34)

            VStack(alignment: .leading, spacing: 2) {
                Text("Daily #\(record.day) · \(record.faceName)")
                    .font(.system(size: 16, weight: .heavy, design: .rounded))
                    .foregroundStyle(.white)
                    .lineLimit(1)
                Text(subtitle(for: record))
                    .font(.system(size: 11, weight: .medium, design: .rounded))
                    .foregroundStyle(.white.opacity(0.45))
                    .lineLimit(1)
            }
            Spacer()
            Text("\(record.score)")
                .font(.system(size: 20, weight: .black, design: .rounded))
                .foregroundStyle(record.score > 0 ? Theme.amber : .white.opacity(0.6))
                .monospacedDigit()
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(.white.opacity(record.solved ? 0.06 : 0.04), in: .rect(cornerRadius: 16))
        .overlay(
            RoundedRectangle(cornerRadius: 16)
                .strokeBorder(record.solved ? Theme.amber.opacity(0.2) : .white.opacity(0.06))
        )
    }

    private func subtitle(for record: DailyRecord) -> String {
        var parts = [record.playedAt.formatted(date: .abbreviated, time: .omitted)]
        if record.solved {
            parts.append("in \(DailyGameViewModel.reactionText(record.reactionSeconds))")
        }
        return parts.joined(separator: " · ")
    }

    // MARK: Shared

    private func chip(title: String, chipFilter: BoardFilter, tint: Color = Theme.purple) -> some View {
        let selected = filter == chipFilter
        return Button {
            Haptics.tap()
            withAnimation(.snappy) { filter = chipFilter }
        } label: {
            Text(title)
                .font(.system(size: 13, weight: .heavy, design: .rounded))
                .foregroundStyle(selected ? .white : .white.opacity(0.6))
                .padding(.horizontal, 14)
                .padding(.vertical, 9)
                .background(selected ? tint.opacity(0.5) : .white.opacity(0.08), in: .capsule)
                .overlay(Capsule().strokeBorder(selected ? tint : .clear))
        }
        .buttonStyle(PressableStyle())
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
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(.white.opacity(rank <= 3 ? 0.08 : 0.04), in: .rect(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(rank <= 3 ? Theme.amber.opacity(0.25) : .white.opacity(0.06)))
    }
}
