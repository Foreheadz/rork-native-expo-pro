import SwiftUI

struct ContentView: View {
    @State private var router = Router()
    @State private var store = ScoreStore()

    var body: some View {
        NavigationStack(path: $router.path) {
            HomeView()
                .navigationDestination(for: AppRoute.self) { route in
                    switch route {
                    case .soloSetup:
                        SoloSetupView()
                    case let .soloGame(mode, playerName):
                        SoloGameView(mode: mode, playerName: playerName)
                    case .teamSetup:
                        TeamSetupView()
                    case let .teamGame(team1, team2, rounds):
                        TeamGameView(team1: team1, team2: team2, rounds: rounds)
                    case .leaderboard:
                        LeaderboardView()
                    case .store:
                        StoreView()
                    case .dailyGame:
                        DailyGameView()
                    case .dailyResult:
                        DailyResultRouteView()
                    }
                }
        }
        .environment(router)
        .environment(store)
        .tint(.white)
        .preferredColorScheme(.dark)
        .tvModeToast()
        .onAppear { ExternalDisplayMonitor.shared.refresh() }
        .task { await AdsService.shared.initialize() }
        .onReceive(NotificationCenter.default.publisher(for: DailyChallengeService.openNotification)) { _ in
            DailyChallengeService.shared.revalidate()
            router.popToRoot()
            router.push(DailyChallengeService.shared.hasPlayedToday ? .dailyResult : .dailyGame)
        }
    }
}

#Preview {
    ContentView()
}
