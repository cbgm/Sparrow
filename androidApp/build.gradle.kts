import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.sparrow.lint)
}

val localProperties = Properties().apply {
    val localPropertiesFile = rootProject.file("local.properties")
    if (localPropertiesFile.exists()) {
        localPropertiesFile.inputStream().use { load(it) }
    }
}

val appVersionCode = providers
    .gradleProperty("appVersionCode")
    .map(String::toInt)
    .orElse(
        providers.environmentVariable("GITHUB_RUN_NUMBER")
            .map { runNumber ->
                10_000 + runNumber.toInt()
            }
    )
    .getOrElse(10_001)

val appVersionName = providers
    .gradleProperty("appVersionName")
    .orElse(
        providers.environmentVariable("GITHUB_REF_NAME")
            .zip(
                providers.environmentVariable("GITHUB_REF_TYPE")
            ) { refName, refType ->
                if (refType == "tag") {
                    refName.removePrefix("v")
                } else {
                    "1.0.0"
                }
            }
    )
    .getOrElse("1.0.0")

android {
    namespace = "com.cbgm.sparrow"
    compileSdk =
        libs.versions.android.compileSdk
            .get()
            .toInt()

    defaultConfig {
        applicationId = "com.cbgm.sparrow"
        minSdk =
            libs.versions.android.minSdk
                .get()
                .toInt()
        targetSdk =
            libs.versions.android.targetSdk
                .get()
                .toInt()
        versionCode = appVersionCode
        versionName = appVersionName

        ndk {
            abiFilters += listOf("arm64-v8a", "x86_64")
        }
    }

    externalNativeBuild {
        cmake {
            path = file("../feature/voice/src/androidMain/cpp/CMakeLists.txt")
        }
    }

    // website: the APK on the website and GitHub releases. It includes Sparrow's own file browser
    // (:feature:media:filebrowser, "All files access"). play: the AAB for Google Play, which allows that permission
    // only for file managers and the like, so it leaves the module out and chooses files in the system file picker.
    // Both share one signing key (Play App Signing with the uploaded key).
    flavorDimensions += "distribution"
    productFlavors {
        create("website") {
            dimension = "distribution"
            isDefault = true
        }
        create("play") {
            dimension = "distribution"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    signingConfigs {
        create("release") {
            val keystorePath = localProperties.getProperty("KEY_STORE_FILE") ?: ""

            storeFile = when {
                keystorePath.isEmpty() -> null
                // If it is a full local Windows/Mac path, use it directly
                File(keystorePath).isAbsolute -> File(keystorePath)
                // If it's a simple filename (like on GitHub Actions), look in the root folder
                else -> rootProject.file(keystorePath)
            }
            storePassword = localProperties.getProperty("KEY_STORE_PASSWORD") ?: ""
            keyAlias = localProperties.getProperty("KEY_ALIAS") ?: ""
            keyPassword = localProperties.getProperty("KEY_PASSWORD") ?: ""
        }
    }

    buildTypes {
        release {
            isDebuggable = false
            optimization {
                enable = true
            }

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            signingConfig = signingConfigs.getByName("release")
        }
    }
}

dependencies {
    implementation(projects.shared)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.bundles.koin.core)

    "websiteImplementation"(projects.feature.media.filebrowser)

    debugImplementation(libs.compose.uiTooling)
}
