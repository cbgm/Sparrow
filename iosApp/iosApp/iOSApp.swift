import FirebaseAuth
import FirebaseCore
import SwiftUI

@main
struct iOSApp: App {
    // Firebase's phone sign-in checks that notifications reach it through the app delegate (SparrowAppDelegate.swift).
    @UIApplicationDelegateAdaptor(SparrowAppDelegate.self) private var appDelegate

    var body: some Scene {
        WindowGroup {
            ContentView()
                // The end of Firebase's reCAPTCHA check during phone verification (FirebasePhoneSignIn.swift).
                .onOpenURL { url in
                    if FirebaseApp.app() != nil {
                        _ = Auth.auth().canHandle(url)
                    }
                }
        }
    }
}