package com.cbgm.sparrow.device

import com.cbgm.sparrow.feature.identity.device.FirebasePhoneAuthBridge
import com.cbgm.sparrow.feature.identity.device.FirebasePhoneAuthCallback

/**
 * What the iOS app implements in Swift (FirebasePhoneSignIn.swift) with the Firebase iOS SDK; see
 * [FirebasePhoneAuthBridge] for the calls. It is declared here, in the module that makes the Shared framework, so Swift
 * sees it under this plain name; identity's own types would carry a module prefix there.
 */
interface FirebasePhoneSignIn {
    fun configure(
        appId: String,
        apiKey: String,
        projectId: String,
        testMode: Boolean
    )

    fun verifyPhoneNumber(
        phoneNumber: String,
        callback: FirebasePhoneSignInCallback
    )

    fun signIn(
        verificationId: String,
        code: String,
        callback: FirebasePhoneSignInCallback
    )
}

interface FirebasePhoneSignInCallback {
    fun onSuccess(value: String)

    fun onFailure(message: String)
}

internal fun FirebasePhoneSignIn.asPhoneAuthBridge(): FirebasePhoneAuthBridge {
    val signIn = this
    return object : FirebasePhoneAuthBridge {
        override fun configure(
            appId: String,
            apiKey: String,
            projectId: String,
            testMode: Boolean
        ) = signIn.configure(appId, apiKey, projectId, testMode)

        override fun verifyPhoneNumber(
            phoneNumber: String,
            callback: FirebasePhoneAuthCallback
        ) = signIn.verifyPhoneNumber(phoneNumber, callback.asSignInCallback())

        override fun signIn(
            verificationId: String,
            code: String,
            callback: FirebasePhoneAuthCallback
        ) = signIn.signIn(verificationId, code, callback.asSignInCallback())
    }
}

private fun FirebasePhoneAuthCallback.asSignInCallback(): FirebasePhoneSignInCallback {
    val callback = this
    return object : FirebasePhoneSignInCallback {
        override fun onSuccess(value: String) = callback.onSuccess(value)

        override fun onFailure(message: String) = callback.onFailure(message)
    }
}
