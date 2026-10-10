import SwiftUI
import RevenueCat

/// Store card for one coin bundle. Shows "Coming soon" until the product exists
/// in the offering (i.e. it's been created in App Store Connect / Play Console).
struct CoinBundleCard: View {
    let bundle: CoinBundle

    @State private var store = StoreService.shared

    private static let priceFormatter: NumberFormatter = {
        let formatter = NumberFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.numberStyle = .currency
        formatter.maximumFractionDigits = 2
        return formatter
    }()

    var body: some View {
        let offering = store.offerings?.current
        let pkg = offering?.availablePackages.first { $0.identifier == bundle.id }
        return VStack(spacing: 7) {
            Text("🪙")
                .font(.system(size: 34))
            Text("\(bundle.coins)")
                .font(Theme.display(22))
                .foregroundStyle(.white)
                .contentTransition(.numericText())
            Text("COINS")
                .font(.system(size: 10, weight: .black, design: .rounded))
                .tracking(1.5)
                .foregroundStyle(Theme.amber.opacity(0.8))
            if let tag = bundle.tag {
                Text(tag)
                    .font(.system(size: 9, weight: .black, design: .rounded))
                    .tracking(0.8)
                    .foregroundStyle(.black)
                    .padding(.horizontal, 8).padding(.vertical, 4)
                    .background(Theme.amber, in: .capsule)
            }
            Group {
                if let pkg {
                    Text(Self.price(pkg) ?? bundle.fallbackPrice)
                        .font(.system(size: 15, weight: .black, design: .rounded))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 14).padding(.vertical, 6)
                        .background(.white.opacity(0.1), in: .capsule)
                } else {
                    Text("Coming soon")
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.4))
                }
            }
            .padding(.top, 3)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 16).padding(.horizontal, 10)
        .background(.white.opacity(0.05), in: .rect(cornerRadius: 20, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(.white.opacity(0.1)))
    }

    /// US-style price (period decimal separator) regardless of device locale.
    private static func price(_ pkg: Package) -> String? {
        let product = pkg.storeProduct
        let formatter = priceFormatter
        formatter.currencyCode = product.currencyCode
        return formatter.string(from: product.priceDecimalNumber as NSDecimalNumber) ?? product.localizedPriceString
    }
}

/// Small gold "+3s" pill next to the timer: buys extra seconds with coins, once per round.
struct TimeBoostPill: View {
    let viewModel: SoloGameViewModel

    var body: some View {
        Button {
            Haptics.tap()
            viewModel.buyTime()
        } label: {
            VStack(spacing: 0) {
                Text("🪙 \(CoinEconomy.timeBoostCost)")
                    .font(.system(size: 12, weight: .black, design: .rounded))
                    .monospacedDigit()
                Text("+\(CoinEconomy.timeBoostSeconds)s")
                    .font(.system(size: 13, weight: .black, design: .rounded))
            }
            .frame(maxWidth: .infinity)
            .frame(height: 34)
            .background(Theme.amber.opacity(viewModel.canBuyTime ? 0.16 : 0.05), in: .capsule)
            .overlay(Capsule().strokeBorder(Theme.amber.opacity(viewModel.canBuyTime ? 0.5 : 0.12)))
            .foregroundStyle(viewModel.canBuyTime ? Theme.amber : .white.opacity(0.3))
        }
        .buttonStyle(PressableStyle())
        .disabled(!viewModel.canBuyTime)
        .animation(.snappy, value: viewModel.canBuyTime)
    }
}

/// Gold coin counter pill. Bounces whenever the balance changes.
struct CoinPill: View {
    @State private var coins = CoinService.shared
    @State private var bumped = false
    var compact: Bool = false

