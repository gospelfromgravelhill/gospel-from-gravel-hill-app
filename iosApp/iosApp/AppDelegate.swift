// The Gospel from Gravel Hill - iPhone app.
// The screens and most of the app are shared with the Android app (../../shared).
// Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/

import BackgroundTasks
import Shared
import UIKit
import UserNotifications

@main
final class AppDelegate: UIResponder, UIApplicationDelegate, UNUserNotificationCenterDelegate {

    var window: UIWindow?
    private let bridge = AppBridge()

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]?
    ) -> Bool {
        // Background refresh for new content alerts. Must be registered before launch finishes.
        BGTaskScheduler.shared.register(forTaskWithIdentifier: AppBridge.refreshTaskId, using: nil) { task in
            guard let refresh = task as? BGAppRefreshTask else {
                task.setTaskCompleted(success: false)
                return
            }
            self.handleRefresh(refresh)
        }
        UNUserNotificationCenter.current().delegate = self

        IosEntryKt.startApp(bridge: bridge)

        let host = HostViewController(content: IosEntryKt.MainViewController())
        bridge.host = host
        let window = UIWindow(frame: UIScreen.main.bounds)
        window.rootViewController = host
        window.makeKeyAndVisible()
        self.window = window
        return true
    }

    func applicationDidBecomeActive(_ application: UIApplication) {
        bridge.refreshNotificationStatus()
        IosEntryKt.appBecameActive()
    }

    func applicationDidEnterBackground(_ application: UIApplication) {
        bridge.scheduleBackgroundCheckIfOn()
    }

    // Show the new content notice even while the app is open.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .list, .sound])
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        completionHandler()
    }

    private func handleRefresh(_ task: BGAppRefreshTask) {
        // Ask for the next check first, so checks keep coming.
        bridge.scheduleBackgroundCheckIfOn()
        let finisher = TaskFinisher(task: task)
        task.expirationHandler = { finisher.finish(false) }
        IosEntryKt.runBackgroundContentCheck(done: BoolCallback { ok in finisher.finish(ok) })
    }
}

/// Makes sure a background task is marked finished only once.
private final class TaskFinisher {
    private let task: BGTask
    private let lock = NSLock()
    private var finished = false

    init(task: BGTask) {
        self.task = task
    }

    func finish(_ success: Bool) {
        lock.lock()
        defer { lock.unlock() }
        if finished { return }
        finished = true
        task.setTaskCompleted(success: success)
    }
}

/// Passes a yes or no answer to the shared code.
final class BoolCallback: NSObject, IosBoolCallback {
    private let block: (Bool) -> Void

    init(_ block: @escaping (Bool) -> Void) {
        self.block = block
    }

    func done(value: Bool) {
        block(value)
    }
}
