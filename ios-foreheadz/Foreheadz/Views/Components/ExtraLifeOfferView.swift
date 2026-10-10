import SwiftUI

/// "Out of lives" card offering a rewarded video — or coins — for one more life.
struct ExtraLifeOfferView: View {
    let isBeatTheClock: Bool
    let secondsLeft: Int
    let totalSeconds: Int
    let livesLeftToday: Int
    let isWatching: Bool
    let coinsBalance: Int
    var extraLifeCost: Int = CoinEconomy.extraLifeCost
    let onWatch: () -> Void
    let onUseCoins: () -> Void
    let onDecline: () -> Void

    @State private var heartBeat: Bool = false
    @State private var appeared: Bool = false
    @Environment(\.verticalSizeClass) private var verticalSizeClass

    /// Sideways phones (TV play) get a shorter card so everything fits on screen.
    private var isCompact: Bool { verticalSizeClass == .compact }

    private var adsRemoved: Bool { StoreService.shared.hasRemoveAds }

    private var offerSubtitle: String {
        if adsRemoved {
            return isBeatTheClock ? "Claim +\(SoloGameViewModel.bonusSeconds) seconds and keep your score." : "Claim 1 extra life and keep your score."
        }
        return isBeatTheClock ? "Watch a short video to get +\(SoloGameViewModel.bonusSeconds) seconds and keep your score." : "Watch a short video to get 1 extra life and keep your score."
    }

    var body: some View {
        ZStack {
            Color.black.opacity(0.55).ignoresSafeArea()

            VStack(spacing: isCompact ? 10 : 22) {
                ZStack {
                    Circle()
                        .stroke(.white.opacity(0.08), lineWidth: 8)
                    Circle()
                        .trim(from: 0, to: CGFloat(secondsLeft) / CGFloat(max(totalSeconds, 1)))
                        .stroke(
                            AngularGradient(colors: [Color(hex: 0xF43F5E), Theme.pink, Color(hex: 0xF43F5E)], center: .center),
                            style: StrokeStyle(lineWidth: 8, lineCap: .round)
                        )
                        .rotationEffect(.degrees(-90))
                        .animation(.linear(duration: 1), value: secondsLeft)

                    Image(systemName: isBeatTheClock ? "stopwatch.fill" : "heart.fill")
                        .font(.system(size: isCompact ? 28 : 50, weight: .bold))
                        .foregroundStyle(
                            LinearGradient(colors: [Color(hex: 0xFB7185), Color(hex: 0xE11D48)], startPoint: .top, endPoint: .bottom)
                        )
                        .shadow(color: Color(hex: 0xF43F5E).opacity(0.8), radius: 18)
                        .scaleEffect(heartBeat ? 1.12 : 0.94)
                }
                .frame(width: isCompact ? 64 : 128, height: isCompact ? 64 : 128)

                VStack(spacing: 6) {
                    Text(isBeatTheClock ? "OUT OF TIME!" : "OUT OF LIVES!")
                        .font(Theme.display(isCompact ? 26 : 32))
                        .foregroundStyle(.white)
                        .shadow(color: Color(hex: 0xF43F5E).opacity(0.6), radius: 16)
                    Text(offerSubtitle)
                        .font(.system(size: 15, weight: .semibold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.7))
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                }

                Button(action: onWatch) {
                    HStack(spacing: 10) {
                        if isWatching {
                            ProgressView().tint(.white)
                        } else {
                            Image(systemName: adsRemoved ? "gift.fill" : "play.rectangle.fill")
                        }
                        Text(isWatching ? "Loading…" : (adsRemoved ? "Claim Extra Life" : "Watch Video"))
                    }
                }
                .buttonStyle(.arcadeCoral)
                .disabled(isWatching)

                Text("\(livesLeftToday) of \(AdConfig.extraLivesPerDay) left today")
                    .font(.system(size: 12, weight: .heavy, design: .rounded))
                    .tracking(1)
                    .textCase(.uppercase)
                    .foregroundStyle(Theme.amber.opacity(0.85))

                // Coins work even after the free video lives are used up.
                Button {
                    Haptics.thump()
                    onUseCoins()
                } label: {
                    HStack(spacing: 7) {
                        Text("🪙")
                        Text("Use \(extraLifeCost) Coins")
                    }
                }
                .font(.system(size: 15, weight: .heavy, design: .rounded))
                .foregroundStyle(coinsBalance >= extraLifeCost ? Theme.amber : .white.opacity(0.35))
                .frame(maxWidth: .infinity)
                .frame(height: 46)
                .background(Theme.amber.opacity(coinsBalance >= extraLifeCost ? 0.14 : 0.05), in: .rect(cornerRadius: 14))
                .overlay(RoundedRectangle(cornerRadius: 14).strokeBorder(Theme.amber.opacity(coinsBalance >= extraLifeCost ? 0.45 : 0.12)))
                .buttonStyle(PressableStyle())
                .disabled(isWatching || coinsBalance < extraLifeCost)

                if coinsBalance < extraLifeCost {
                    Text("Need \(extraLifeCost - coinsBalance) more coins — watch coin videos or visit the Store")
                        .font(.system(size: 11, weight: .semibold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.45))
                        .multilineTextAlignment(.center)
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.horizontal, 8)
                }

                Button("No thanks (\(secondsLeft))", action: onDecline)
                    .font(.system(size: 15, weight: .bold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.55))
                    .monospacedDigit()
                    .contentTransition(.numericText(countsDown: true))
                    .animation(.snappy, value: secondsLeft)
                    .frame(minHeight: 44)
                    .disabled(isWatching)
            }
            .padding(.horizontal, 26)
            .padding(.vertical, isCompact ? 14 : 30)
            .frame(maxWidth: isCompact ? 460 : 380)
            .background {
                RoundedRectangle(cornerRadius: 30, style: .continuous)
                    .fill(LinearGradient(colors: [Theme.indigoNight, Theme.night], startPoint: .top, endPoint: .bottom))
                    .overlay(
                        RoundedRectangle(cornerRadius: 30, style: .continuous)
                            .strokeBorder(LinearGradient(colors: [Color(hex: 0xF43F5E).opacity(0.6), Theme.violet.opacity(0.4)], startPoint: .top, endPoint: .bottom), lineWidth: 1.5)
                    )
                    .shadow(color: Color(hex: 0xF43F5E).opacity(0.3), radius: 40)
            }
            .padding(.horizontal, 24)
            .scaleEffect(appeared ? 1 : 0.85)
            .opacity(appeared ? 1 : 0)
        }
        .onAppear {
            Haptics.warning()
            withAnimation(.spring(response: 0.45, dampingFraction: 0.7)) { appeared = true }
            withAnimation(.easeInOut(duration: 0.6).repeatForever(autoreverses: true)) { heartBeat = true }
        }
    }
}
