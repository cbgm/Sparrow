import FirebaseAuth
import FirebaseCore
import SwiftUI

@main
struct iOSApp: App {
    // Firebase's phone sign-in and the background check for messages (SparrowAppDelegate.swift).
    @UIApplicationDelegateAdaptor(SparrowAppDelegate.self) private var appDelegate
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            ContentView()
                // While Sparrow is closed, iOS wakes it now and then to check for messages (SparrowAppDelegate.swift).
                .onChange(of: scenePhase) { _, phase in
                    if phase == .background {
                        SparrowAppDelegate.scheduleMessageCheck()
                    }
                }
                // A file another app opened in Sparrow ("Open in Sparrow", Info.plist: CFBundleDocumentTypes), or the
                // end of Firebase's reCAPTCHA check during phone verification (FirebasePhoneSignIn.swift).
                .onOpenURL { url in
                    if url.isFileURL {
                        _ = IosDependencyInjectionKt.handleOpenedFile(url: url.absoluteString)
                    } else if FirebaseApp.app() != nil {
                        _ = Auth.auth().canHandle(url)
                    }
                }
        }
    }
}