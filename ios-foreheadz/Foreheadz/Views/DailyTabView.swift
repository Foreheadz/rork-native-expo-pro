import SwiftUI

/// The Daily tab: logo and title at Single Player size and height, the gold button right below.
struct DailyTabView: View {
    @State private var service = DailyChallengeService.shared
    @State private var appeared: Bool = false

    var body: some View {
        GeometryReader { geo in
            ZStack {
                GameBackground()
                ScrollView {
                    VStack(spacing: 24) {
                        VStack(spacing: 12) {
                            FloatingLogo(size: LogoScale.size(forHeight: geo.size.height))
                            Text("DAILY CHALLENGE")
                                .font(Theme.display(36))
                                .tracking(3)
                                .foregroundStyle(Theme.titleGradient)
                                .shadow(color: Color(hex: 0xC084FA).opacity(0.9), radius: 22)
                                .lineLimit(1)
                                .minimumScaleFactor(0.7)
                        }
                        .padding(.top, 8)

                        DailyChallengeButton(height: 96, scale: 1.05)

                        TimelineView(.everyMinute) { _ in
                            Text(service.hasPlayedToday
                                 ? "Next face in \(DailySchedule.countdownText())"
                                 : "A new forehead every day at 12:00 PM")
                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                                .foregroundStyle(.white.opacity(0.5))
                        }
                    }
                    .padding(.horizontal, 22)
                    .padding(.bottom, 30)
                    .frame(maxWidth: 460)
                    .frame(maxWidth: .infinity)
                    .opacity(appeared ? 1 : 0)
                    .scaleEffect(appeared ? 1 : 0.96)
                }
            }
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
