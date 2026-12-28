package com.cbgm.sparrow.feature.identity.data.repository

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.device.FirebasePhoneAuthBridge
import com.cbgm.sparrow.feature.identity.device.FirebasePhoneAuthCallback
import com.cbgm.sparrow.feature.identity.domain.model.PhoneVerificationStep
import com.cbgm.sparrow.feature.identity.domain.repository.PhoneVerificationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Firebase SMS verification on iOS, through the Firebase iOS SDK ([phoneAuth]). Like on Android, the app signs in only
 * to obtain the one-time token for the Control Plane and signs out right away. With [testSmsCode] (debug builds with
 * DEBUG_SMS_CODE) Firebase test mode is used: no app check for its test numbers, and the test code counts as read from
 * the SMS. Without [firebaseProject] phone verification fails with a message instead of starting Firebase.
 */
class IosPhoneVerificationRepository(
    private val phoneAuth: FirebasePhoneAuthBridge,
    private val firebaseProject: FirebaseProject?,
    private val testSmsCode: String?
) : PhoneVerificationRepository {
    private val logger = SparrowLog.withTag("PhoneVerification")
    private val configuration = Mutex()
    private var configured = false
    override val isTestMode: Boolean = testSmsCode != null

    override fun sendCode(phoneNumber: String): Flow<Result<PhoneVerificationStep>> =
        flow {
            configure()
            val verificationId = call { callback -> phoneAuth.verifyPhoneNumber(phoneNumber, callback) }
            emit(PhoneVerificationStep.CodeSent(verificationId))
            // Test mode: the code counts as read from the SMS, as Android's auto-retrieval does it.
            testSmsCode?.let { code ->
                emit(PhoneVerificationStep.CodeReceived(code))
                emit(PhoneVerificationStep.Verified(token = signIn(verificationId, code)))
            }
        }.map { step -> Result.success(step) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(Result.failure(error))
            }

    override suspend fun confirmCode(
        verificationId: String,
        code: String
    ): Result<String> = safeSuspendCall(logFailure = false) {
        configure()
        signIn(verificationId, code)
    }

    private suspend fun signIn(verificationId: String, code: String): String =
        call { callback -> phoneAuth.signIn(verificationId, code, callback) }

    // The project and app IDs are not secret; they show which Firebase project the requests go to.
    private suspend fun configure() {
        configuration.withLock {
            if (configured) return
            val project = checkNotNull(firebaseProject) { "Phone verification is not set up in this build" }
            logger.info { "Firebase project ${project.projectId}, app ${project.appId}" }
            phoneAuth.configure(
                appId = project.appId,
                apiKey = project.apiKey,
                projectId = project.projectId,
                testMode = isTestMode
            )
            configured = true
        }
    }

    private suspend fun call(start: (FirebasePhoneAuthCallback) -> Unit): String =
        suspendCancellableCoroutine { continuation ->
            start(
                object : FirebasePhoneAuthCallback {
                    override fun onSuccess(value: String) {
                        if (continuation.isActive) continuation.resume(value)
                    }

                    override fun onFailure(message: String) {
                        if (continuation.isActive) continuation.resumeWithException(IllegalStateException(message))
                    }
                }
            )
        }
}
