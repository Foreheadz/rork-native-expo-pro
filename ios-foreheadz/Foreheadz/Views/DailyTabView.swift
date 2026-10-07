import SwiftUI

/// The Daily tab: today's one-gold-element ritual with your stats and the countdown to the next face.
struct DailyTabView: View {
    @Environment(Router.self) private var router
    @Environment(ScoreStore.self) private var store
    @State private var purchases = StoreService.shared
    @State private var service = DailyChallengeService.shared
    @State private var appeared: Bool = false

    var body: some View {
        ZStack {
            GameBackground()
            VStack(spacing: 0) {
                FloatingLogo(size: 88)
                    .frame(height: 118)

                Text("DAILY CHALLENGE")
                    .font(Theme.display(24))
                    .tracking(4)
                    .foregroundStyle(Theme.titleGradient)
                    .shadow(color: Color(hex: 0xC084FA).opacity(0.9), radius: 22)
                    .padding(.top, 8)

                DailyChallengeButton(height: 96, scale: 1.05)
                    .padding(.top, 36)

                HStack(spacing: 10) {
                    if store.highScore > 0 {
                        StatPill(text: "Best: \(store.highScore) pts", icon: "trophy.fill", tint: Theme.amber)
                    }
                    StatPill(
                        text: "\(purchases.unlockedCount) / \(purchases.rosterCount) Foreheadz",
                        icon: "person.2.fill",
                        tint: Theme.emerald
                    )
                }
                .padding(.top, 18)

                TimelineView(.everyMinute) { _ in
                    Text(service.hasPlayedToday
                         ? "Next face in \(DailySchedule.countdownText())"
                         : "A new forehead every day at 12:00 PM")
                        .font(.system(size: 13, weight: .semibold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.5))
                }
                .padding(.top, 18)

                Spacer(minLength: 0)
            }
            .padding(.horizontal, 24)
            .padding(.top, 8)
            .frame(maxWidth: 480)
            .opacity(appeared ? 1 : 0)
            .scaleEffect(appeared ? 1 : 0.96)
        }
        .toolbar(.hidden, for: .navigationBar)
        .onAppear {
            service.revalidate()
            withAnimation(.spring(response: 0.6, dampingFraction: 0.75).delay(0.15)) { appeared = true }
        }
        // Flips the button to a fresh face exactly at the next local noon.
        .task {
            while !Task.isCancelled {
                let seconds = DailySchedule.nextNoon().timeIntervalSinceNow + 1
                try? await Task.sleep(for: .seconds(max(1, seconds)))
                service.revalidate()
            }
        }
    }
}
