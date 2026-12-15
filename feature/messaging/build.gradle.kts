
val isMacOs =
    System
        .getProperty("os.name")
        .startsWith(
            prefix = "Mac",
            ignoreCase = true
        )

plugins {
    alias(libs.plugins.sparrow.kmp.serialization)
    alias(libs.plugins.sparrow.kmp.testing)
}

// The directory signing key is learned on initial, verified HTTPS bootstrap
// and pinned in persistent storage; it is never required in local.properties.

kotlin {
    android {
        namespace = "com.cbgm.sparrow.feature.messaging"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.util)
            implementation(projects.data.database)
            implementation(projects.data.datastore)
            implementation(projects.core.crypto)
            implementation(projects.protocol)

            implementation(libs.bundles.coroutines)
            implementation(libs.bundles.koin.core)
            implementation(libs.bundles.serialization)
            implementation(libs.bundles.ktor.client)
            implementation(libs.okio)
        }

        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
            implementation(libs.koin.android)
        }

        if (isMacOs) {
            iosMain.dependencies {
                implementation(libs.ktor.client.darwin)
            }
        }

        commonTest.dependencies {
            implementation(libs.bundles.kmp.testing)
            implementation(libs.ktor.client.mock)
        }

        androidDeviceTest.dependencies {
            implementation(libs.bundles.android.device.testing)
        }
    }
}
