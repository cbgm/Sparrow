package com.cbgm.sparrow.feature.identity.device

/**
 * The Firebase iOS SDK's phone sign-in: Firebase has no Kotlin SDK for iOS. Swift implements it
 * (iosApp/iosApp/FirebasePhoneSignIn.swift, through the shared module's FirebasePhoneSignIn) and passes it to
 * MainViewController. Every call answers its callback exactly once.
 */
interface FirebasePhoneAuthBridge {
    /** Starts Firebase for this project once; [testMode] turns off the app check for the project's test numbers. */
    fun configure(
        appId: String,
        apiKey: String,
        projectId: String,
        testMode: Boolean
    )

    /** Sends the SMS; succeeds with the verification ID. */
    fun verifyPhoneNumber(
        phoneNumber: String,
        callback: FirebasePhoneAuthCallback
    )

    /** Signs in with the code, succeeds with the one-time ID token, and signs out right away. */
    fun signIn(
        verificationId: String,
        code: String,
        callback: FirebasePhoneAuthCallback
    )
}

interface FirebasePhoneAuthCallback {
    fun onSuccess(value: String)

    fun onFailure(message: String)
}
