import FirebaseAuth
import FirebaseCore
import Shared
import SwiftUI

@main
struct iOSApp: App {
    // Firebase's phone sign-in and the background check for messages (SparrowAppDelegate.swift).
    @UIApplicationDelegateAdaptor(SparrowAppDelegate.self) private var appDelegate
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            ContentView()
                // A cold start through the share extension's notification: the scene is active from the beginning.
                .onAppear {
                    ShareHandoff.receive()
                    CrashReportAlert.showIfNeeded()
                }
                // While Sparrow is closed, iOS wakes it now and then to check for messages (SparrowAppDelegate.swift).
                // When it comes to the front, it picks up what was shared through its share extension (ShareHandoff.swift).
                .onChange(of: scenePhase) { _, phase in
                    if phase == .background {
                        SparrowAppDelegate.scheduleMessageCheck()
                    } else if phase == .active {
                        ShareHandoff.receive()
                    }
                }
                // The share extension opening Sparrow (ShareExtension/ShareViewController.swift), a file another app
                // opened in Sparrow ("Open in Sparrow", Info.plist: CFBundleDocumentTypes), or the end of Firebase's
                // reCAPTCHA check during phone verification (FirebasePhoneSignIn.swift).
                .onOpenURL { url in
                    if url.scheme == "sparrow-share" {
                        ShareHandoff.receive(expectingItems: true)
                    } else if url.isFileURL {
                        ShareHandoff.receiveOpened(url)
                    } else if FirebaseApp.app() != nil {
                        _ = Auth.auth().canHandle(url)
                    }
                }
        }
    }
}