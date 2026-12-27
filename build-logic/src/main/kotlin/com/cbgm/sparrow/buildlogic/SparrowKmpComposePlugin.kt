package com.cbgm.sparrow.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

class SparrowKmpComposePlugin : Plugin<Project> {

    override fun apply(target: Project) = with(target) {
        pluginManager.apply("sparrow.kmp.library")
        pluginManager.apply("org.jetbrains.compose")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

        addAndroidPreviewTooling()
    }

    /**
     * Android Studio renders `@Preview`s with ui-tooling from the Android runtime classpath. ui-tooling is published for
     * Android and desktop only, so it cannot sit in the common Compose bundle without breaking the iOS targets.
     */
    private fun Project.addAndroidPreviewTooling() {
        configurations
            .matching { it.name == "androidRuntimeClasspath" }
            .configureEach {
                dependencies.addLater(libs.requiredLibrary("compose-uiTooling"))
            }
    }
}
