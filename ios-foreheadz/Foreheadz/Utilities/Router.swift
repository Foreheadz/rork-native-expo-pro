import Observation
import SwiftUI

nonisolated enum AppRoute: Hashable, Sendable {
    case soloSetup
    case soloGame(mode: GameMode, playerName: String)
    case teamSetup
    case teamGame(team1: String, team2: String, rounds: Int)
    case leaderboard
    case store
    case dailyGame
    case dailyResult
    case myForeheadz
}

@Observable
final class Router {
    /// The four bottom tabs; each keeps its own navigation stack.
    enum Tab: Hashable { case home, daily, store, leaderboard }

    var tab: Tab = .home
    var homePath = NavigationPath()
    var dailyPath = NavigationPath()
    var storePath = NavigationPath()
    var leaderboardPath = NavigationPath()

    /// Pushes onto the active tab's stack.
    func push(_ route: AppRoute) {
        switch tab {
        case .home: homePath.append(route)
        case .daily: dailyPath.append(route)
        case .store: storePath.append(route)
        case .leaderboard: leaderboardPath.append(route)
        }
    }

    func pop() {
        switch tab {
        case .home:
            if !homePath.isEmpty { homePath.removeLast() }
        case .daily:
            if !dailyPath.isEmpty { dailyPath.removeLast() }
        case .store:
            if !storePath.isEmpty { storePath.removeLast() }
        case .leaderboard:
            if !leaderboardPath.isEmpty { leaderboardPath.removeLast() }
        }
    }

    func popToRoot() {
        switch tab {
        case .home: homePath = NavigationPath()
        case .daily: dailyPath = NavigationPath()
        case .store: storePath = NavigationPath()
        case .leaderboard: leaderboardPath = NavigationPath()
        }
    }

    /// Swaps the top screen (e.g. game over → head to head).
    func replaceTop(with route: AppRoute) {
        pop()
        push(route)
    }

    /// Jumps to the Daily tab and opens today's challenge or its result.
    func openDaily(hasPlayedToday: Bool) {
        tab = .daily
        dailyPath = NavigationPath()
        dailyPath.append(hasPlayedToday ? AppRoute.dailyResult : AppRoute.dailyGame)
    }
}
