import SwiftUI

/// Draining timer bar that shifts green → amber → red.
struct TimerBar: View {
    let timeLeft: Int
    let totalTime: Int

    private var fraction: Double { max(0, min(1, Double(timeLeft) / Double(max(totalTime, 1)))) }
    private var colors: [Color] {
        if fraction > 0.6 { return [Theme.emerald, Color(hex: 0x10B981)] }
        if fraction > 0.3 { return [Theme.amber, Color(hex: 0xF97316)] }
        return [Color(hex: 0xF87171), Theme.red]
    }

    var body: some View {
        HStack(spacing: 10) {
            GeometryReader { geo in
                ZStack(alignment: .leading) {
                    Capsule().fill(.white.opacity(0.08))
                    Capsule()
                        .fill(LinearGradient(colors: colors, startPoint: .leading, endPoint: .trailing))
                        .frame(width: geo.size.width * fraction)
                        .shadow(color: colors[1].opacity(0.7), radius: 8)
                }
            }
            .frame(height: 10)
            .animation(.linear(duration: 1), value: timeLeft)

            Text("\(timeLeft)")
                .font(.system(size: 18, weight: .black, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(fraction <= 0.3 ? Color(hex: 0xF87171) : .white)
                .contentTransition(.numericText(countsDown: true))
                .frame(width: 28, alignment: .trailing)
                .animation(.snappy, value: timeLeft)
        }
    }
}
