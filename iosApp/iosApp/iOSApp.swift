import FirebaseAuth
import FirebaseCore
import SwiftUI

@main
struct iOSApp: App {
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