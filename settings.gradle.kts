@file:Suppress("UnstableApiUsage")
rootProject.name = "Sparrow"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    includeBuild("build-logic")

    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

include(":androidApp")
include(":shared")
include(":data:datastore")
include(":feature:embedding")
include(":feature:identity")
include(":feature:applock")
include(":feature:invite")
include(":feature:contacts")
include(":data:database")
include(":feature:contactimport")
include(":feature:autoreply")
include(":feature:backup")
include(":feature:avatar")
include(":feature:linkpreview")
include(":feature:chats")
include(":feature:conversationorchestration:api")
include(":feature:conversationorchestration:engine")
include(":feature:conversationorchestration:delivery")
include(":feature:conversationorchestration:message")
include(":feature:conversationorchestration:groupstate")
include(":feature:conversationorchestration:membership")
include(":feature:conversationorchestration:lifecycle")
include(":feature:conversationorchestration:incoming")
include(":feature:membership")
include(":feature:attachments")
include(":feature:media")
include(":feature:media:filebrowser")
include(":feature:ocr")
include(":feature:voice")
include(":feature:polls")
include(":feature:expenses")
include(":feature:payment")
include(":feature:share")
include(":core:base")
include(":core:util")
include(":core:crypto")
include(":core:packet")
include(":protocol")
include(":feature:messaging")
include(":feature:onboarding")
include(":startup")
include(":navigation")
include(":feature:notification")
include(":core:ui")
include(":feature:settings")
include(":feature:search")
include(":feature:safety")
include(":quality:detekt-rules")
include(":resources")
include(":server:protocol")
include(":server:security")
include(":server:persistence")
include(":server:observability")
include(":server:node-registry")
include(":server:presence-directory")
include(":server:gateway")
include(":server:federation")
include(":server:mailbox")
include(":server:link-preview")
include(":server:exchange-rates")
