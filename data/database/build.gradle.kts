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
        }

        androidMain.dependencies {
            implementation(libs.koin.android)
            implementation(libs.sqlcipher.android)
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
