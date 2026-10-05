import Foundation
import UserNotifications

/// The once-a-day "today's face is live" local notification and its permission flow.
/// Fires at 9:00 AM local time, every day, and taps open the challenge.
@MainActor
enum DailyReminder {
    static let notificationID = "daily.challenge.reminder"
    static let fireHour = 9

    /// Asks for permission once, right after the first daily is finished.
    static func promptAfterFirstPlayIfNeeded() async {
        let store = DailyStore.shared
        guard !store.remindersAsked else { return }
        store.setRemindersAsked()
        guard await requestAuthorization() else { return }
        store.setRemindersEnabled(true)
        await schedule()
    }

    /// The bell: turns the 9 AM reminder on or off (asking permission when needed).
    static func setEnabled(_ on: Bool) async {
        let store = DailyStore.shared
        store.setRemindersAsked()
        guard on else {
            store.setRemindersEnabled(false)
            UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [notificationID])
            return
        }
        guard await requestAuthorization() else {
            store.setRemindersEnabled(false)
            return
        }
        store.setRemindersEnabled(true)
        await schedule()
    }

    /// Re-applies the saved preference at launch (idempotent).
    static func sync() async {
        let store = DailyStore.shared
        guard store.remindersEnabled else {
            UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [notificationID])
            return
        }
        let status = await UNUserNotificationCenter.current().notificationSettings().authorizationStatus
        guard status == .authorized || status == .provisional else { return }
        await schedule()
    }

    private static func requestAuthorization() async -> Bool {
        (try? await UNUserNotificationCenter.current()
            .requestAuthorization(options: [.alert, .sound, .badge])) ?? false
    }

    private static func schedule() async {
        let content = UNMutableNotificationContent()
        content.title = "Today's face is live"
        content.body = "Seven seconds, one guess — can you name today's forehead?"
        content.sound = .default

        var components = DateComponents()
        components.hour = fireHour
        let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: true)
        let request = UNNotificationRequest(identifier: notificationID, content: content, trigger: trigger)
        try? await UNUserNotificationCenter.current().add(request)
    }
}
