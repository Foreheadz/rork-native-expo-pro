import SwiftUI

/// Gold Daily Challenge card for the portrait Home — the one golden element on the screen.
struct DailyHomeCard: View {
    @Environment(Router.self) private var router
    @State private var daily = DailyStore.shared

    private var hasPlayed: Bool { daily.hasPlayed(DailyRule.dayKey()) }

    var body: some View {
        Button {
            Haptics.tap()
            router.push(.daily)
        } label: {
            HStack(spacing: 14) {
                badge

                VStack(alignment: .leading, spacing: 3) {
                    Text(hasPlayed ? "Today's face is done" : "Play Today's Face")
                        .font(.system(size: 16, weight: .heavy, design: .rounded))
                        .foregroundStyle(.white)
                        .lineLimit(1)
                    Text(subtitle)
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.6))
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                }

                Spacer(minLength: 0)

                reminderBell

                Image(systemName: "chevron.right")
                    .font(.system(size: 13, weight: .black))
                    .foregroundStyle(.white.opacity(0.35))
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .background {
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .fill(LinearGradient(colors: [Color(hex: 0x2A1A05), Color(hex: 0x1A1008)], startPoint: .top, endPoint: .bottom))
            }
            .overlay { if !hasPlayed { DailyShine() } }
            .clipShape(.rect(cornerRadius: 20, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .strokeBorder(Theme.amber.opacity(hasPlayed ? 0.25 : 0.55), lineWidth: 1.5)
            )
            .shadow(color: Theme.amber.opacity(hasPlayed ? 0.12 : 0.3), radius: hasPlayed ? 10 : 24)
        }
        .buttonStyle(PressableStyle())
        .animation(.snappy, value: hasPlayed)
    }

    private var badge: some View {
        VStack(spacing: 1) {
            Text("DAILY")
                .font(.system(size: 10, weight: .black, design: .rounded))
                .tracking(1.5)
            Text("#\(DailyRule.dayNumber())")
                .font(.system(size: 15, weight: .black, design: .rounded))
                .monospacedDigit()
        }
        .foregroundStyle(Color(hex: 0x2A1A05))
        .padding(.horizontal, 12)
        .padding(.vertical, 8)
        .background(
            LinearGradient(colors: [Color(hex: 0xFCD34D), Theme.amber], startPoint: .top, endPoint: .bottom),
            in: .rect(cornerRadius: 12)
        )
    }

    private var subtitle: String {
        let dayKey = DailyRule.dayKey()
        if hasPlayed {
            if let record = daily.record(for: dayKey) {
                return record.solved
                    ? "Solved · \(record.score) pts · next in \(DailyGameViewModel.nextFaceCountdownText())"
                    : "Missed · it was \(record.faceName)"
            }
            return "Come back tomorrow for a new face"
        }
        return "One face · 7 seconds · same for everyone"
    }

    private var reminderBell: some View {
        Button {
            Haptics.tap()
            Task { await DailyReminder.setEnabled(!daily.remindersEnabled) }
        } label: {
            Image(systemName: daily.remindersEnabled ? "bell.fill" : "bell.slash.fill")
                .font(.system(size: 15, weight: .bold))
                .foregroundStyle(daily.remindersEnabled ? Theme.amber : .white.opacity(0.45))
                .frame(width: 36, height: 36)
                .background(.white.opacity(0.07), in: .circle)
        }
        .buttonStyle(PressableStyle())
    }
}

/// Compact gold pill for the sideways (TV) Home stats row.
struct DailyWideChip: View {
    @Environment(Router.self) private var router
    let compact: Bool

    var body: some View {
        let played = DailyStore.shared.hasPlayed(DailyRule.dayKey())
        Button {
            Haptics.tap()
            router.push(.daily)
        } label: {
            HStack(spacing: 6) {
                Image(systemName: played ? "checkmark.seal.fill" : "sparkles")
                    .font(.system(size: 12, weight: .bold))
                Text(compact ? (played ? "Daily ✓" : "Daily") : (played ? "Daily done" : "Daily face"))
                    .font(.system(size: 13, weight: .heavy, design: .rounded))
                    .lineLimit(1)
            }
            .foregroundStyle(Theme.amber)
            .padding(.horizontal, 12)
            .padding(.vertical, 7)
            .background(Theme.amber.opacity(0.12), in: .capsule)
            .overlay(Capsule().strokeBorder(Theme.amber.opacity(0.4)))
        }
        .buttonStyle(PressableStyle())
    }
}

/// Slow diagonal shine sweep for unplayed gold surfaces.
struct DailyShine: View {
    @State private var swept = false

    var body: some View {
        GeometryReader { geo in
            LinearGradient(colors: [.clear, .white.opacity(0.13), .clear], startPoint: .topLeading, endPoint: .bottomTrailing)
                .frame(width: geo.size.width * 0.6)
                .offset(x: swept ? geo.size.width : -geo.size.width * 0.7)
                .onAppear {
                    withAnimation(.easeInOut(duration: 2.6).repeatForever(autoreverses: false)) { swept = true }
                }
        }
        .allowsHitTesting(false)
    }
}
