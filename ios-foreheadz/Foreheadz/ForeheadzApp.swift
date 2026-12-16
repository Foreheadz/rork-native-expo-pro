//
//  ForeheadzApp.swift
//  Foreheadz
//
//  Created by Rork on September 27, 2026.
//

import SwiftUI
import RevenueCat

@main
struct ForeheadzApp: App {
    @UIApplicationDelegateAdaptor(AppDelegate.self) private var appDelegate

    init() {
        // Configure RevenueCat once at launch: Test Store while developing, App Store for release.
        #if DEBUG
        Purchases.logLevel = .warn
        let apiKey = Config.EXPO_PUBLIC_REVENUECAT_TEST_API_KEY
        #else
        let apiKey = Config.EXPO_PUBLIC_REVENUECAT_IOS_API_KEY
        #endif
        guard !apiKey.isEmpty else {
            print("Store: RevenueCat API key missing; store disabled")
            return
        }
        Purchases.configure(withAPIKey: apiKey)
        StoreService.shared.start()
    }

    var body: some Scene {
        WindowGroup {
            ContentView()
                // A Foreheadz file opened from AirDrop, Messages, Mail or Files, including on
                // a cold launch. The inbox holds it until the Add sheet can show.
                .onOpenURL { url in ShareInbox.shared.receive(url) }
        }
    }
}
