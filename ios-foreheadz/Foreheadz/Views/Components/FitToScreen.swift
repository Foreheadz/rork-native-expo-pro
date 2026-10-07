import SwiftUI

/// Names the unscaled content space inside `FitToScreen`, so anchors stay stable while scaled.
enum FitScreenSpace {
    static let name = "fitScreenContent"
}

/// Frame (in `FitScreenSpace`) that `FitToScreen` keeps above the keyboard.
struct FitKeyboardAnchorKey: PreferenceKey {
    static var defaultValue: CGRect? = nil
    static func reduce(value: inout CGRect?, nextValue: () -> CGRect?) {
        if let next = nextValue() { value = next }
    }
}

extension View {
    /// Marks the region `FitToScreen` slides above the keyboard while its `keyboardActive` is true.
    func fitKeyboardAnchor() -> some View {
        background {
            GeometryReader { proxy in
                Color.clear.preference(key: FitKeyboardAnchorKey.self, value: proxy.frame(in: .named(FitScreenSpace.name)))
            }
        }
    }
}

/// Fixed, non-scrolling page: measures its content at natural height and, when that's taller
/// than the screen, shrinks it uniformly so everything fits (like Home). Below `minScale` it
/// falls back to gentle scrolling so text stays readable. While `keyboardActive`, the page
/// slides up just enough to keep the `fitKeyboardAnchor()` region above the keyboard.
struct FitToScreen<Content: View>: View {
    var minScale: CGFloat = 0.72
    var topAligned: Bool = false
    var keyboardActive: Bool = false
    @ViewBuilder var content: () -> Content

    @State private var contentHeight: CGFloat = 0
    @State private var anchor: CGRect?
    @State private var keyboardTopY: CGFloat = .infinity

    var body: some View {
        GeometryReader { geo in
            let fit = contentHeight > 0 ? min(1, geo.size.height / contentHeight) : 1
            Group {
                if fit < minScale {
                    ScrollView {
                        measured.frame(maxWidth: .infinity)
                    }
                    .scrollIndicators(.hidden)
                    .scrollDismissesKeyboard(.interactively)
                } else {
                    let slide = keyboardSlide(in: geo, fit: fit)
                    measured
                        .scaleEffect(fit, anchor: topAligned ? .top : .center)
                        .offset(y: -slide)
                        .frame(width: geo.size.width, height: geo.size.height, alignment: topAligned ? .top : .center)
                        .animation(.spring(response: 0.4, dampingFraction: 0.85), value: slide)
                }
            }
            .onPreferenceChange(FitKeyboardAnchorKey.self) { anchor = $0 }
        }
        // The keyboard never resizes the page; the slide is handled manually.
        .ignoresSafeArea(.keyboard)
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.keyboardWillChangeFrameNotification)) { note in
            let end = (note.userInfo?[UIApplication.keyboardFrameEndUserInfoKey] as? NSValue)?.cgRectValue ?? .zero
            keyboardTopY = end.minY
        }
    }

    private var measured: some View {
        content()
            .fixedSize(horizontal: false, vertical: true)
            .onGeometryChange(for: CGFloat.self) { $0.size.height } action: { contentHeight = $0 }
            .coordinateSpace(name: FitScreenSpace.name)
    }

    private func keyboardSlide(in geo: GeometryProxy, fit: CGFloat) -> CGFloat {
        guard keyboardActive, keyboardTopY.isFinite, let anchor else { return 0 }
        let container = geo.frame(in: .global)
        let originY = topAligned ? container.minY : container.minY + (container.height - contentHeight * fit) / 2
        let needed = originY + anchor.maxY * fit + 12 - keyboardTopY
        let cap = originY + anchor.minY * fit - container.minY - 4
        return min(max(needed, 0), max(cap, 0))
    }
}
