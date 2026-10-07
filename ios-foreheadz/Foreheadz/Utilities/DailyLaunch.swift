import Observation

/// Remembers "open the Daily Challenge" requests (noon reminder taps) until the
/// tab UI exists to act on them, so a cold-start tap is never lost and each tap
/// opens the challenge exactly once.
@Observable
final class DailyLaunch {
    static let shared = DailyLaunch()

    private(set) var requestCount: Int = 0
    @ObservationIgnored private var handledCount: Int = 0

    func requestOpen() {
        requestCount += 1
    }

    /// Returns true once per outstanding request.
    func consume() -> Bool {
        guard requestCount > handledCount else { return false }
        handledCount = requestCount
        return true
    }
}
