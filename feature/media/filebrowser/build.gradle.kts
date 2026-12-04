plugins {
    alias(libs.plugins.sparrow.kmp.compose.feature)
}

// Sparrow's own file browser. It needs "All files access" (MANAGE_EXTERNAL_STORAGE), which Google Play does not
// allow for a messenger, so only the website build of the app includes this module; the Play build chooses files in
// the system file picker of :feature:media.
kotlin {
    android {
        namespace = "com.cbgm.sparrow.feature.media.filebrowser"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.media)
            implementation(projects.core.util)
            implementation(projects.core.ui)
            implementation(libs.bundles.compose)
            implementation(libs.bundles.coroutines)
            implementation(libs.bundles.koin.compose)
        }

        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
            implementation(libs.koin.android)
        }

        commonTest.dependencies {
            implementation(libs.bundles.kmp.testing)
        }
    }
}
