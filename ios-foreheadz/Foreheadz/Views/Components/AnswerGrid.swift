import SwiftUI

/// 2×2 multiple-choice answers with A/B/C/D badges.
struct AnswerGrid: View {
    let options: [String]
    var correctName: String?
    var selected: String?
    var disabled: Bool
    var tileHeight: CGFloat = 64
    let onSelect: (String) -> Void

    private let labels = ["A", "B", "C", "D"]
    private let columns = [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)]

    var body: some View {
        LazyVGrid(columns: columns, spacing: 10) {
            ForEach(Array(options.enumerated()), id: \.element) { index, option in
                Button {
                    onSelect(option)
                } label: {
                    AnswerTile(
                        label: labels[index % 4],
                        text: option,
                        state: state(for: option),
                        height: tileHeight
                    )
                }
                .buttonStyle(PressableStyle())
                .disabled(disabled)
            }
        }
    }

    private func state(for option: String) -> AnswerTile.State {
        guard let correctName, selected != nil || disabled else { return .idle }
        if option == correctName && selected != nil { return .correct }
        if option == selected { return .wrong }
        return selected == nil ? .idle : .dimmed
    }
}

private struct AnswerTile: View {
    enum State { case idle, correct, wrong, dimmed }
    let label: String
    let text: String
    let state: State
    let height: CGFloat

    private var textSize: CGFloat { height > 76 ? 19 : 15 }

    private var tint: Color {
        switch state {
        case .idle, .dimmed: Theme.indigo
        case .correct: Theme.emerald
        case .wrong: Theme.red
        }
    }

    var body: some View {
        HStack(alignment: .center, spacing: 10) {
            Text(label)
                .font(.system(size: 12, weight: .black, design: .rounded))
                .foregroundStyle(state == .idle ? Color(hex: 0xA5B4FC) : .white)
                .frame(width: 26, height: 26)
                .background(tint.opacity(state == .idle ? 0.35 : 0.8), in: .rect(cornerRadius: 8))
            Text(text)
                .font(.system(size: textSize, weight: .bold, design: .rounded))
                .foregroundStyle(.white)
                .multilineTextAlignment(.leading)
                .lineLimit(2)
                .minimumScaleFactor(0.8)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 12)
        .frame(maxWidth: .infinity, minHeight: height)
        .background {
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .fill(LinearGradient(colors: [tint.opacity(state == .idle ? 0.16 : 0.35), tint.opacity(state == .idle ? 0.08 : 0.2)], startPoint: .topLeading, endPoint: .bottomTrailing))
        }
        .overlay {
            RoundedRectangle(cornerRadius: 18, style: .continuous)
                .strokeBorder(tint.opacity(state == .idle ? 0.3 : 0.8), lineWidth: state == .idle ? 1 : 2)
        }
        .opacity(state == .dimmed ? 0.4 : 1)
        .contentShape(.rect)
        .animation(.easeOut(duration: 0.2), value: state)
    }
}
