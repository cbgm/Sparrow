package com.cbgm.sparrow.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

class SparrowKmpComposePlugin : Plugin<Project> {

    override fun apply(target: Project) = with(target) {
        pluginManager.apply("sparrow.kmp.library")
        pluginManager.apply("org.jetbrains.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

        // Android Studio's previews need ui-tooling at runtime. It is published for Android only, so it must not be
        // in commonMain: iOS would fail to resolve it.
        configurations
            .matching { configuration -> configuration.name == "androidRuntimeClasspath" }
            .configureEach {
                dependencies.addLater(libs.requiredLibrary("compose-uiTooling"))
            }
    }
}
