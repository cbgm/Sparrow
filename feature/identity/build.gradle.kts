plugins {
    alias(libs.plugins.sparrow.kmp.compose.feature)
}

kotlin {
    android {
        namespace = "com.cbgm.sparrow.feature.identity"

        androidResources {
            enable = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.util)
            implementation(projects.data.datastore)
            implementation(projects.data.database)
            implementation(projects.core.crypto)
            implementation(libs.libsodium)
            implementation(projects.core.packet)
            implementation(projects.protocol)
            implementation(projects.feature.messaging)
            implementation(projects.feature.media)
            implementation(projects.core.ui)
            implementation(projects.feature.avatar)

            implementation(libs.bundles.compose)
            implementation(libs.bundles.coroutines)
            implementation(libs.bundles.koin.compose)
        }

        androidMain.dependencies {
            implementation(libs.play.services.auth)
            implementation(libs.firebase.auth)
        }

        commonTest.dependencies {
            implementation(libs.bundles.kmp.testing)
        }

        androidDeviceTest.dependencies {
            implementation(libs.bundles.android.device.testing)
            implementation(libs.bundles.room.runtime)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
