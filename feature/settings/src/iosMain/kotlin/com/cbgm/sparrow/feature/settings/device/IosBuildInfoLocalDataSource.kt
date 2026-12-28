package com.cbgm.sparrow.feature.settings.device

import com.cbgm.sparrow.feature.settings.domain.model.BuildInfo
import platform.Foundation.NSBundle
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.Platform

/** The version from the app's Info.plist (MARKETING_VERSION and CURRENT_PROJECT_VERSION in Config.xcconfig). */
class IosBuildInfoLocalDataSource : BuildInfoLocalDataSource {
    @OptIn(ExperimentalNativeApi::class)
    override val build: BuildInfo
        get() {
            val info = NSBundle.mainBundle.infoDictionary
            return BuildInfo(
                versionName = info?.get("CFBundleShortVersionString") as? String ?: "",
                versionCode = (info?.get("CFBundleVersion") as? String)?.toIntOrNull() ?: 0,
                buildType = if (Platform.isDebugBinary) DEBUG_BUILD_TYPE else RELEASE_BUILD_TYPE,
                gitSha = ""
            )
        }

    private companion object {
        const val DEBUG_BUILD_TYPE = "debug"
        const val RELEASE_BUILD_TYPE = "release"
    }
}
