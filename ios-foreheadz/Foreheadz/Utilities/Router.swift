import Observation

nonisolated enum AppRoute: Hashable, Sendable {
    case soloSetup
    case soloGame(mode: GameMode, playerName: String)
    case teamSetup
    case teamGame(team1: String, team2: String, rounds: Int)
    case leaderboard
    case store
    case dailyGame
    case dailyResult
}

@Observable
final class Router {
    var path: [AppRoute] = []

    func push(_ route: AppRoute) { path.append(route) }
    func pop() { if !path.isEmpty { path.removeLast() } }
    func popToRoot() { path.removeAll() }

    /// Swaps the top screen (e.g. game over → head to head).
    func replaceTop(with route: AppRoute) {
        if !path.isEmpty { path.removeLast() }
        path.append(route)
    }
}
