import SwiftUI
import RevenueCat

/// Small bottom card for the Remove Ads and Everything Bundle offers.
struct OfferPopup: View {
    let offer: OfferCenter.Offer

    private var isBundle: Bool { offer == .bundle }
    private var accent: Color { isBundle ? Theme.amber : Theme.coral }

    var body: some View {
        ZStack(alignment: .bottom) {
            Color.black.opacity(0.6)
                .ignoresSafeArea()
                .onTapGesture { OfferCenter.shared.decline() }
                .accessibilityHidden(true)

            ViewThatFits(in: .vertical) {
                card
                ScrollView { card }
            }
            .frame(maxWidth: 420)
            .padding(16)
        }
        .accessibilityAddTraits(.isModal)
    }

    private var card: some View {
        VStack(spacing: 10) {
            Text(isBundle ? "💎" : "🚫")
                .font(.system(size: 40))
            Text(isBundle ? "EVERYTHING BUNDLE" : "REMOVE ADS")
                .font(Theme.display(22))
                .foregroundStyle(.white)
            Text(isBundle
                 ? "All \(PackCatalog.packs.count) packs and no ads. One-time purchase."
                 : "No more ads between games, and extra lives without videos. One-time purchase.")
                .font(.system(size: 14, weight: .semibold, design: .rounded))
                .foregroundStyle(.white.opacity(0.65))
                .multilineTextAlignment(.center)
                .fixedSize(horizontal: false, vertical: true)

            Button {
                Haptics.thump()
                Task { await OfferCenter.shared.purchase() }
            } label: {
                Text("Get it for \(OfferCenter.shared.package(for: offer)?.storeProduct.localizedPriceString ?? "")")
            }
            .buttonStyle(isBundle ? .arcadePurple : .arcadeCoral)
            .disabled(StoreService.shared.isPurchasing)
            .padding(.top, 4)

            if let message = StoreService.shared.errorMessage {
                Text(message)
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .foregroundStyle(.white.opacity(0.7))
                    .multilineTextAlignment(.center)
            }

            Button("Not now") {
                Haptics.tick(heavy: false)
                OfferCenter.shared.decline()
            }
            .font(.system(size: 14, weight: .bold, design: .rounded))
            .foregroundStyle(.white.opacity(0.5))
            .frame(minHeight: 44)
        }
        .padding(.horizontal, 22)
        .padding(.top, 20)
        .padding(.bottom, 8)
        .frame(maxWidth: .infinity)
        .background(Color(hex: 0x1A1035), in: .rect(cornerRadius: 26, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 26, style: .continuous).strokeBorder(accent.opacity(0.55), lineWidth: 1.5))
    }
}