    var body: some View {
        HStack(spacing: compact ? 4 : 6) {
            Text("🪙")
                .font(.system(size: compact ? 13 : 15))
            Text("\(coins.balance)")
                .font(.system(size: compact ? 13 : 15, weight: .black, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(.white)
                .contentTransition(.numericText())
        }
        .padding(.horizontal, compact ? 10 : 14)
        .frame(height: compact ? 30 : 34)
        .background(Theme.amber.opacity(0.14), in: .capsule)
        .overlay(Capsule().strokeBorder(Theme.amber.opacity(0.45)))
        .scaleEffect(bumped ? 1.14 : 1)
        .animation(.spring(response: 0.3, dampingFraction: 0.45), value: bumped)
        .onChange(of: coins.balance) { _, _ in
            Haptics.tick(heavy: false)
            bumped = true
            Task {
                try? await Task.sleep(for: .seconds(0.25))
                bumped = false
            }
        }
    }
}

/// "+25 coins" style count-up row for the game-over screen.
struct CoinsEarnedRow: View {
    let earned: Int

    @State private var shown: Int = 0

    var body: some View {
        HStack(spacing: 8) {
            Text("🪙")
                .font(.system(size: 17))
            Text("+\(shown) coins")
                .font(.system(size: 16, weight: .black, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(Theme.amber)
                .contentTransition(.numericText())
        }
        .padding(.horizontal, 18).padding(.vertical, 10)
        .background(Theme.amber.opacity(0.12), in: .capsule)
        .overlay(Capsule().strokeBorder(Theme.amber.opacity(0.4)))
        .task {
            guard earned > 0 else { return }
            SoundEngine.shared.milestone()
            // Count up over ~0.9s so the reward feels counted out.
            let steps = max(1, min(earned, 30))
            for _ in 0..<steps {
                shown = min(earned, shown + Int((Double(earned) / Double(steps)).rounded(.up)))
                try? await Task.sleep(for: .seconds(0.03))
            }
            shown = earned
        }
    }
}

/// "Free coins" secondary button: watch a short video for +25 coins.
struct FreeCoinsButton: View {
    @State private var coins = CoinService.shared
    @State private var isWatching = false
    var tint: Color = Theme.amber

    var body: some View {
        Button {
            Haptics.tap()
            watch()
        } label: {
            HStack(spacing: 7) {
                if isWatching {
                    ProgressView().tint(tint)
                } else {
                    Text("🪙")
                        .font(.system(size: 14))
                    Text(label)
                        .lineLimit(1)
                        .minimumScaleFactor(0.7)
                }
            }
            .font(.system(size: 14, weight: .heavy, design: .rounded))
            .foregroundStyle(coins.canWatchForCoins ? tint : .white.opacity(0.4))
            .frame(maxWidth: .infinity)
            .frame(height: 40)
            .background(tint.opacity(coins.canWatchForCoins ? 0.12 : 0.05), in: .rect(cornerRadius: 14))
            .overlay(RoundedRectangle(cornerRadius: 14).strokeBorder(tint.opacity(coins.canWatchForCoins ? 0.35 : 0.12)))
        }
        .buttonStyle(PressableStyle())
        .disabled(isWatching)
    }

    private var label: String {
        let left = coins.coinVideosLeftToday
        return left > 0 ? "Free coins · \(left) left" : "No coins left today"
    }

    private func watch() {
        guard coins.canWatchForCoins else { return }
        isWatching = true
        AdsService.shared.showRewardedForCoins { earned in
            isWatching = false
            if earned { SoundEngine.shared.milestone() }
        }
    }
}

/// Once-a-day login bonus popup.
struct DailyBonusPopup: View {
    let onDone: () -> Void
    @State private var appeared = false

    var body: some View {
        ZStack {
            Color.black.opacity(0.45).ignoresSafeArea()
            VStack(spacing: 12) {
                Text("🪙")
                    .font(.system(size: 52))
                    .shadow(color: Theme.amber.opacity(0.7), radius: 20)
                Text("DAILY BONUS!")
                    .font(Theme.display(26))
                    .foregroundStyle(LinearGradient(colors: [Color(hex: 0xFDE68A), Theme.amber], startPoint: .top, endPoint: .bottom))
                Text("+\(CoinEconomy.dailyBonus) coins")
                    .font(.system(size: 18, weight: .black, design: .rounded))
                    .foregroundStyle(.white)
                Text("Come back tomorrow for more")
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.5))
            }
            .padding(.horizontal, 40).padding(.vertical, 30)
            .background(Color(hex: 0x1A1005, opacity: 0.95), in: .rect(cornerRadius: 28, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 28, style: .continuous).strokeBorder(Theme.amber.opacity(0.55), lineWidth: 1.5))
            .shadow(color: Theme.amber.opacity(0.45), radius: 36)
            .padding(.horizontal, 40)
            .scaleEffect(appeared ? 1 : 0.7)
            .opacity(appeared ? 1 : 0)
        }
        .task {
            SoundEngine.shared.milestone()
            Haptics.success()
            withAnimation(.spring(response: 0.45, dampingFraction: 0.6)) { appeared = true }
            try? await Task.sleep(for: .seconds(2.2))
            withAnimation(.easeIn(duration: 0.25)) { appeared = false }
            try? await Task.sleep(for: .seconds(0.3))
            onDone()
        }
    }
}
