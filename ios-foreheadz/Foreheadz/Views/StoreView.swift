import SwiftUI
import RevenueCat

/// In-app store: Remove Ads + celebrity packs, all one-time purchases.
struct StoreView: View {
    @State private var store = StoreService.shared
    @Environment(\.scenePhase) private var scenePhase
    @State private var confirmReset = false
    @State private var resetFeedback: String?

    var body: some View {
        ZStack {
            GameBackground()
            ScrollView {
                VStack(spacing: 20) {
                    VStack(spacing: 6) {
                        Text("STORE")
                            .font(Theme.display(36))
                            .tracking(2)
                            .foregroundStyle(Theme.titleGradient)
                            .shadow(color: Theme.purple.opacity(0.8), radius: 20)
                        Text("One-time purchases · yours forever")
                            .font(.system(size: 12, weight: .heavy, design: .rounded))
                            .tracking(1.5)
                            .textCase(.uppercase)
                            .foregroundStyle(.white.opacity(0.4))
                    }
                    .padding(.top, 8)

                    rosterBanner

                    if let current = store.offerings?.current {
                        bundleCard(in: current)
                        removeAdsCard(in: current)
                        packGrid(in: current)
                    } else if store.isLoadingOfferings {
                        ProgressView()
                            .tint(.white)
                            .padding(.top, 80)
                    } else {
                        unavailable
                    }

                    restoreSection
                }
                .padding(.horizontal, 18)
                .padding(.bottom, 30)
                .frame(maxWidth: 480)
                .frame(maxWidth: .infinity)
            }
            .scrollIndicators(.hidden)
        }
        .navigationBarTitleDisplayMode(.inline)
        .toolbarBackground(.hidden, for: .navigationBar)
        .task {
            if store.offerings?.current == nil { await store.loadOfferings() }
        }
        .onChange(of: scenePhase) { _, phase in
            guard phase == .active, store.offerings?.current == nil else { return }
            Task { await store.loadOfferings() }
        }
        .alert("Store", isPresented: .init(
            get: { store.errorMessage != nil },
            set: { if !$0 { store.errorMessage = nil } }
        )) {
            Button("OK") { store.errorMessage = nil }
        } message: {
            Text(store.errorMessage ?? "")
        }
    }

    // MARK: - Roster Banner

