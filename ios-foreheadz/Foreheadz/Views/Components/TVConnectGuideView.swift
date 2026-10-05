import SwiftUI

/// Step-by-step guide for putting the game on a TV with AirPlay, plus Google TV notes and a live status row.
struct TVConnectGuideView: View {
    @Environment(\.dismiss) private var dismiss
    @State private var monitor = ExternalDisplayMonitor.shared

    private let airPlaySteps: [(icon: String, text: String)] = [
        ("hand.draw.fill", "Swipe down from the top-right corner to open Control Center"),
        ("rectangle.on.rectangle", "Tap Screen Mirroring"),
        ("tv", "Pick your Apple TV or AirPlay TV (Samsung, LG, Sony, Vizio, Roku…)")
    ]

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                header
                statusRow
                airPlayCard
                googleCard
                tipRow
                Button("Got it") { dismiss() }
                    .buttonStyle(ArcadeButtonStyle.arcadePurple.height(54))
                    .padding(.top, 4)
            }
            .padding(.horizontal, 20)
            .padding(.top, 28)
            .padding(.bottom, 24)
        }
        .scrollIndicators(.hidden)
    }

    private var header: some View {
        VStack(alignment: .leading, spacing: 6) {
            Image(systemName: "airplayvideo")
                .font(.system(size: 30, weight: .bold))
                .foregroundStyle(Theme.amber)
                .shadow(color: Theme.amber.opacity(0.5), radius: 12)
            Text("Play on your TV")
                .font(Theme.display(30))
                .foregroundStyle(Theme.titleGradient)
            Text("Mirror your phone so the whole room can guess.")
                .font(.system(size: 15, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.6))
        }
    }

    private var statusRow: some View {
        HStack(spacing: 10) {
            Circle()
                .fill(monitor.isConnected ? Theme.emerald : .white.opacity(0.25))
                .frame(width: 10, height: 10)
                .shadow(color: monitor.isConnected ? Theme.emerald : .clear, radius: 6)
            Text(statusText)
                .font(.system(size: 14, weight: .heavy, design: .rounded))
                .foregroundStyle(monitor.isConnected ? Theme.emerald : .white.opacity(0.6))
                .contentTransition(.opacity)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 12)
        .background(
            monitor.isConnected ? Theme.emerald.opacity(0.12) : .white.opacity(0.05),
            in: .rect(cornerRadius: 14, style: .continuous)
        )
        .animation(.spring(response: 0.4, dampingFraction: 0.85), value: monitor.isConnected)
    }

    private var statusText: String {
        guard monitor.isConnected else { return "Not connected to a TV yet" }
        if let name = monitor.deviceName { return "Connected to \(name)" }
        return "Connected to your TV"
    }

    private var airPlayCard: some View {
        GuideCard(title: "AIRPLAY", subtitle: "Apple TV & AirPlay-ready TVs", tint: Theme.purple) {
            VStack(alignment: .leading, spacing: 12) {
                ForEach(Array(airPlaySteps.enumerated()), id: \.offset) { index, step in
                    HStack(alignment: .top, spacing: 12) {
                        Text("\(index + 1)")
                            .font(.system(size: 13, weight: .black, design: .rounded))
                            .foregroundStyle(.white)
                            .frame(width: 24, height: 24)
                            .background(Theme.purple.opacity(0.5), in: .circle)
                        Text(step.text)
                            .font(.system(size: 15, weight: .semibold, design: .rounded))
                            .foregroundStyle(.white.opacity(0.9))
                            .fixedSize(horizontal: false, vertical: true)
                        Spacer(minLength: 0)
                        Image(systemName: step.icon)
                            .font(.system(size: 14, weight: .bold))
                            .foregroundStyle(Theme.purple)
                    }
                }
            }
        }
    }

    private var googleCard: some View {
        GuideCard(title: "GOOGLE TV & CHROMECAST", subtitle: "From an iPhone", tint: Theme.blue) {
            Text("Many Google TV sets (like newer Sony and TCL models) have AirPlay built in, so they show up in the Screen Mirroring list too. Chromecast dongles can't mirror an iPhone screen. On Android phones, the cast icon opens Google Cast directly.")
                .font(.system(size: 14, weight: .medium, design: .rounded))
                .foregroundStyle(.white.opacity(0.75))
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    private var tipRow: some View {
        HStack(alignment: .top, spacing: 10) {
            Image(systemName: "rotate.right.fill")
                .font(.system(size: 16, weight: .bold))
                .foregroundStyle(Theme.amber)
            Text("In a game, turn the phone sideways or tap the TV button for the big-screen layout.")
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.7))
                .fixedSize(horizontal: false, vertical: true)
        }
    }
}

/// Rounded card with a small tracked title used in the TV guide.
private struct GuideCard<Content: View>: View {
    let title: String
    let subtitle: String
    let tint: Color
    @ViewBuilder let content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title)
                    .font(.system(size: 11, weight: .black, design: .rounded))
                    .tracking(1.6)
                    .foregroundStyle(tint)
                Text(subtitle)
                    .font(.system(size: 17, weight: .heavy, design: .rounded))
                    .foregroundStyle(.white)
            }
            content
        }
        .padding(16)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(.white.opacity(0.05), in: .rect(cornerRadius: 18, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 18, style: .continuous).strokeBorder(tint.opacity(0.3)))
    }
}

extension View {
    /// Presents the "Play on your TV" guide with the standard sheet styling.
    func tvGuideSheet(isPresented: Binding<Bool>) -> some View {
        sheet(isPresented: isPresented) {
            TVConnectGuideView()
                .presentationDetents([.medium, .large])
                .presentationDragIndicator(.visible)
                .presentationContentInteraction(.scrolls)
                .presentationBackground(Theme.indigoNight)
                .preferredColorScheme(.dark)
        }
    }
}
