import SwiftUI

struct LeaderboardView: View {
    @Environment(ScoreStore.self) private var store
    @State private var daily = DailyChallengeService.shared
    @State private var filter: GameMode?

    var body: some View {
        let entries = store.top(for: filter)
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
                            chip(title: "All", mode: nil)
                            ForEach(GameMode.allCases) { mode in
                                chip(title: "\(mode.emoji) \(mode.label)", mode: mode)
                            }
                        }
                    }
                    .scrollIndicators(.hidden)
                    .contentMargins(.horizontal, 2)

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
                .padding(.horizontal, 18)
                .padding(.bottom, 30)
                .frame(maxWidth: 480)
                .frame(maxWidth: .infinity)
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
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
