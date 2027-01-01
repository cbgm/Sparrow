package com.cbgm.sparrow.feature.identity.data.repository

import com.cbgm.sparrow.core.util.logging.SparrowLog
import com.cbgm.sparrow.core.util.result.safeSuspendCall
import com.cbgm.sparrow.feature.identity.device.FirebasePhoneAuthBridge
import com.cbgm.sparrow.feature.identity.device.FirebasePhoneAuthCallback
import com.cbgm.sparrow.feature.identity.domain.model.PhoneVerificationStep
import com.cbgm.sparrow.feature.identity.domain.repository.PhoneVerificationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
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
internal class IosPhoneVerificationRepository(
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
            val verificationId = requestCode(phoneNumber)
            emit(PhoneVerificationStep.CodeSent(verificationId))
            // Test mode: the code counts as read from the SMS, as Android's auto-retrieval does it. It fits only
            // Firebase's test numbers; for a real number the SMS code is typed as usual, so a refusal is no failure.
            testSmsCode?.let { code ->
                val token = signInWithTestCode(verificationId, code)
                if (token != null) {
                    emit(PhoneVerificationStep.CodeReceived(code))
                    emit(PhoneVerificationStep.Verified(token = token))
                }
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

    // Right after the app starts, Firebase's first request often fails while it sets itself up (it waits for a push
    // token the app never gets, then falls back); the same request a moment later works. One quiet retry, so
    // "Verify" needs no second tap.
    private suspend fun requestCode(phoneNumber: String): String =
        try {
            call { callback -> phoneAuth.verifyPhoneNumber(phoneNumber, callback) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            logger.info { "First code request failed, retrying: ${error.message}" }
            delay(FIRST_REQUEST_RETRY_DELAY_MILLISECONDS)
            call { callback -> phoneAuth.verifyPhoneNumber(phoneNumber, callback) }
        }

    private suspend fun signIn(verificationId: String, code: String): String =
        call { callback -> phoneAuth.signIn(verificationId, code, callback) }

    private suspend fun signInWithTestCode(verificationId: String, code: String): String? =
        try {
            signIn(verificationId, code)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            logger.info { "The test code does not fit this number; the SMS code is typed instead" }
            null
        }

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

    private companion object {
        const val FIRST_REQUEST_RETRY_DELAY_MILLISECONDS = 1_500L
    }
}
