package com.cbgm.sparrow.feature.identity.di

import com.cbgm.sparrow.data.datastore.DeviceBoundPreferenceKeys
import com.cbgm.sparrow.feature.identity.data.repository.FirebaseProject
import com.cbgm.sparrow.feature.identity.data.repository.IosPhoneVerificationRepository
import com.cbgm.sparrow.feature.identity.device.FirebasePhoneAuthBridge
import com.cbgm.sparrow.feature.identity.device.IosPrivateKeyStorage
import com.cbgm.sparrow.feature.identity.device.PrivateKeyStorage
import com.cbgm.sparrow.feature.identity.domain.repository.PhoneVerificationRepository
import org.koin.dsl.binds
import org.koin.dsl.module

/** The iOS counterpart of androidIdentityStorageModule; [phoneAuth] is the Firebase iOS SDK's phone sign-in. */
fun iosIdentityStorageModule(phoneAuth: FirebasePhoneAuthBridge) =
    module {
        single {
            IosPrivateKeyStorage(dataStore = get())
        } binds arrayOf(PrivateKeyStorage::class, DeviceBoundPreferenceKeys::class)
        single<PhoneVerificationRepository> {
            IosPhoneVerificationRepository(
                phoneAuth = phoneAuth,
                firebaseProject =
                    FirebaseProject.of(
                        appId = getPropertyOrNull<String>(FIREBASE_APP_ID_PROPERTY),
                        apiKey = getPropertyOrNull<String>(FIREBASE_API_KEY_PROPERTY),
                        projectId = getPropertyOrNull<String>(FIREBASE_PROJECT_ID_PROPERTY)
                    ),
                testSmsCode = getPropertyOrNull<String>(DEBUG_SMS_CODE_PROPERTY)?.takeIf(String::isNotBlank)
            )
        }
    }
