plugins {
    alias(libs.plugins.sparrow.kmp.serialization)
    alias(libs.plugins.sparrow.kmp.testing)
}

kotlin {
    android {
        namespace = "com.cbgm.sparrow.protocol"
    }

    sourceSets {
        commonMain.dependencies {
            api(projects.core.base)
            api(projects.core.packet)
            implementation(projects.core.util)
            implementation(projects.core.crypto)
            api(projects.feature.messaging)
            implementation(libs.bundles.coroutines)
            implementation(libs.bundles.koin.core)
            implementation(libs.bundles.serialization)
        }

        commonTest.dependencies {
            implementation(libs.bundles.kmp.testing)
        }

        androidDeviceTest.dependencies {
            implementation(libs.bundles.android.device.testing)
        }
    }
}
