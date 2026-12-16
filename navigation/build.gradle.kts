plugins {
    alias(libs.plugins.sparrow.kmp.compose.feature)
    alias(libs.plugins.sparrow.kmp.serialization)
}

kotlin {
    android {
        namespace = "com.cbgm.sparrow.navigation"

        androidResources {
            enable = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.core.util)
            implementation(projects.core.ui)
            implementation(projects.feature.applock)
            implementation(projects.feature.attachments)
            implementation(projects.feature.autoreply)
            implementation(projects.feature.backup)
            implementation(projects.feature.chats)
            implementation(projects.feature.contactimport)
            implementation(projects.feature.contacts)
            implementation(projects.feature.expenses)
            implementation(projects.feature.payment)
            implementation(projects.feature.identity)
            implementation(projects.feature.invite)
            implementation(projects.feature.membership)
            implementation(projects.feature.media)
            implementation(projects.feature.onboarding)
            implementation(projects.feature.polls)
            implementation(projects.feature.settings)
            implementation(projects.feature.search)
            implementation(projects.feature.share)
            implementation(projects.feature.safety)
            implementation(projects.feature.notification)
            implementation(projects.feature.messaging)
            implementation(projects.startup)

            implementation(libs.bundles.compose)
            implementation(libs.bundles.coroutines)
            implementation(libs.bundles.koin.compose)
            implementation(libs.bundles.serialization)

            implementation(libs.jetbrains.navigation.compose)
        }
    }
}
