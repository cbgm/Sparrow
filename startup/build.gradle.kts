plugins {
    alias(libs.plugins.sparrow.kmp.compose.feature)
}

kotlin {
    android {
        namespace = "com.cbgm.sparrow.startup"

        androidResources {
            enable = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.util)
            implementation(projects.core.ui)
            implementation(projects.feature.embedding)
            implementation(projects.feature.backup)
            implementation(projects.feature.identity)
            implementation(projects.feature.applock)
            implementation(projects.feature.onboarding)
            implementation(projects.feature.search)
            implementation(projects.feature.safety)
            implementation(projects.feature.messaging)
            implementation(projects.feature.share)

            implementation(libs.bundles.compose)
            implementation(libs.bundles.coroutines)
            implementation(libs.bundles.koin.compose)
        }

        commonTest.dependencies {
            implementation(libs.bundles.kmp.testing)
        }

        androidDeviceTest.dependencies {
            implementation(libs.bundles.android.device.testing)
        }
    }
}
