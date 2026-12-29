import UIKit

/// A face-framed square portrait plus how much of it (from the top) shows the forehead.
nonisolated struct Portrait: Sendable {
    let image: UIImage
    let visibleFraction: Double
}

/// A look applied to the forehead photo. Both are made on the phone from the same picture.
/// Raw values keep blurred at 3 so looks saved before mirrored/closeUp were removed stay valid;
/// stale values 1 and 2 are filtered out by RotationStore.
nonisolated enum ForeheadLook: Int, CaseIterable, Sendable {
    case original = 0
    case blurred = 3
}

/// One playable round: the target celebrity, this round's look, the dealt hints,
/// four options and the portrait.
struct Round: Identifiable {
    let id = UUID()
    let celebrity: Celebrity
    let look: ForeheadLook
    /// The hints shown this round: a slice of the hint pool (hardest → easiest), or the stored hints.
    let hints: [String]
    let options: [String]
    let portrait: Portrait?
    /// Set when this round sneak peeks a pack the player doesn't own (solo modes only).
    var sneakPackID: String?

    init(celebrity: Celebrity, look: ForeheadLook, hints: [String], options: [String], portrait: Portrait?, sneakPackID: String? = nil) {
        self.celebrity = celebrity
        self.look = look
        self.hints = hints
        self.options = options
        self.portrait = portrait
        self.sneakPackID = sneakPackID
    }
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
