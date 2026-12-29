import SwiftUI

/// Confirms a Foreheadz sent by someone else before it joins the player's own collection.
/// Shows the card exactly as it will look in a game, plus its clues.
struct ForeheadImportView: View {
    let item: CustomForehead
    let photo: UIImage
    var onAdd: () -> Void
    var onCancel: () -> Void

    @State private var appeared = false

    /// The game look: square crop, face hidden below the visible line.
    private var cardImage: UIImage {
        CustomForehead.renderSquare(photo, offset: item.cropOffset, x: item.cropX, zoom: item.zoom, side: 300)
    }

    var body: some View {
        VStack(spacing: 22) {
            HStack {
                Spacer()
                Button {
                    onCancel()
                } label: {
                    Image(systemName: "xmark")
                        .font(.system(size: 15, weight: .bold))
                        .foregroundStyle(.white.opacity(0.7))
                        .frame(width: 40, height: 40)
                        .background(.white.opacity(0.08), in: .circle)
                }
                .accessibilityLabel("Cancel")
            }
            .padding(.horizontal, 24)

            FitToScreen(minScale: 0.6, topAligned: true) {
                VStack(spacing: 22) {
                Text("SENT TO YOU")
                    .font(.system(size: 13, weight: .black, design: .rounded))
                    .tracking(3)
                    .foregroundStyle(Theme.pink.opacity(0.9))

                Image(uiImage: cardImage)
                    .resizable()
                    .frame(width: 220, height: 220)
                    .clipShape(.rect(cornerRadius: 26, style: .continuous))
                    .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(Theme.pink.opacity(0.5), lineWidth: 2))
                    .shadow(color: Theme.pink.opacity(0.35), radius: 22)
                    .scaleEffect(appeared ? 1 : 0.9)
                    .opacity(appeared ? 1 : 0)

                Text("\"\(item.name)\"")
                    .font(Theme.display(26))
                    .foregroundStyle(.white)
                    .minimumScaleFactor(0.6)
                    .lineLimit(1)
                    .padding(.horizontal, 24)

                VStack(alignment: .leading, spacing: 8) {
                    ForEach(Array(item.clues.enumerated()), id: \.offset) { index, clue in
                        HStack(alignment: .top, spacing: 10) {
                            Text("\(index + 1)")
                                .font(.system(size: 12, weight: .heavy, design: .rounded))
                                .foregroundStyle(.white.opacity(0.4))
                                .frame(width: 18)
                            Text(clue)
                                .font(.system(size: 14, weight: .semibold, design: .rounded))
                                .foregroundStyle(.white.opacity(0.75))
                        }
                    }
                }
                .padding(.horizontal, 30)

                Text("They'll join your My Foreheadz and can appear in your games.")
                    .font(.system(size: 12, weight: .medium))
                    .foregroundStyle(.white.opacity(0.4))
                    .multilineTextAlignment(.center)
                    .padding(.horizontal, 30)
                }
                .frame(maxWidth: .infinity)
            }

            Button {
                onAdd()
            } label: {
                Label("Add to My Foreheadz", systemImage: "plus")
            }
            .buttonStyle(ArcadeButtonStyle.arcadePink)
            .padding(.horizontal, 22)
            .padding(.bottom, 18)
        }
        .frame(maxWidth: 480)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(GameBackground())
        .preferredColorScheme(.dark)
        .onAppear {
            withAnimation(.spring(response: 0.45, dampingFraction: 0.8)) { appeared = true }
        }
    }
}
