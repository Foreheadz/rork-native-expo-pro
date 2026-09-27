import UIKit

enum Haptics {
    static func success() { UINotificationFeedbackGenerator().notificationOccurred(.success) }
    static func error() { UINotificationFeedbackGenerator().notificationOccurred(.error) }
    static func warning() { UINotificationFeedbackGenerator().notificationOccurred(.warning) }
    static func tick(heavy: Bool) { UIImpactFeedbackGenerator(style: heavy ? .heavy : .light).impactOccurred() }
    static func tap() { UISelectionFeedbackGenerator().selectionChanged() }
    static func thump() { UIImpactFeedbackGenerator(style: .rigid).impactOccurred(intensity: 0.9) }
}
