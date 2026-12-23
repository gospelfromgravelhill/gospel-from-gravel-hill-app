// The Gospel from Gravel Hill - the app's window.
// Apps built with Apple's newer tools must start their window here (Apple Technote TN3187).
// Built and maintained by From Gravel Hill Enterprises - https://fromgravelhill.ca/

import Shared
import UIKit

final class SceneDelegate: UIResponder, UIWindowSceneDelegate {

    var window: UIWindow?

    private var bridge: AppBridge? {
        (UIApplication.shared.delegate as? AppDelegate)?.bridge
    }

    func scene(
        _ scene: UIScene,
        willConnectTo session: UISceneSession,
        options connectionOptions: UIScene.ConnectionOptions
    ) {
        guard let windowScene = scene as? UIWindowScene else { return }
        let host = HostViewController(content: IosEntryKt.MainViewController())
        bridge?.host = host
        let window = UIWindow(windowScene: windowScene)
        window.rootViewController = host
        window.makeKeyAndVisible()
        self.window = window
    }

    func sceneDidBecomeActive(_ scene: UIScene) {
        bridge?.refreshNotificationStatus()
        IosEntryKt.appBecameActive()
    }

    func sceneDidEnterBackground(_ scene: UIScene) {
        bridge?.scheduleBackgroundCheckIfOn()
    }
}