    private var rosterBanner: some View {
        let unlocked = store.unlockedCount
        let total = store.rosterCount
        return HStack(spacing: 12) {
            Image("Logo")
                .resizable()
                .aspectRatio(contentMode: .fill)
                .frame(width: 44, height: 44)
                .clipShape(.rect(cornerRadius: 12, style: .continuous))
                .overlay(RoundedRectangle(cornerRadius: 12, style: .continuous).strokeBorder(Theme.emerald.opacity(0.5), lineWidth: 1))
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 2) {
                Text("\(unlocked) of \(total) foreheads unlocked")
                    .font(Theme.display(16))
                    .foregroundStyle(.white)
                Text(unlocked >= total ? "You've got the whole game" : "Buy packs to grow your game")
                    .font(.system(size: 12, weight: .bold, design: .rounded))
                    .foregroundStyle(Theme.amber.opacity(0.9))
            }
            Spacer()
        }
        .padding(14)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Theme.emerald.opacity(0.08), in: .rect(cornerRadius: 20, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 20, style: .continuous).strokeBorder(Theme.emerald.opacity(0.3)))
    }

    // MARK: - Everything Bundle

    private func bundleCard(in offering: Offering) -> some View {
        let owned = store.hasRemoveAds && store.ownedPacks.count == PackCatalog.packs.count
        return VStack(spacing: 14) {
            HStack(spacing: 12) {
                Text("💎")
                    .font(.system(size: 34))
                VStack(alignment: .leading, spacing: 3) {
                    Text("EVERYTHING BUNDLE")
                        .font(Theme.display(19))
                        .foregroundStyle(.white)
                    Text("Remove Ads + all \(PackCatalog.packs.count) packs")
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.55))
                }
                Spacer()
                Text("BEST VALUE")
                    .font(.system(size: 10, weight: .black, design: .rounded))
                    .tracking(1)
                    .foregroundStyle(.black)
                    .padding(.horizontal, 8).padding(.vertical, 5)
                    .background(Theme.amber, in: .capsule)
            }
            actionButton(owned: owned, price: priceText(for: "everything_bundle", in: offering, fallback: "$9.99"), style: .arcadePurple) {
                Task { await buy("everything_bundle", in: offering) }
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .fill(LinearGradient(colors: [Theme.purple.opacity(0.45), Color(hex: 0x4F46E5).opacity(0.35)], startPoint: .topLeading, endPoint: .bottomTrailing))
                .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(Theme.amber.opacity(0.5), lineWidth: 1.5))
                .shadow(color: Theme.purple.opacity(0.4), radius: 24)
        }
    }

    // MARK: - Remove Ads

    private func removeAdsCard(in offering: Offering) -> some View {
        VStack(spacing: 12) {
            HStack(spacing: 12) {
                Image(systemName: "eye.slash.fill")
                    .font(.system(size: 20, weight: .bold))
                    .foregroundStyle(Theme.coral)
                    .frame(width: 44, height: 44)
                    .background(Theme.coral.opacity(0.15), in: .rect(cornerRadius: 12))
                VStack(alignment: .leading, spacing: 2) {
                    Text("REMOVE ADS")
                        .font(Theme.display(17))
                        .foregroundStyle(.white)
                    Text("Play distraction-free")
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .foregroundStyle(.white.opacity(0.55))
                }
                Spacer()
            }
            benefitRow("No ads between games")
            benefitRow("Extra lives without videos (still 2 a day)")
            actionButton(owned: store.hasRemoveAds, price: priceText(for: "remove_ads", in: offering, fallback: "$3.99"), style: .arcadeCoral) {
                Task { await buy("remove_ads", in: offering) }
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background {
            RoundedRectangle(cornerRadius: 22, style: .continuous)
                .fill(LinearGradient(colors: [Theme.coral.opacity(0.38), Color(hex: 0xE11D48).opacity(0.22)], startPoint: .topLeading, endPoint: .bottomTrailing))
                .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(Theme.coral.opacity(0.5), lineWidth: 1.5))
                .shadow(color: Theme.coral.opacity(0.3), radius: 20)
        }
    }

    private func benefitRow(_ text: String) -> some View {
        HStack(spacing: 8) {
            Image(systemName: "checkmark.circle.fill")
                .font(.system(size: 13))
                .foregroundStyle(Theme.emerald)
            Text(text)
                .font(.system(size: 13, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.75))
            Spacer(minLength: 0)
        }
    }

    // MARK: - Packs

    private func packGrid(in offering: Offering) -> some View {
        VStack(alignment: .leading, spacing: 12) {
            Text("CELEBRITY PACKS")
                .font(Theme.display(17))
                .tracking(2)
                .foregroundStyle(.white.opacity(0.85))
            Text("Locked foreheads join your game the moment you buy.")
                .font(.system(size: 12, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.4))

            LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
                ForEach(PackCatalog.packs) { pack in
                    packCard(pack, offering: offering)
                }
            }
        }
    }

    private func packCard(_ pack: PackCatalog.Pack, offering: Offering) -> some View {
        let owned = store.ownedPacks.contains(pack.id)
        // Counts come from the live roster (admin feed), falling back to the bundled list offline.
        let liveCount = CelebrityCatalog.shared.memberCount(forPack: pack.id)
        let count = liveCount > 0 ? liveCount : pack.names.count
        let samples = pack.names.sorted().prefix(3).joined(separator: " · ")
        return Button {
            guard !owned else { return }
            Task { await buy(pack.id, in: offering) }
        } label: {
            VStack(spacing: 7) {
                Text(pack.emoji)
                    .font(.system(size: 38))
                Text(pack.title)
                    .font(Theme.display(14))
                    .foregroundStyle(.white)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                Text("\(count) foreheads")
                    .font(.system(size: 11, weight: .heavy, design: .rounded))
                    .tracking(0.5)
                    .textCase(.uppercase)
                    .foregroundStyle(Theme.amber.opacity(0.9))
                Text(samples)
                    .font(.system(size: 10, weight: .medium, design: .rounded))
                    .foregroundStyle(.white.opacity(0.35))
                    .lineLimit(1)
                if owned {
                    Label("Owned", systemImage: "checkmark.circle.fill")
                        .font(.system(size: 12, weight: .black, design: .rounded))
                        .foregroundStyle(Theme.emerald)
                        .padding(.top, 3)
                } else {
                    Text(priceText(for: pack.id, in: offering, fallback: "$0.99"))
                        .font(.system(size: 15, weight: .black, design: .rounded))
                        .foregroundStyle(.white)
                        .padding(.horizontal, 14).padding(.vertical, 6)
                        .background(.white.opacity(0.1), in: .capsule)
                        .padding(.top, 3)
                }
            }
            .padding(.vertical, 16).padding(.horizontal, 10)
            .frame(maxWidth: .infinity)
            .background(
                owned ? Theme.emerald.opacity(0.08) : Color.white.opacity(0.05),
                in: .rect(cornerRadius: 20, style: .continuous)
            )
            .overlay(
                RoundedRectangle(cornerRadius: 20, style: .continuous)
                    .strokeBorder(owned ? Theme.emerald.opacity(0.35) : .white.opacity(0.1))
            )
        }
        .buttonStyle(PressableStyle())
        .disabled(store.isPurchasing)
    }

    // MARK: - Shared bits

    @ViewBuilder
    private func actionButton(owned: Bool, price: String, style: ArcadeButtonStyle, action: @escaping () -> Void) -> some View {
        if owned {
            Label("Owned", systemImage: "checkmark.seal.fill")
                .font(.system(size: 15, weight: .heavy, design: .rounded))
                .foregroundStyle(Theme.emerald)
                .frame(maxWidth: .infinity)
                .frame(height: 46)
                .background(Theme.emerald.opacity(0.12), in: .rect(cornerRadius: 14))
                .overlay(RoundedRectangle(cornerRadius: 14).strokeBorder(Theme.emerald.opacity(0.4)))
        } else {
            Button(action: action) {
                HStack(spacing: 8) {
                    if store.isPurchasing { ProgressView().tint(.white) }
                    Text("Unlock · \(price)")
                }
            }
            .buttonStyle(style.height(46))
            .disabled(store.isPurchasing)
        }
    }

    private var restoreSection: some View {
        VStack(spacing: 10) {
            Button {
                Task { await store.restore() }
            } label: {
                HStack(spacing: 8) {
                    if store.isRestoring {
                        ProgressView().tint(.white.opacity(0.6))
                    } else {
                        Image(systemName: "arrow.clockwise.circle")
                    }
                    Text("Restore Purchases")
                }
                .font(.system(size: 14, weight: .bold, design: .rounded))
                .foregroundStyle(.white.opacity(0.6))
            }
            .frame(minHeight: 44)

            Text("Purchases are one-time and never expire. Remove Ads also claims extra lives instantly, no video needed.")
                .font(.system(size: 11, weight: .medium))
                .foregroundStyle(.white.opacity(0.3))
                .multilineTextAlignment(.center)

            HStack(spacing: 18) {
                Link("Terms of Use", destination: URL(string: "https://foreheadz.rork.app/terms")!)
                Link("Privacy Policy", destination: URL(string: "https://foreheadz.rork.app/privacy")!)
            }
            .font(.system(size: 12, weight: .semibold, design: .rounded))
            .foregroundStyle(.white.opacity(0.5))
            .frame(minHeight: 32)

            if store.canResetPurchases {
                resetButton
                forceAdsToggle
                sneakPeekForceToggle
                testUnitsToggle
                adsStatusLine
            }
        }
        .padding(.top, 6)
    }

    /// Shown only in debug and TestFlight builds so testers can re-buy everything.
    private var resetButton: some View {
            Button {
                confirmReset = true
            } label: {
                HStack(spacing: 6) {
                    if store.isResetting {
                        ProgressView()
                            .tint(.white.opacity(0.4))
                    } else {
                        Image(systemName: "arrow.triangle.2.circlepath")
                    }
                    Text(resetFeedback ?? "Reset Test Purchases (Testing only)")
                }
                .font(.system(size: 12, weight: .semibold, design: .rounded))
                .foregroundStyle(resetFeedback == nil ? .white.opacity(0.3) : Theme.emerald)
            }
            .frame(minHeight: 32)
            .confirmationDialog(
                "Reset test purchases?",
                isPresented: $confirmReset,
                titleVisibility: .visible
            ) {
                Button("Reset purchases", role: .destructive) {
                    Task {
                        await store.resetForTesting()
                        guard store.errorMessage == nil else { return }
                        resetFeedback = "Purchases reset ✓"
                        try? await Task.sleep(for: .seconds(2.5))
                        resetFeedback = nil
                    }
                }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("The app gets a fresh store identity and every test purchase shows as unbought again.")
            }
    }

    /// Testing-only (debug + TestFlight): serve ads even though this account owns
    /// Remove Ads, so testers can verify the live AdMob units fill.
    private var forceAdsToggle: some View {
        Toggle(isOn: Binding(
            get: { AdsService.shared.forceAdsForTesting },
            set: { AdsService.shared.setForceAdsForTesting($0) }
        )) {
            Text("Force ads while Remove Ads is owned (Testing only)")
                .font(.system(size: 12, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.3))
        }
        .tint(Theme.emerald)
        .frame(minHeight: 32)
        .padding(.horizontal, 16)
    }

    /// Testing-only (debug + TestFlight): make the next solo game deal a pack sneak peek
    /// so the game-over unlock card can be verified without waiting for the roll.
    private var sneakPeekForceToggle: some View {
        Toggle(isOn: Binding(
            get: { SneakPeekPolicy.shared.forceNextGameEnabled },
            set: { SneakPeekPolicy.shared.setForceNextGame($0) }
        )) {
            Text("Force sneak peek next game (Testing only)")
                .font(.system(size: 12, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.3))
        }
        .tint(Theme.emerald)
        .frame(minHeight: 32)
        .padding(.horizontal, 16)
    }

    /// Testing-only: swap to Google's sample ad units, which always fill. If these show,
    /// the app's ad code works and any gap is on the AdMob account side.
    private var testUnitsToggle: some View {
        Toggle(isOn: Binding(
            get: { AdsService.shared.useTestUnits },
            set: { AdsService.shared.setUseTestUnits($0) }
        )) {
            Text("Use Google test ads (Testing only)")
                .font(.system(size: 12, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.3))
        }
        .tint(Theme.emerald)
        .frame(minHeight: 32)
        .padding(.horizontal, 16)
    }

    /// Testing-only: tells the tester whether the interstitial has actually loaded,
    /// and where the frequency cap stands, so "no ad appeared" is diagnosable.
    private var adsStatusLine: some View {
        let ads = AdsService.shared
        let gamesLeft = max(0, AdConfig.interstitialEveryGames - ads.gamesSinceAd)
        return Text(gamesLeft == 0
                    ? "Interstitial: \(ads.interstitialStatus) · ad due on next game end"
                    : "Interstitial: \(ads.interstitialStatus) · \(gamesLeft) more game\(gamesLeft == 1 ? "" : "s") until an ad")
            .font(.system(size: 11, weight: .medium, design: .monospaced))
            .foregroundStyle(.white.opacity(0.35))
            .multilineTextAlignment(.center)
            .padding(.horizontal, 16)
    }

    private var unavailable: some View {
        VStack(spacing: 12) {
            Image(systemName: "wifi.exclamationmark")
                .font(.system(size: 40))
                .foregroundStyle(.white.opacity(0.3))
            Text("Couldn't load the store")
                .font(.system(size: 17, weight: .heavy, design: .rounded))
                .foregroundStyle(.white.opacity(0.7))
            Text(store.loadFailureReason ?? "Something went wrong loading the store. Try again.")
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.45))
                .multilineTextAlignment(.center)
                .padding(.horizontal, 24)
            Text("Packs you already own stay unlocked.")
                .font(.system(size: 12, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.3))
            if let details = store.loadFailureDetails {
                Text("Details: \(details)")
                    .font(.system(size: 10, weight: .medium, design: .monospaced))
                    .foregroundStyle(.white.opacity(0.25))
                    .multilineTextAlignment(.center)
                    .textSelection(.enabled)
                    .padding(.horizontal, 28)
            }
            Button("Try again") {
                Task { await store.loadOfferings() }
            }
            .font(.system(size: 15, weight: .bold, design: .rounded))
            .foregroundStyle(Theme.amber)
        }
        .padding(.top, 60)
    }

    /// Prices always use a period as the decimal separator (US style), regardless of device locale.
    private static let priceFormatter: NumberFormatter = {
        let formatter = NumberFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.numberStyle = .currency
        formatter.maximumFractionDigits = 2
        return formatter
    }()

    private func priceText(for packageID: String, in offering: Offering, fallback: String) -> String {
        guard let product = package(packageID, in: offering)?.storeProduct else { return fallback }
        Self.priceFormatter.currencyCode = product.currencyCode
        return Self.priceFormatter.string(from: product.priceDecimalNumber as NSDecimalNumber)
            ?? product.localizedPriceString
    }

    private func package(_ id: String, in offering: Offering) -> Package? {
        offering.availablePackages.first { $0.identifier == id }
    }

    private func buy(_ packageID: String, in offering: Offering) async {
        guard let pkg = package(packageID, in: offering) else {
            store.errorMessage = "This item is unavailable right now."
            return
        }
        await store.purchase(pkg)
    }
}
