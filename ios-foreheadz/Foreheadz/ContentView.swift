import SwiftUI
import UIKit

struct ContentView: View {
    @State private var router = Router()
    @State private var store = ScoreStore()
    @State private var daily = DailyChallengeService.shared
    @State private var launch = DailyLaunch.shared
    @Environment(\.scenePhase) private var scenePhase
    @State private var incomingShare: IncomingForehead?

    init() {
        UITabBarItem.appearance().badgeColor = UIColor(Theme.amber)
    }

    var body: some View {
        @Bindable var router = router
        TabView(selection: $router.tab) {
            NavigationStack(path: $router.homePath) {
                HomeView()
                    .navigationDestination(for: AppRoute.self) { destination($0) }
            }
            .tint(.white)
            .tabItem { Label("Home", systemImage: "house.fill") }
            .tag(Router.Tab.home)

            NavigationStack(path: $router.dailyPath) {
                DailyTabView()
                    .navigationDestination(for: AppRoute.self) { destination($0) }
            }
            .tint(.white)
            .tabItem { Label("Daily", systemImage: "bolt.fill") }
            .tag(Router.Tab.daily)
            .badge(daily.hasPlayedToday ? nil : Text("●"))

            NavigationStack {
                StoreView()
            }
            .tint(.white)
            .tabItem { Label("Store", systemImage: "cart.fill") }
            .tag(Router.Tab.store)

            NavigationStack {
                LeaderboardView()
            }
            .tint(.white)
            .tabItem { Label("Leaderboard", systemImage: "trophy.fill") }
            .tag(Router.Tab.leaderboard)
        }
        .tint(Theme.amber)
        .environment(router)
        .environment(store)
        .preferredColorScheme(.dark)
        .tvModeToast()
        .onAppear { ExternalDisplayMonitor.shared.refresh() }
        .task { await AdsService.shared.initialize() }
        .task { await openDailyIfRequested() }
        .task { await WorldBoardService.shared.flush() }
        .onChange(of: scenePhase) { _, phase in
            // Sends Daily scores saved while offline.
            if phase == .active { Task { await WorldBoardService.shared.flush() } }
        }
        .onChange(of: launch.requestCount) { _, _ in
            Task { await openDailyIfRequested() }
        }
        .onOpenURL { url in
            // A Foreheadz file tapped in AirDrop, Messages or Files.
            guard url.pathExtension.lowercased() == ForeheadShare.fileExtension,
                  let shared = ForeheadShare.read(from: url) else { return }
            incomingShare = IncomingForehead(item: shared.item, photo: shared.photo)
        }
        .sheet(item: $incomingShare) { incoming in
            ForeheadImportView(item: incoming.item, photo: incoming.photo) {
                _ = CustomForeheadStore.shared.save(incoming.item, photo: incoming.photo)
                incomingShare = nil
            } onCancel: {
                incomingShare = nil
            }
        }
    }

    /// A forehead sent by someone else, awaiting the player's confirmation.
    private struct IncomingForehead: Identifiable {
        let id = UUID()
        let item: CustomForehead
        let photo: UIImage
    }

    /// Acts on a remembered reminder tap once the tabs are on screen.
    private func openDailyIfRequested() async {
        guard launch.consume() else { return }
        daily.revalidate()
        router.tab = .daily
        // Let the Daily tab's stack attach before pushing into it.
        try? await Task.sleep(for: .milliseconds(150))
        router.openDaily(hasPlayedToday: daily.hasPlayedToday)
    }

    /// Pushed screens are always full-screen: the tab bar hides for games, setups and TV pushes.
    @ViewBuilder
    private func destination(_ route: AppRoute) -> some View {
        switch route {
        case .soloSetup:
            SoloSetupView().toolbar(.hidden, for: .tabBar)
        case let .soloGame(mode, playerName):
            SoloGameView(mode: mode, playerName: playerName)
                .toolbar(.hidden, for: .tabBar)
        case .teamSetup:
            TeamSetupView().toolbar(.hidden, for: .tabBar)
        case let .teamGame(team1, team2, rounds):
            TeamGameView(team1: team1, team2: team2, rounds: rounds)
                .toolbar(.hidden, for: .tabBar)
        case .leaderboard:
            LeaderboardView().toolbar(.hidden, for: .tabBar)
        case .store:
            StoreView().toolbar(.hidden, for: .tabBar)
        case .dailyGame:
            DailyGameView().toolbar(.hidden, for: .tabBar)
        case .dailyResult:
            DailyResultRouteView().toolbar(.hidden, for: .tabBar)
        case .myForeheadz:
            MyForeheadzView().toolbar(.hidden, for: .tabBar)
        }
    }
}

#Preview {
    ContentView()
}
