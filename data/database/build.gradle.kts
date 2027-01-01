plugins {
    alias(libs.plugins.sparrow.kmp.room)
    alias(libs.plugins.sparrow.kmp.testing)
}

kotlin {
    android {
        namespace = "com.cbgm.sparrow.data.database"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.util)
            implementation(projects.protocol)

            implementation(libs.bundles.coroutines)
            implementation(libs.androidx.room.runtime)
            implementation(libs.androidx.sqlite)
            implementation(libs.bundles.koin.core)
        }

        androidMain.dependencies {
            implementation(libs.koin.android)
            implementation(libs.sqlcipher.android)
            implementation(libs.okio)
        }

        // SQLCipher itself is linked by the iOS app (iosApp); the framework driver uses whatever SQLite the app links.
        iosMain.dependencies {
            implementation(projects.core.crypto)
            implementation(libs.androidx.sqlite.framework)
            implementation(libs.okio)
        }

        commonTest.dependencies {
            implementation(libs.bundles.kmp.testing)
        }

        androidDeviceTest.dependencies {
            implementation(libs.bundles.android.device.testing)
            implementation(libs.androidx.sqlite.bundled)
        }
    }
}
