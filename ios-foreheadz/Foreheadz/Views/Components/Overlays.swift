import SwiftUI

/// CORRECT! / WRONG! / TIME'S UP! overlay revealing the full face.
struct AnswerFlashView: View {
    let flash: AnswerFlash

    @State private var appeared: Bool = false

    private var isCorrect: Bool { flash.kind == .correct }
    private var tint: Color { isCorrect ? Theme.emerald : Theme.red }
    private var title: String {
        switch flash.kind {
        case .correct: "CORRECT!"
        case .wrong: "WRONG!"
        case .timeout: "TIME'S UP!"
        }
    }

    var body: some View {
        ZStack {
            RadialGradient(colors: [tint.opacity(0.45), (isCorrect ? Color(hex: 0x001E0A) : Color(hex: 0x1E0000)).opacity(0.88)],
                           center: .center, startRadius: 20, endRadius: 420)
                .ignoresSafeArea()

            VStack(spacing: 16) {
                ZStack(alignment: .bottomTrailing) {
                    Group {
                        if let image = flash.image {
                            Color.clear
                                .overlay {
                                    Image(uiImage: image).resizable().aspectRatio(contentMode: .fill).allowsHitTesting(false)
                                }
                        } else {
                            tint.opacity(0.3)
                        }
                    }
                    .frame(width: 150, height: 150)
                    .clipShape(.circle)
                    .overlay(Circle().strokeBorder(tint, lineWidth: 4))
                    .shadow(color: tint.opacity(0.7), radius: 30)

                    Image(systemName: isCorrect ? "checkmark" : "xmark")
                        .font(.system(size: 22, weight: .black))
                        .foregroundStyle(.white)
                        .frame(width: 46, height: 46)
                        .background(LinearGradient(colors: isCorrect ? [Theme.emerald, Color(hex: 0x059669)] : [Color(hex: 0xF87171), Color(hex: 0xDC2626)], startPoint: .topLeading, endPoint: .bottomTrailing), in: .circle)
                        .overlay(Circle().strokeBorder(.white.opacity(0.9), lineWidth: 3))
                        .offset(x: 4, y: 4)
                }

                Text(title)
                    .font(Theme.display(46))
                    .foregroundStyle(.white)
                    .shadow(color: tint.opacity(0.9), radius: 24)

                Text(flash.name)
                    .font(.system(size: 20, weight: .bold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.8))

                if isCorrect && flash.points > 0 {
                    HStack(spacing: 8) {
                        Image(systemName: "trophy.fill").foregroundStyle(Theme.amber)
                        Text("+\(flash.points) pts")
                            .font(.system(size: 24, weight: .black, design: .rounded))
                            .foregroundStyle(Theme.amber)
                    }
                    .padding(.horizontal, 20).padding(.vertical, 8)
                    .background(Theme.amber.opacity(0.18), in: .capsule)
                    .overlay(Capsule().strokeBorder(Theme.amber.opacity(0.35)))
                } else if flash.points < 0 {
                    Text("\(flash.points) pts")
                        .font(.system(size: 18, weight: .black, design: .rounded))
                        .foregroundStyle(Color(hex: 0xFCA5A5))
                }
            }
            .scaleEffect(appeared ? 1 : 0.6)
            .offset(y: appeared ? 0 : 30)
        }
        .allowsHitTesting(false)
        .onAppear {
            withAnimation(.spring(response: 0.35, dampingFraction: 0.6)) { appeared = true }
        }
    }
}

/// "3 STREAK! +50" style banner.
struct MilestoneBanner: View {
    let milestone: StreakMilestone
    let onDone: () -> Void

    @State private var appeared: Bool = false

    private var emoji: String {
        switch milestone.streak {
        case 7: "👑"
        case 5: "⚡️"
        default: "🔥"
        }
    }

    var body: some View {
        VStack(spacing: 4) {
            Text(emoji).font(.system(size: 44))
            Text("\(milestone.streak) STREAK!")
                .font(Theme.display(32))
                .foregroundStyle(LinearGradient(colors: [Theme.amber, Color(hex: 0xF97316)], startPoint: .top, endPoint: .bottom))
            Text("+\(milestone.bonus) BONUS")
                .font(.system(size: 14, weight: .heavy, design: .rounded))
                .tracking(2)
                .foregroundStyle(.white.opacity(0.85))
        }
        .padding(.horizontal, 28).padding(.vertical, 18)
        .background(.ultraThinMaterial.opacity(0.7), in: .rect(cornerRadius: 26, style: .continuous))
        .background(Color(hex: 0x1A1005, opacity: 0.7), in: .rect(cornerRadius: 26, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(Theme.amber.opacity(0.5), lineWidth: 1.5))
        .shadow(color: Theme.amber.opacity(0.5), radius: 30)
        .scaleEffect(appeared ? 1 : 0.4)
        .rotationEffect(.degrees(appeared ? 0 : -8))
        .opacity(appeared ? 1 : 0)
        .allowsHitTesting(false)
        .task {
            withAnimation(.spring(response: 0.4, dampingFraction: 0.55)) { appeared = true }
            try? await Task.sleep(for: .seconds(2.2))
            withAnimation(.easeIn(duration: 0.25)) { appeared = false }
            try? await Task.sleep(for: .seconds(0.3))
            onDone()
        }
    }
}

struct HighScoreBanner: View {
    let onDone: () -> Void
    @State private var appeared: Bool = false

    var body: some View {
        HStack(spacing: 10) {
            Text("🏆").font(.system(size: 26))
            Text("NEW HIGH SCORE!")
                .font(Theme.display(20))
                .tracking(1)
                .foregroundStyle(LinearGradient(colors: [Color(hex: 0xFDE68A), Theme.amber], startPoint: .top, endPoint: .bottom))
        }
        .padding(.horizontal, 22).padding(.vertical, 14)
        .background(Color(hex: 0x1A1005, opacity: 0.92), in: .capsule)
        .overlay(Capsule().strokeBorder(Theme.amber.opacity(0.6), lineWidth: 1.5))
        .shadow(color: Theme.amber.opacity(0.55), radius: 24)
        .offset(y: appeared ? 0 : -160)
        .allowsHitTesting(false)
        .task {
            withAnimation(.spring(response: 0.5, dampingFraction: 0.65)) { appeared = true }
            try? await Task.sleep(for: .seconds(2.4))
            withAnimation(.easeIn(duration: 0.3)) { appeared = false }
            try? await Task.sleep(for: .seconds(0.35))
            onDone()
        }
    }
}

/// Pulsing red vignette when the clock is nearly out.
struct UrgencyVignette: View {
    @State private var pulse: Bool = false

    var body: some View {
        RadialGradient(colors: [.clear, Theme.red.opacity(0.35)], center: .center, startRadius: 160, endRadius: 520)
            .ignoresSafeArea()
            .opacity(pulse ? 0.9 : 0.4)
            .allowsHitTesting(false)
            .onAppear {
                withAnimation(.easeInOut(duration: 0.5).repeatForever(autoreverses: true)) { pulse = true }
            }
    }
}
