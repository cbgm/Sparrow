plugins {
    alias(libs.plugins.sparrow.kmp.library)
    alias(libs.plugins.sparrow.kmp.testing)
}

kotlin {
    android {
        namespace = "com.cbgm.sparrow.feature.conversationorchestration.incoming"
    }

    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.conversationorchestration.api)
            implementation(projects.feature.conversationorchestration.delivery)
            implementation(projects.feature.conversationorchestration.engine)
            implementation(projects.feature.conversationorchestration.groupstate)
            implementation(projects.feature.conversationorchestration.lifecycle)
            implementation(projects.feature.conversationorchestration.membership)
            implementation(projects.feature.conversationorchestration.message)
            implementation(projects.core.base)
            implementation(projects.core.util)
            implementation(projects.core.crypto)
            implementation(projects.core.packet)
            implementation(projects.protocol)
            implementation(projects.data.database)
            implementation(projects.feature.avatar)
            implementation(projects.feature.attachments)
            implementation(projects.feature.payment)
            implementation(projects.feature.expenses)
            implementation(projects.feature.autoreply)
            implementation(projects.feature.contacts)
            implementation(projects.feature.identity)
            implementation(projects.feature.invite)
            implementation(projects.feature.linkpreview)
            implementation(projects.feature.membership)
            implementation(projects.feature.messaging)

            implementation(libs.bundles.coroutines)
            implementation(libs.bundles.koin.core)
            implementation(libs.bundles.serialization)
        }

        commonTest.dependencies {
            implementation(libs.bundles.kmp.testing)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
