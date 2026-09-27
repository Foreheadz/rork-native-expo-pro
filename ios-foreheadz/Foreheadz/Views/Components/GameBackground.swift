import SwiftUI

enum BackgroundMood: Equatable {
    case normal, streak3, streak5, streak7, urgent

    var colors: [Color] {
        switch self {
        case .normal: [Theme.night, Theme.indigoNight, Theme.navyNight]
        case .streak3: [Theme.night, Theme.indigoNight, Color(hex: 0x1A1005)]
        case .streak5: [Color(hex: 0x0A1020), Color(hex: 0x1A1A05), Color(hex: 0x0D0A20)]
        case .streak7: [Color(hex: 0x051A08), Color(hex: 0x0A2D10), Color(hex: 0x051A1A)]
        case .urgent: [Color(hex: 0x1A0505), Color(hex: 0x2D0A0A), Color(hex: 0x1A0808)]
        }
    }

    var glow: Color {
        switch self {
        case .normal: Theme.purple
        case .streak3: Theme.amber
        case .streak5: Color(hex: 0xFACC15)
        case .streak7: Theme.emerald
        case .urgent: Theme.red
        }
    }
}

/// Deep gradient backdrop with drifting particles and a mood-tinted glow.
struct GameBackground: View {
    var mood: BackgroundMood = .normal

    var body: some View {
        ZStack {
            LinearGradient(colors: mood.colors, startPoint: .topLeading, endPoint: .bottomTrailing)
            RadialGradient(colors: [mood.glow.opacity(0.22), .clear], center: .top, startRadius: 10, endRadius: 420)
            ParticleField(tint: mood.glow)
        }
        .ignoresSafeArea()
        .animation(.easeInOut(duration: 0.8), value: mood)
    }
}

private struct ParticleField: View {
    let tint: Color
    private let seeds: [(x: Double, speed: Double, offset: Double, size: Double)] = (0..<26).map { _ in
        (Double.random(in: 0...1), Double.random(in: 0.04...0.12), Double.random(in: 0...1), Double.random(in: 1.5...3.5))
    }

    var body: some View {
        TimelineView(.animation(minimumInterval: 1 / 30)) { context in
            Canvas { ctx, size in
                let t = context.date.timeIntervalSinceReferenceDate
                for seed in seeds {
                    let progress = (t * seed.speed + seed.offset).truncatingRemainder(dividingBy: 1)
                    let y = size.height * (1 - progress)
                    let x = size.width * seed.x + sin(t * 0.6 + seed.offset * 10) * 10
                    let alpha = sin(progress * .pi) * 0.55
                    let rect = CGRect(x: x, y: y, width: seed.size, height: seed.size)
                    ctx.fill(Path(ellipseIn: rect), with: .color(tint.opacity(alpha)))
                }
            }
        }
        .allowsHitTesting(false)
    }
}
