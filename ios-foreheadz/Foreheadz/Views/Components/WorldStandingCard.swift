import SwiftUI

/// Result-screen card: "You beat 87% of players · #412 of 9,830 worldwide" plus the streak.
/// Shows a sending state, and an offline note while the score waits in the queue.
struct WorldStandingCard: View {
    let daily: Int
    @State private var board = WorldBoardService.shared
    @State private var appeared = false

    var body: some View {
        VStack(spacing: 8) {
            if let standing = board.standings[daily] {
                content(standing)
            } else if board.sending.contains(daily) {
                HStack(spacing: 10) {
                    ProgressView().tint(.white)
                    Text("Ranking you worldwide…")
                        .font(.system(size: 15, weight: .bold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.7))
                }
                .padding(.vertical, 6)
            } else {
                HStack(spacing: 8) {
                    Image(systemName: "wifi.slash")
                    Text("Ranking when you're back online")
                }
                .font(.system(size: 14, weight: .bold, design: .rounded))
                .foregroundStyle(.white.opacity(0.6))
                .padding(.vertical, 6)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.horizontal, 16)
        .padding(.vertical, 12)
        .background(
            LinearGradient(colors: [Theme.purple.opacity(0.28), Theme.indigo.opacity(0.18)], startPoint: .topLeading, endPoint: .bottomTrailing),
            in: .rect(cornerRadius: 20)
        )
        .overlay(RoundedRectangle(cornerRadius: 20).strokeBorder(Theme.purple.opacity(0.5)))
        .shadow(color: Theme.purple.opacity(0.35), radius: 18)
        .animation(.spring(response: 0.45, dampingFraction: 0.8), value: board.standings[daily])
        .task { await board.flush() }
    }

    @ViewBuilder
    private func content(_ s: WorldStanding) -> some View {
        if s.correct == true, let beaten = s.percentBeaten {
            Text(s.total <= 1 ? "First to solve it worldwide!" : "You beat \(beaten)% of players")
                .font(.system(size: 19, weight: .black, design: .rounded))
                .foregroundStyle(.white)
                .multilineTextAlignment(.center)
                .contentTransition(.numericText())
        } else {
            Text("\(s.solvedPercent)% of players got it today")
                .font(.system(size: 17, weight: .black, design: .rounded))
                .foregroundStyle(.white)
        }
        HStack(spacing: 10) {
            if s.correct == true, let rank = s.rank {
                Text("#\(rank.formatted()) of \(s.total.formatted()) worldwide")
                    .foregroundStyle(Theme.amber)
            } else {
                Text("\(s.total.formatted()) players worldwide")
                    .foregroundStyle(.white.opacity(0.6))
            }
            if s.streak > 0 {
                Text("🔥 \(s.streak)-day streak")
                    .foregroundStyle(Theme.coral)
            }
        }
        .font(.system(size: 14, weight: .heavy, design: .rounded))
        .lineLimit(1)
        .minimumScaleFactor(0.75)
    }
}
