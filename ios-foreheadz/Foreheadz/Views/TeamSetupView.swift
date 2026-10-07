import SwiftUI

/// Head to Head setup: fixed, non-scrolling layout that shrinks uniformly to fit every phone
/// size (like Home). While typing, the page slides up just enough to keep the focused team
/// box — and the Play button for Team 2 — visible above the keyboard.
struct TeamSetupView: View {
    @Environment(Router.self) private var router
    @Environment(ScoreStore.self) private var store
    @State private var team1: String = ""
    @State private var team2: String = ""
    @State private var rounds: Int = 5
    @State private var vsSpin: Int = 0
    @FocusState private var focused: Int?
    @State private var contentHeight: CGFloat = 0
    @State private var elementFrames: [Int: CGRect] = [:]
    @State private var keyboardTopY: CGFloat = .infinity

    private var bothReady: Bool {
        !team1.trimmingCharacters(in: .whitespaces).isEmpty && !team2.trimmingCharacters(in: .whitespaces).isEmpty
    }

    var body: some View {
        GeometryReader { geo in
            let fit = fitScale(for: geo)
            ZStack {
                GameBackground()
                    .contentShape(Rectangle())
                    .onTapGesture { focused = nil }
                if fit < 0.75 {
                    // Safety net (huge accessibility text, sideways TV): gentle scrolling.
                    ScrollView {
                        sections(logoSize: LogoScale.size(forHeight: geo.size.height), gapScale: heightScale(for: geo))
                            .padding(.horizontal, 22)
                            .padding(.bottom, 30)
                            .frame(maxWidth: 460)
                            .frame(maxWidth: .infinity)
                    }
                    .scrollDismissesKeyboard(.interactively)
                } else {
                    let slide = keyboardSlide(for: geo, fit: fit)
                    fixedFit(geo, fit: fit, slide: slide)
                        .animation(.spring(response: 0.4, dampingFraction: 0.85), value: slide)
                }
            }
            .onPreferenceChange(TeamFramePreferenceKey.self) { elementFrames = $0 }
        }
        // The keyboard never resizes the layout; the slide is handled manually below.
        .ignoresSafeArea(.keyboard)
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) { TVCornerButton(style: .toolbar) }
        }
        .onAppear {
            team1 = store.team1
            team2 = store.team2
        }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.keyboardWillChangeFrameNotification)) { note in
            let end = (note.userInfo?[UIApplication.keyboardFrameEndUserInfoKey] as? NSValue)?.cgRectValue ?? .zero
            keyboardTopY = end.minY
        }
        .onChange(of: focused) { old, new in
            if old != nil, new != nil, old != new { vsSpin += 1 }
        }
    }

    private func heightScale(for geo: GeometryProxy) -> CGFloat {
        min(max(geo.size.height / 780, 0.78), 1.2)
    }

    private func fitScale(for geo: GeometryProxy) -> CGFloat {
        contentHeight > 0 ? min(1, geo.size.height / contentHeight) : 1
    }

    /// Fixed, non-scrolling layout: the measured content shrinks uniformly so it always fits.
    private func fixedFit(_ geo: GeometryProxy, fit: CGFloat, slide: CGFloat) -> some View {
        sections(logoSize: LogoScale.size(forHeight: geo.size.height), gapScale: heightScale(for: geo))
            .padding(.horizontal, 22)
            .frame(maxWidth: 460)
            .fixedSize(horizontal: false, vertical: true)
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { contentHeight = $0 }
            .coordinateSpace(name: TeamFitSpace.name)
            .scaleEffect(fit, anchor: .center)
            .offset(y: -slide)
            .frame(width: geo.size.width, height: geo.size.height)
    }

    /// Just-enough upward slide so the focused field (and Play, for team 2) clears the keyboard.
    private func keyboardSlide(for geo: GeometryProxy, fit: CGFloat) -> CGFloat {
        guard keyboardTopY.isFinite, let index = focused, let frame = elementFrames[index] else { return 0 }
        let container = geo.frame(in: .global)
        let originY = container.minY + (container.height - contentHeight * fit) / 2
        var targetY = originY + frame.maxY * fit
        if index == 2, let play = elementFrames[0] {
            targetY = max(targetY, originY + play.maxY * fit)
        }
        let needed = targetY + 12 - keyboardTopY
        let cap = originY + frame.minY * fit - container.minY - 4
        return min(max(needed, 0), max(cap, 0))
    }

    private func sections(logoSize: CGFloat, gapScale: CGFloat) -> some View {
        VStack(spacing: 26 * gapScale) {
            VStack(spacing: 6) {
                FloatingLogo(size: logoSize, glow: Theme.coral)
                    .padding(.bottom, 8 * gapScale)
                Text("HEAD TO HEAD")
                    .font(Theme.display(40))
                    .foregroundStyle(LinearGradient(colors: [Color(hex: 0xF472B6), Color(hex: 0xFDBA74), Color(hex: 0xF87171)], startPoint: .leading, endPoint: .trailing))
                    .lineLimit(1)
                    .minimumScaleFactor(0.7)
                Text("Each team gets 30 seconds per round")
                    .font(.system(size: 14, weight: .medium, design: .rounded))
                    .foregroundStyle(.white.opacity(0.5))
            }

            VStack(spacing: 12 * gapScale) {
                Text("SELECT ROUNDS")
                    .font(.system(size: 12, weight: .bold, design: .rounded))
                    .tracking(3)
                    .foregroundStyle(.white.opacity(0.6))
                HStack(spacing: 12) {
                    ForEach([3, 5, 10], id: \.self) { count in
                        Button {
                            Haptics.tap()
                            withAnimation(.spring(response: 0.3)) { rounds = count }
                        } label: {
                            Text("\(count)")
                                .font(.system(size: 17, weight: .black, design: .rounded))
                                .foregroundStyle(rounds == count ? .white : .white.opacity(0.6))
                                .frame(width: 76, height: 50)
                                .background {
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .fill(rounds == count
                                              ? AnyShapeStyle(LinearGradient(colors: [Color(hex: 0xEC4899), Color(hex: 0xF97316)], startPoint: .leading, endPoint: .trailing))
                                              : AnyShapeStyle(Color.white.opacity(0.1)))
                                }
                                .shadow(color: rounds == count ? Theme.coral.opacity(0.55) : .clear, radius: 14)
                        }
                        .buttonStyle(PressableStyle())
                    }
                }
            }

            VStack(spacing: 14 * gapScale) {
                teamField(index: 1, text: $team1, tint: Theme.purple)
                    .teamFrame(1)
                HStack(spacing: 12) {
                    Rectangle().fill(.white.opacity(0.1)).frame(height: 1)
                    Text("VS")
                        .font(.system(size: 15, weight: .black, design: .rounded))
                        .foregroundStyle(focused == nil ? .white.opacity(0.3) : Color(hex: 0xF97316))
                        .rotationEffect(.degrees(Double(vsSpin) * 360))
                        .animation(.spring(response: 0.5, dampingFraction: 0.6), value: vsSpin)
                    Rectangle().fill(.white.opacity(0.1)).frame(height: 1)
                }
                teamField(index: 2, text: $team2, tint: Color(hex: 0xEC4899))
                    .teamFrame(2)
            }

            Button {
                startGame()
            } label: {
                Label("Play", systemImage: "figure.fencing")
            }
            .buttonStyle(bothReady ? .arcadeCoral : .arcadeDisabled)
            .disabled(!bothReady)
            .opacity(bothReady ? 1 : 0.55)
            .teamFrame(0)
        }
    }

    private func teamField(index: Int, text: Binding<String>, tint: Color) -> some View {
        let isFocused = focused == index
        let filled = !text.wrappedValue.trimmingCharacters(in: .whitespaces).isEmpty
        return VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 6) {
                Image(systemName: "person.3.fill").foregroundStyle(tint)
                Text("TEAM \(index)")
                    .tracking(2)
                if filled {
                    Image(systemName: "checkmark").foregroundStyle(Theme.emerald)
                        .transition(.scale.combined(with: .opacity))
                }
            }
            .font(.system(size: 12, weight: .bold, design: .rounded))
            .foregroundStyle(.white.opacity(0.6))
            .animation(.spring(response: 0.3), value: filled)

            TextField("", text: text, prompt: Text("Enter team name...").foregroundStyle(.white.opacity(0.25)))
                .font(.system(size: 18, weight: .semibold, design: .rounded))
                .foregroundStyle(.white)
                .textInputAutocapitalization(.words)
                .autocorrectionDisabled()
                .submitLabel(index == 1 ? .next : .go)
                .focused($focused, equals: index)
                .onSubmit {
                    if index == 1 { focused = 2 } else { startGame() }
                }
                .onChange(of: text.wrappedValue) { _, newValue in
                    if newValue.count > 24 { text.wrappedValue = String(newValue.prefix(24)) }
                }
                .padding(.horizontal, 18).padding(.vertical, 16)
                .background(tint.opacity(0.12), in: .rect(cornerRadius: 16))
                .overlay(RoundedRectangle(cornerRadius: 16).strokeBorder(tint.opacity(isFocused ? 0.9 : filled ? 0.55 : 0.4), lineWidth: 2))
                .shadow(color: tint.opacity(isFocused ? 0.45 : filled ? 0.2 : 0), radius: 16)
                .scaleEffect(isFocused ? 1.02 : 1)
                .animation(.easeOut(duration: 0.2), value: isFocused)
        }
    }

    private func startGame() {
        guard bothReady else { return }
        let t1 = team1.trimmingCharacters(in: .whitespaces)
        let t2 = team2.trimmingCharacters(in: .whitespaces)
        store.team1 = t1
        store.team2 = t2
        focused = nil
        Haptics.thump()
        router.push(.teamGame(team1: t1, team2: t2, rounds: rounds))
    }
}

/// Names the unscaled fit-content space; field positions are measured inside it so the
/// keyboard slide stays stable while the page is scaled or offset.
private enum TeamFitSpace {
    static let name = "teamFitContent"
}

private struct TeamFramePreferenceKey: PreferenceKey {
    static var defaultValue: [Int: CGRect] = [:]
    static func reduce(value: inout [Int: CGRect], nextValue: () -> [Int: CGRect]) {
        value.merge(nextValue()) { _, new in new }
    }
}

private extension View {
    /// Reports the view's frame in the unscaled fit space (0 = Play, 1/2 = team fields).
    func teamFrame(_ id: Int) -> some View {
        background {
            GeometryReader { proxy in
                Color.clear.preference(
                    key: TeamFramePreferenceKey.self,
                    value: [id: proxy.frame(in: .named(TeamFitSpace.name))],
                )
            }
        }
    }
}
