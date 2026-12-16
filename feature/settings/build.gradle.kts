plugins {
    alias(libs.plugins.sparrow.kmp.compose.feature)
    alias(libs.plugins.sparrow.kmp.serialization)
    alias(libs.plugins.about.libs)
}

kotlin {
    android {
        namespace = "com.cbgm.sparrow.feature.settings"

        androidResources {
            enable = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.util)
            implementation(projects.protocol)
            implementation(projects.data.datastore)
            implementation(projects.feature.embedding)
            implementation(projects.feature.applock)
            implementation(projects.feature.backup)
            implementation(projects.core.ui)
            implementation(projects.feature.identity)
            implementation(projects.feature.contacts)
            implementation(projects.feature.avatar)
            implementation(projects.feature.autoreply)
            implementation(projects.feature.voice)
            implementation(projects.feature.search)
            implementation(projects.feature.safety)
            implementation(projects.feature.messaging)

            implementation(libs.bundles.compose)
            implementation(libs.bundles.coroutines)
            implementation(libs.bundles.serialization)
            implementation(libs.bundles.koin.compose)

            implementation(libs.about.libs.compose)
            implementation(libs.about.libs.render)
        }

        androidMain.dependencies {
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.ktx)
            implementation(libs.koin.android)
        }

        commonTest.dependencies {
            implementation(libs.bundles.kmp.testing)
        }

        androidDeviceTest.dependencies {
            implementation(libs.bundles.android.device.testing)
        }
    }
}

compose.resources {
    publicResClass = true
    generateResClass = always
    packageOfResClass = "com.cbgm.sparrow.feature.settings.resources"
}

/**
 * Export AboutLibraries definitions:
 *
 * .\gradlew.bat :feature:settings:exportLibraryDefinitions
 * '-PaboutLibraries.exportPath=src/commonMain/composeResources/files/'
 */
