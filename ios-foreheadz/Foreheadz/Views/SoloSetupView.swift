import SwiftUI

/// Single Player setup: fixed, non-scrolling page that shrinks evenly to fit every phone;
/// the name box and Play slide above the keyboard while typing.
struct SoloSetupView: View {
    @Environment(Router.self) private var router
    @Environment(ScoreStore.self) private var store
    @State private var mode: GameMode = .infinite
    @State private var name: String = ""
    @FocusState private var nameFocused: Bool

    private var canPlay: Bool { !name.trimmingCharacters(in: .whitespaces).isEmpty }

    var body: some View {
        GeometryReader { geo in
            content(
                logoSize: LogoScale.size(forHeight: geo.size.height),
                gapScale: min(max(geo.size.height / 780, 0.78), 1.2)
            )
        }
        .ignoresSafeArea(.keyboard)
    }

    private func content(logoSize: CGFloat, gapScale: CGFloat) -> some View {
        ZStack {
            GameBackground()
                .contentShape(Rectangle())
                .onTapGesture { nameFocused = false }
            FitToScreen(topAligned: true, keyboardActive: nameFocused) {
                VStack(spacing: 24 * gapScale) {
                    VStack(spacing: 12) {
                        FloatingLogo(size: logoSize)
                        Text("SINGLE PLAYER")
                            .font(Theme.display(36))
                            .tracking(3)
                            .foregroundStyle(Theme.neon)
                            .shadow(color: Theme.pink.opacity(0.35), radius: 18)
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                        Capsule().fill(Theme.neon).frame(width: 148, height: 4)
                    }
                    .padding(.top, 8)

                    VStack(spacing: 12 * gapScale) {
                        Text("SELECT MODE")
                            .font(.system(size: 12, weight: .bold, design: .rounded))
                            .tracking(3)
                            .foregroundStyle(.white.opacity(0.6))
                        HStack(spacing: 8) {
                            ForEach(GameMode.allCases) { item in
                                ModeTile(mode: item, isSelected: item == mode) {
                                    Haptics.tap()
                                    withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) { mode = item }
                                }
                            }
                        }
                    }

                    VStack(spacing: 24 * gapScale) {
                        VStack(spacing: 12 * gapScale) {
                            Text("What's Your Name?")
                                .font(Theme.display(24))
                                .foregroundStyle(LinearGradient(colors: [Color(hex: 0xD8B4FE), .white, Color(hex: 0xA5B4FC)], startPoint: .leading, endPoint: .trailing))
                            TextField("", text: $name, prompt: Text("Enter your name...").foregroundStyle(.white.opacity(0.3)))
                                .font(.system(size: 18, weight: .semibold, design: .rounded))
                                .foregroundStyle(.white)
                                .multilineTextAlignment(.center)
                                .textInputAutocapitalization(.words)
                                .autocorrectionDisabled()
                                .submitLabel(.go)
                                .focused($nameFocused)
                                .onSubmit(play)
                                .padding(.vertical, 16)
                                .background(Theme.purple.opacity(0.12), in: .rect(cornerRadius: 16))
                                .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(Theme.purple.opacity(nameFocused ? 0.9 : 0.4), lineWidth: 2))
                                .shadow(color: Theme.purple.opacity(nameFocused ? 0.45 : 0), radius: 18)
                                .onChange(of: name) { _, newValue in
                                    if newValue.count > 20 { name = String(newValue.prefix(20)) }
                                }
                        }

                        Button("Play", action: play)
                            .buttonStyle(canPlay ? .arcadeCoral : .arcadeDisabled)
                            .disabled(!canPlay)
                            .opacity(canPlay ? 1 : 0.55)
                            .sensoryFeedback(.impact(weight: .heavy), trigger: canPlay)
                    }
                    .fitKeyboardAnchor()
                }
                .padding(.horizontal, 22)
                .padding(.bottom, 16)
                .frame(maxWidth: 460)
            }
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) { TVCornerButton(style: .toolbar) }
        }
        .onAppear { name = store.playerName }
    }

    private func play() {
        let trimmed = name.trimmingCharacters(in: .whitespaces)
        guard !trimmed.isEmpty else { return }
        store.playerName = trimmed
        nameFocused = false
        Haptics.thump()
        router.push(.soloGame(mode: mode, playerName: trimmed))
    }
}

private struct ModeTile: View {
    let mode: GameMode
    let isSelected: Bool
    let action: () -> Void
    @State private var pulse: Bool = false

    var body: some View {
        Button(action: action) {
            VStack(spacing: 5) {
                Text(mode.emoji)
                    .font(.system(size: 24))
                    .scaleEffect(isSelected && pulse ? 1.18 : 1)
                Text(mode.label)
                    .font(.system(size: 12, weight: .black, design: .rounded))
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
                Text(mode.subtitle)
                    .font(.system(size: 10, weight: .medium))
                    .opacity(0.75)
                    .multilineTextAlignment(.center)
                    .lineLimit(2)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .foregroundStyle(isSelected ? .white : .white.opacity(0.6))
            .padding(.vertical, 12).padding(.horizontal, 6)
            .frame(maxWidth: .infinity, minHeight: 104)
            .background {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(isSelected
                          ? AnyShapeStyle(LinearGradient(colors: mode.colors, startPoint: .top, endPoint: .bottom))
                          : AnyShapeStyle(Color.white.opacity(0.08)))
            }
            .overlay {
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .fill(.white.opacity(isSelected && pulse ? 0.18 : 0.04))
            }
            .shadow(color: isSelected ? mode.colors[0].opacity(0.55) : .clear, radius: 16)
        }
        .buttonStyle(PressableStyle())
        .onAppear {
            withAnimation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true)) { pulse = true }
        }
    }
}
