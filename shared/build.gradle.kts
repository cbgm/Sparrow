import com.codingfeline.buildkonfig.compiler.FieldSpec.Type.STRING
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.sparrow.kmp.compose.feature)
    alias(libs.plugins.sparrow.kmp.serialization)
    alias(libs.plugins.buildkonfig)
    alias(libs.plugins.sparrow.properties)
}

buildkonfig {
    packageName = "com.cbgm.sparrow"

    defaultConfigs {
        buildConfigField(
            STRING,
            "CONTROL_PLANE_DIRECTORY_URL",
            localProperties.get(
                key = "CONTROL_PLANE_DIRECTORY_URL",
                defaultValue = ""
            ),
            const = true
        )
        // The app's Firebase project for the phone sign-in (no google-services.json).
        buildConfigField(STRING, "FIREBASE_APP_ID", localProperties.get(key = "FIREBASE_APP_ID", defaultValue = ""), const = true)
        buildConfigField(STRING, "FIREBASE_API_KEY", localProperties.get(key = "FIREBASE_API_KEY", defaultValue = ""), const = true)
        // The iOS app is its own app in the same Firebase project (bundle ID com.cbgm.sparrow.Sparrow).
        buildConfigField(
            STRING,
            "FIREBASE_IOS_APP_ID",
            localProperties.get(key = "FIREBASE_IOS_APP_ID", defaultValue = ""),
            const = true
        )
        buildConfigField(
            STRING,
            "FIREBASE_IOS_API_KEY",
            localProperties.get(key = "FIREBASE_IOS_API_KEY", defaultValue = ""),
            const = true
        )
        buildConfigField(
            STRING,
            "FIREBASE_PROJECT_ID",
            localProperties.get(key = "FIREBASE_PROJECT_ID", defaultValue = ""),
            const = true
        )
        // Debug builds only: Firebase test mode with this SMS code, shown as a test notification.
        buildConfigField(
            STRING,
            "DEBUG_SMS_CODE",
            localProperties.get(
                key = "DEBUG_SMS_CODE",
                defaultValue = ""
            ),
            const = true
        )
    }

    defaultConfigs("release") {
        buildConfigField(
            STRING,
            "CONTROL_PLANE_DIRECTORY_URL",
            localProperties.get(
                key = "CONTROL_PLANE_RELEASE_DIRECTORY_URL",
                defaultValue = ""
            ),
            const = true
        )
        buildConfigField(STRING, "DEBUG_SMS_CODE", "", const = true)
        // The app's Firebase project for the phone sign-in (no google-services.json).
        buildConfigField(STRING, "FIREBASE_APP_ID", localProperties.get(key = "FIREBASE_APP_ID", defaultValue = ""), const = true)
        buildConfigField(STRING, "FIREBASE_API_KEY", localProperties.get(key = "FIREBASE_API_KEY", defaultValue = ""), const = true)
        // The iOS app is its own app in the same Firebase project (bundle ID com.cbgm.sparrow.Sparrow).
        buildConfigField(
            STRING,
            "FIREBASE_IOS_APP_ID",
            localProperties.get(key = "FIREBASE_IOS_APP_ID", defaultValue = ""),
            const = true
        )
        buildConfigField(
            STRING,
            "FIREBASE_IOS_API_KEY",
            localProperties.get(key = "FIREBASE_IOS_API_KEY", defaultValue = ""),
            const = true
        )
        buildConfigField(
            STRING,
            "FIREBASE_PROJECT_ID",
            localProperties.get(key = "FIREBASE_PROJECT_ID", defaultValue = ""),
            const = true
        )
    }
}

kotlin {

    android {
        namespace = "com.cbgm.sparrow.shared"

        androidResources {
            enable = true
        }
    }

    // The iOS app imports the shared code as one framework named Shared (iosApp/iosApp/ContentView.swift).
    // iOS targets exist only on a Mac (SparrowKmpLibraryPlugin), so elsewhere this configures nothing.
    targets.withType<KotlinNativeTarget>().configureEach {
        binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.util)
            implementation(projects.data.datastore)
            implementation(projects.feature.embedding)
            implementation(projects.core.crypto)
            implementation(projects.core.packet)
            implementation(projects.protocol)
            implementation(projects.core.ui)
            implementation(projects.navigation)
            implementation(projects.feature.autoreply)
            implementation(projects.feature.backup)
            implementation(projects.feature.applock)
            implementation(projects.feature.avatar)
            implementation(projects.feature.chats)
            implementation(projects.feature.attachments)
            implementation(projects.feature.contactimport)
            implementation(projects.feature.contacts)
            implementation(projects.feature.conversationorchestration.api)
            implementation(projects.feature.conversationorchestration.engine)
            implementation(projects.feature.conversationorchestration.delivery)
            implementation(projects.feature.conversationorchestration.message)
            implementation(projects.feature.conversationorchestration.groupstate)
            implementation(projects.feature.conversationorchestration.membership)
            implementation(projects.feature.conversationorchestration.lifecycle)
            implementation(projects.feature.conversationorchestration.incoming)
            implementation(projects.feature.invite)
            implementation(projects.feature.identity)
            implementation(projects.feature.media)
            implementation(projects.feature.ocr)
            implementation(projects.feature.membership)
            implementation(projects.feature.voice)
            implementation(projects.feature.linkpreview)
            implementation(projects.feature.messaging)
            implementation(projects.feature.onboarding)
            implementation(projects.feature.expenses)
            implementation(projects.feature.payment)
            implementation(projects.feature.polls)
            implementation(projects.feature.settings)
            implementation(projects.feature.search)
            implementation(projects.feature.share)
            implementation(projects.feature.safety)
            implementation(projects.feature.notification)
            implementation(projects.startup)

            implementation(libs.bundles.compose)
            implementation(libs.bundles.coroutines)
            implementation(libs.bundles.koin.compose)
            implementation(libs.bundles.serialization)

            implementation(libs.jetbrains.navigation.compose)
        }

        androidMain.dependencies {
            implementation(projects.data.database)

            implementation(libs.koin.android)
            implementation(libs.koin.androidx.workmanager)
            implementation(libs.okio)
        }

        iosMain.dependencies {
            implementation(projects.data.database)
            implementation(libs.okio)
        }

        commonTest.dependencies {
            implementation(libs.bundles.kmp.testing)
        }

        androidDeviceTest.dependencies {
            implementation(libs.bundles.android.device.testing)
        }
    }
}
