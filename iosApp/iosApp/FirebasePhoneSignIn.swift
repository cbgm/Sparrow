import FirebaseAuth
import FirebaseCore
import Foundation
import Shared

/// The phone sign-in of the shared code (FirebasePhoneSignIn in the shared module), done with the Firebase iOS SDK.
/// Like on Android, the app signs in only for the one-time ID token and signs out right away.
final class FirebaseSdkPhoneSignIn: NSObject, FirebasePhoneSignIn {
    /// One for the app: the screen and the background check start the shared code with the same one.
    static let shared = FirebaseSdkPhoneSignIn()

    func configure(appId: String, apiKey: String, projectId: String, testMode: Bool) {
        onMain {
            if FirebaseApp.app() == nil {
                // The sender ID is the second part of the app ID (1:<sender ID>:ios:<hash>).
                let senderId = appId.split(separator: ":").dropFirst().first.map(String.init) ?? ""
                let options = FirebaseOptions(googleAppID: appId, gcmSenderID: senderId)
                options.apiKey = apiKey
                options.projectID = projectId
                FirebaseApp.configure(options: options)
            }
            Auth.auth().settings?.isAppVerificationDisabledForTesting = testMode
        }
    }

    func verifyPhoneNumber(phoneNumber: String, callback: FirebasePhoneSignInCallback) {
        onMain {
            // Without push notifications Firebase checks the app with a reCAPTCHA page, which returns through the
            // app's URL scheme (Info.plist, FIREBASE_URL_SCHEME; iOSApp.swift hands the link to Firebase).
            PhoneAuthProvider.provider().verifyPhoneNumber(phoneNumber, uiDelegate: nil) { verificationId, error in
                if let verificationId {
                    callback.onSuccess(value: verificationId)
                } else {
                    callback.onFailure(message: error?.localizedDescription ?? "The SMS could not be sent")
                }
            }
        }
    }

    func signIn(verificationId: String, code: String, callback: FirebasePhoneSignInCallback) {
        onMain {
            let credential = PhoneAuthProvider.provider().credential(
                withVerificationID: verificationId,
                verificationCode: code
            )
            Auth.auth().signIn(with: credential) { result, error in
                guard let user = result?.user else {
                    callback.onFailure(message: error?.localizedDescription ?? "The code could not be confirmed")
                    return
                }
                user.getIDTokenForcingRefresh(true) { token, tokenError in
                    try? Auth.auth().signOut()
                    if let token {
                        callback.onSuccess(value: token)
                    } else {
                        callback.onFailure(message: tokenError?.localizedDescription ?? "Firebase returned no sign-in token")
                    }
                }
            }
        }
    }

    // Firebase is used from the main thread; the shared code calls from its own threads.
    private func onMain(_ work: @escaping () -> Void) {
        if Thread.isMainThread {
            work()
        } else {
            DispatchQueue.main.async(execute: work)
        }
    }
}
