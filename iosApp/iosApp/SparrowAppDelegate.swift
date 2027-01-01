import BackgroundTasks
import FirebaseAuth
import FirebaseCore
import Shared
import UIKit

/// The app delegate. Two jobs:
/// - Firebase's phone sign-in: before every SMS, Firebase checks that remote notifications reach it by handing a test
///   notification to the app delegate; SwiftUI's own delegate drops it, and Firebase then refuses to send the code
///   ("notification not forwarded") without even trying the reCAPTCHA check. Without push (a free Apple ID has none)
///   Firebase then uses the reCAPTCHA page.
/// - The background check for messages: iOS has no background service, so Sparrow asks iOS to wake it now and then
///   (Background App Refresh). iOS alone decides when, and never after the app was swiped away.
final class SparrowAppDelegate: NSObject, UIApplicationDelegate {
    static let messageCheckTaskId = "com.cbgm.sparrow.message-check"

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        // iOS requires the handler before launching ends.
        BGTaskScheduler.shared.register(forTaskWithIdentifier: Self.messageCheckTaskId, using: nil) { task in
            guard let refresh = task as? BGAppRefreshTask else {
                task.setTaskCompleted(success: false)
                return
            }
            Self.checkForMessages(refresh)
        }
        return true
    }

    /// Asks iOS for the next check, at the earliest in 15 minutes; called when Sparrow goes to the background.
    static func scheduleMessageCheck() {
        let request = BGAppRefreshTaskRequest(identifier: messageCheckTaskId)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 15 * 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    private static func checkForMessages(_ task: BGAppRefreshTask) {
        scheduleMessageCheck()
        var finished = false
        let finish: (Bool) -> Void = { success in
            DispatchQueue.main.async {
                guard !finished else { return }
                finished = true
                task.setTaskCompleted(success: success)
            }
        }
        task.expirationHandler = { finish(false) }
        BackgroundMessageCheckKt.checkForMessagesInBackground(
            phoneSignIn: FirebaseSdkPhoneSignIn.shared,
            textEmbedding: MediaPipeTextEmbedding.shared
        ) { error in
            finish(error == nil)
        }
    }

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
