import SwiftUI

/// The one gold element on Home: today's Daily Challenge.
/// Portrait shows a full card; the compact variant sits in the sideways (TV) footer.
struct DailyChallengeButton: View {
    @Environment(Router.self) private var router
    @State private var service = DailyChallengeService.shared
    var height: CGFloat
    var scale: CGFloat = 1
    var compact: Bool = false

    @State private var shine: Bool = false

    var body: some View {
        if compact {
            chip
        } else {
            card
        }
    }

    private func open() {
        Haptics.thump()
        router.push(service.hasPlayedToday ? .dailyResult : .dailyGame)
    }

    private var goldGradient: LinearGradient {
        LinearGradient(colors: [Color(hex: 0xFBBF24), Color(hex: 0xD97706)], startPoint: .top, endPoint: .bottom)
    }

    // MARK: Portrait card

    private var card: some View {
        Button(action: open) {
            HStack(spacing: 14) {
                VStack(alignment: .leading, spacing: 5 * scale) {
                    Text("DAILY CHALLENGE")
                        .font(Theme.display(20 * scale))
                        .tracking(2)
                        .foregroundStyle(.white)
                        .shadow(color: .black.opacity(0.4), radius: 2, y: 1)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)

                    if service.hasPlayedToday, let result = service.todayResult {
                        HStack(spacing: 6) {
                            Image(systemName: result.correct ? "checkmark.circle.fill" : "xmark.circle.fill")
                            Text(result.correct
                                 ? "\(result.points) pts · Daily #\(result.number)"
                                 : "Missed it · Daily #\(result.number)")
                        }
                        .font(.system(size: 14 * scale, weight: .heavy, design: .rounded))
                        .foregroundStyle(.white.opacity(0.95))
                        .lineLimit(1)
                        .minimumScaleFactor(0.75)

                        TimelineView(.everyMinute) { _ in
                            Text("Next face in \(DailySchedule.countdownText())")
                                .font(.system(size: 12 * scale, weight: .semibold, design: .rounded))
                                .foregroundStyle(.white.opacity(0.6))
                        }
                    } else if service.hasPlayedToday {
                        TimelineView(.everyMinute) { _ in
                            Text("Today's try is used · next face in \(DailySchedule.countdownText())")
                                .font(.system(size: 13 * scale, weight: .semibold, design: .rounded))
                                .foregroundStyle(.white.opacity(0.8))
                                .lineLimit(1)
                                .minimumScaleFactor(0.75)
                        }
                    } else {
                        Text("Daily #\(service.dailyNumber) · 5 seconds · one try")
                            .font(.system(size: 14 * scale, weight: .heavy, design: .rounded))
                            .foregroundStyle(.white.opacity(0.95))
                            .lineLimit(1)
                            .minimumScaleFactor(0.75)

                        Text("Same face for everyone, everywhere")
                            .font(.system(size: 12 * scale, weight: .semibold, design: .rounded))
                            .foregroundStyle(.white.opacity(0.65))
                            .lineLimit(1)
                            .minimumScaleFactor(0.75)
                    }
                }
                Spacer(minLength: 8)
                bell
            }
            .padding(.horizontal, 18)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background {
                ZStack(alignment: .leading) {
                    goldGradient
                    if !service.hasPlayedToday {
                        GeometryReader { geo in
                            LinearGradient(colors: [.clear, .white.opacity(0.3), .clear], startPoint: .leading, endPoint: .trailing)
                                .frame(width: geo.size.width * 0.5)
                                .rotationEffect(.degrees(14))
                                .offset(x: shine ? geo.size.width * 1.4 : -geo.size.width * 0.9)
                        }
                    }
                }
            }
            .clipShape(.rect(cornerRadius: 20, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(.white.opacity(0.25)))
        }
        .buttonStyle(PressableStyle())
        .frame(height: height)
        .shadow(color: service.hasPlayedToday ? Color.black.opacity(0.3) : Theme.amber.opacity(0.55), radius: service.hasPlayedToday ? 10 : 22)
        .onAppear {
            guard !service.hasPlayedToday else { return }
            withAnimation(.easeInOut(duration: 2.8).repeatForever(autoreverses: false)) { shine = true }
        }
    }

    // MARK: Compact (sideways footer)

    private var chip: some View {
        Button(action: open) {
            HStack(spacing: 10) {
                Text("⚡")
                    .font(.system(size: 15))
                Text("DAILY CHALLENGE")
                    .font(.system(size: 13, weight: .heavy, design: .rounded))
                    .foregroundStyle(.white)
                    .shadow(color: .black.opacity(0.35), radius: 2, y: 1)
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)

                if service.hasPlayedToday, let result = service.todayResult {
                    Image(systemName: result.correct ? "checkmark.circle.fill" : "xmark.circle.fill")
                        .font(.system(size: 13, weight: .bold))
                        .foregroundStyle(.white.opacity(0.9))
                    Text(result.correct ? "\(result.points) pts" : "Missed it")
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.85))
                        .lineLimit(1)
                } else {
                    Text("Daily #\(service.dailyNumber) · 5s · one try")
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.85))
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                }

                Spacer(minLength: 4)
                bell
            }
            .padding(.horizontal, 14)
            .frame(maxWidth: .infinity)
            .frame(height: height)
            .background {
                ZStack(alignment: .leading) {
                    goldGradient.opacity(service.hasPlayedToday ? 0.45 : 1)
                    if !service.hasPlayedToday {
                        GeometryReader { geo in
                            LinearGradient(colors: [.clear, .white.opacity(0.3), .clear], startPoint: .leading, endPoint: .trailing)
                                .frame(width: geo.size.width * 0.5)
                                .rotationEffect(.degrees(14))
                                .offset(x: shine ? geo.size.width * 1.4 : -geo.size.width * 0.9)
                        }
                    }
                }
            }
            .clipShape(.capsule)
            .overlay(Capsule().strokeBorder(.white.opacity(0.25)))
        }
        .buttonStyle(PressableStyle())
        .shadow(color: service.hasPlayedToday ? .black.opacity(0.3) : Theme.amber.opacity(0.5), radius: 14)
        .onAppear {
            guard !service.hasPlayedToday else { return }
            withAnimation(.easeInOut(duration: 2.8).repeatForever(autoreverses: false)) { shine = true }
        }
    }

    // MARK: Reminder bell

    private var bell: some View {
        Button {
            Haptics.tap()
            service.toggleReminders()
        } label: {
            Image(systemName: service.remindersEnabled ? "bell.fill" : "bell.slash.fill")
                .font(.system(size: compact ? 14 : 16, weight: .bold))
                .foregroundStyle(.white.opacity(service.remindersEnabled ? 1 : 0.6))
                .frame(width: compact ? 36 : 44, height: compact ? 36 : 44)
                .background(.black.opacity(0.18), in: .circle)
                .overlay(Circle().strokeBorder(.white.opacity(0.25)))
        }
        .buttonStyle(PressableStyle())
        .accessibilityLabel(service.remindersEnabled ? "Daily reminders on" : "Daily reminders off")
    }
}
