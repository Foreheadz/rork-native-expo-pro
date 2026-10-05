import SwiftUI

/// Compact green "ON TV" capsule shown in Home's top corner only while mirroring to a TV.
struct TVOnTvBadge: View {
    @State private var showGuide: Bool = false

    var body: some View {
        Button {
            Haptics.tap()
            showGuide = true
        } label: {
            HStack(spacing: 6) {
                Image(systemName: "tv.fill")
                    .font(.system(size: 14, weight: .bold))
                    .foregroundStyle(Theme.emerald)
                Text("ON TV")
                    .font(.system(size: 11, weight: .black, design: .rounded))
                    .tracking(1.2)
                    .foregroundStyle(Theme.emerald)
            }
            .padding(.leading, 13)
            .padding(.trailing, 15)
            .frame(height: 40)
            .background(Theme.emerald.opacity(0.14), in: .capsule)
            .overlay(Capsule().strokeBorder(Theme.emerald.opacity(0.5)))
            .shadow(color: Theme.emerald.opacity(0.4), radius: 12)
        }
        .buttonStyle(PressableStyle())
        .frame(minHeight: 44)
        .accessibilityLabel("Connected to TV. Show TV options")
        .tvGuideSheet(isPresented: $showGuide)
    }
}
