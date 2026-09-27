import SwiftUI

/// Lightweight confetti burst fired whenever `trigger` changes.
struct ConfettiView: View {
    let trigger: Int

    private struct Piece {
        let angle: Double
        let speed: Double
        let spin: Double
        let color: Color
        let size: CGSize
    }

    @State private var pieces: [Piece] = []
    @State private var startDate: Date = .distantPast

    private let palette: [Color] = [Theme.emerald, Theme.purple, Theme.amber, Theme.pink, Theme.blue]

    var body: some View {
        TimelineView(.animation) { context in
            Canvas { ctx, size in
                let t = context.date.timeIntervalSince(startDate)
                guard t < 2.2, !pieces.isEmpty else { return }
                let origin = CGPoint(x: size.width / 2, y: size.height * 0.42)
                for piece in pieces {
                    let dx = cos(piece.angle) * piece.speed * t
                    let dy = sin(piece.angle) * piece.speed * t + 520 * t * t
                    let point = CGPoint(x: origin.x + dx, y: origin.y + dy)
                    var copy = ctx
                    copy.opacity = max(0, 1 - t / 2.2)
                    copy.translateBy(x: point.x, y: point.y)
                    copy.rotate(by: .radians(piece.spin * t))
                    let rect = CGRect(x: -piece.size.width / 2, y: -piece.size.height / 2, width: piece.size.width, height: piece.size.height)
                    copy.fill(Path(roundedRect: rect, cornerRadius: 1.5), with: .color(piece.color))
                }
            }
        }
        .allowsHitTesting(false)
        .ignoresSafeArea()
        .onChange(of: trigger) { _, _ in
            pieces = (0..<70).map { _ in
                Piece(
                    angle: Double.random(in: -.pi * 0.95 ... -.pi * 0.05),
                    speed: Double.random(in: 220...620),
                    spin: Double.random(in: -12...12),
                    color: palette.randomElement() ?? Theme.amber,
                    size: CGSize(width: Double.random(in: 6...10), height: Double.random(in: 10...16))
                )
            }
            startDate = .now
        }
    }
}
