package com.cbgm.sparrow.feature.onboarding.device

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.AVFAudio.AVAudioSession
import platform.AVFoundation.AVCaptureDevice
import platform.AVFoundation.AVMediaTypeVideo
import platform.AVFoundation.requestAccessForMediaType
import platform.Contacts.CNAuthorizationStatusAuthorized
import platform.Contacts.CNAuthorizationStatusLimited
import platform.Contacts.CNContactStore
import platform.Contacts.CNEntityType
import platform.UserNotifications.UNAuthorizationOptionAlert
import platform.UserNotifications.UNAuthorizationOptionBadge
import platform.UserNotifications.UNAuthorizationOptionSound
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.coroutines.resume

/**
 * Asks iOS for the same permissions as Android, one after the other (iOS shows one dialog at a time). iOS lets no app
 * read the phone's own number, so that one is never granted.
 */
@Composable
actual fun OnboardingPermissionRequester(
    requestId: Int,
    onResult: (PermissionRequestResult) -> Unit
) {
    val currentOnResult by rememberUpdatedState(onResult)
    LaunchedEffect(requestId) {
        if (requestId > 0) {
            currentOnResult(
                PermissionRequestResult(
                    contactsGranted = requestContacts(),
                    cameraGranted = requestCamera(),
                    audioGranted = requestMicrophone(),
                    notificationsGranted = requestNotifications(),
                    phoneNumberGranted = false
                )
            )
        }
    }
}

// Limited access (iOS 18: the contacts the user picked) counts as granted, so the status decides, not the flag.
private suspend fun requestContacts(): Boolean {
    suspendCancellableCoroutine { continuation ->
        CNContactStore().requestAccessForEntityType(CNEntityType.CNEntityTypeContacts) { _, _ -> continuation.resume(Unit) }
    }
    return when (CNContactStore.authorizationStatusForEntityType(CNEntityType.CNEntityTypeContacts)) {
        CNAuthorizationStatusAuthorized, CNAuthorizationStatusLimited -> true
        else -> false
    }
}

private suspend fun requestCamera(): Boolean =
    suspendCancellableCoroutine { continuation ->
        AVCaptureDevice.requestAccessForMediaType(AVMediaTypeVideo) { granted -> continuation.resume(granted) }
    }

private suspend fun requestMicrophone(): Boolean =
    suspendCancellableCoroutine { continuation ->
        AVAudioSession.sharedInstance().requestRecordPermission { granted -> continuation.resume(granted) }
    }

private suspend fun requestNotifications(): Boolean =
    suspendCancellableCoroutine { continuation ->
        UNUserNotificationCenter.currentNotificationCenter().requestAuthorizationWithOptions(
            UNAuthorizationOptionAlert or UNAuthorizationOptionSound or UNAuthorizationOptionBadge
        ) { granted, _ -> continuation.resume(granted) }
    }

@Composable
actual fun AutomaticPhoneNumberReader(
    requestId: Int,
    enabled: Boolean,
    onResult: (AutomaticPhoneNumberResult) -> Unit
) {
    LaunchedEffect(requestId, enabled) {
        if (enabled && requestId > 0) onResult(AutomaticPhoneNumberResult.Unavailable)
    }
}
