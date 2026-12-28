import UIKit
import FirebaseCore
import FirebaseAuth

/// The app delegate Firebase's phone sign-in needs. Before every SMS, Firebase checks that remote notifications reach
/// it by handing a test notification to the app delegate; SwiftUI's own delegate drops it, and Firebase then refuses to
/// send the code ("notification not forwarded") without even trying the reCAPTCHA check. Without push (a free Apple ID
/// has none) Firebase then uses the reCAPTCHA page.
final class SparrowAppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken deviceToken: Data) {
        guard FirebaseApp.app() != nil else { return }
        Auth.auth().setAPNSToken(deviceToken, type: .unknown)
    }

    func application(
        _ application: UIApplication,
        didReceiveRemoteNotification userInfo: [AnyHashable: Any],
        fetchCompletionHandler completionHandler: @escaping (UIBackgroundFetchResult) -> Void
    ) {
        if FirebaseApp.app() != nil, Auth.auth().canHandleNotification(userInfo) {
            completionHandler(.noData)
            return
        }
        completionHandler(.newData)
    }
}
