import UIKit

/// A face-framed square portrait plus how much of it (from the top) shows the forehead.
nonisolated struct Portrait: Sendable {
    let image: UIImage
    let visibleFraction: Double
}

/// One playable round: the target celebrity, four options and the portrait.
struct Round: Identifiable {
    let id = UUID()
    let celebrity: Celebrity
    let options: [String]
    let portrait: Portrait?
}

/// Full-screen feedback after an answer (name only — the face never leaks).
struct AnswerFlash: Identifiable, Equatable {
    enum Kind { case correct, wrong, timeout }
    let id = UUID()
    let kind: Kind
    let name: String
    let points: Int

    static func == (lhs: AnswerFlash, rhs: AnswerFlash) -> Bool { lhs.id == rhs.id }
}

struct StreakMilestone: Identifiable, Equatable {
    let id = UUID()
    let streak: Int
    let bonus: Int

    static let bonuses: [Int: Int] = [3: 50, 5: 100, 7: 150]
}
