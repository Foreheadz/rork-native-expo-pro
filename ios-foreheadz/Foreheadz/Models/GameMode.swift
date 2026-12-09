import SwiftUI

/// Single-player game modes, mirroring the web source rules.
nonisolated enum GameMode: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case infinite
    case beatTheClock = "beat_the_clock"
    case gauntlet

    var id: String { rawValue }

    var label: String {
        switch self {
        case .infinite: "Infinite"
        case .beatTheClock: "Beat the Clock"
        case .gauntlet: "Gauntlet"
        }
    }

    var emoji: String {
        switch self {
        case .infinite: "∞"
        case .beatTheClock: "⏱️"
        case .gauntlet: "⚔️"
        }
    }

    var subtitle: String {
        switch self {
        case .infinite: "3 lives, play forever"
        case .beatTheClock: "Race the clock, don't die"
        case .gauntlet: "30 celebs, no hints, 3 lives"
        }
    }

    var colors: [Color] {
        switch self {
        case .infinite: [Color(hex: 0x06B6D4), Color(hex: 0x3B82F6)]
        case .beatTheClock: [Color(hex: 0xF43F5E), Color(hex: 0xDC2626)]
        case .gauntlet: [Color(hex: 0xF97316), Color(hex: 0xF59E0B)]
        }
    }

    /// Seconds per celebrity (or starting clock for Beat the Clock).
    var roundTime: Int {
        switch self {
        case .infinite: 10
        case .beatTheClock: 30
        case .gauntlet: 8
        }
    }

    var maxRounds: Int? { self == .gauntlet ? 30 : nil }
    /// Only these solo modes deal a "sneak peek" round from an unowned pack;
    /// the Daily is one shared puzzle and Gauntlet/Head to Head shouldn't pitch.
    var allowsSneakPeeks: Bool { self == .infinite || self == .beatTheClock }
    var usesLives: Bool { self != .beatTheClock }
    var urgentThreshold: Int { self == .beatTheClock ? 8 : 3 }
    var hapticThreshold: Int { self == .beatTheClock ? 10 : 3 }
}
