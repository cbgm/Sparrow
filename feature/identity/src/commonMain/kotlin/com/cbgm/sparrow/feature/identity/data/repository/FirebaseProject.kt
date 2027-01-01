package com.cbgm.sparrow.feature.identity.data.repository

/**
 * The app's Firebase project (local.properties: FIREBASE_APP_ID and FIREBASE_API_KEY for Android, FIREBASE_IOS_APP_ID and
 * FIREBASE_IOS_API_KEY for iOS, FIREBASE_PROJECT_ID for both).
 */
internal class FirebaseProject(
    val appId: String,
    val apiKey: String,
    val projectId: String
) {
    companion object {
        /** Null unless all three values are set. */
        fun of(
            appId: String?,
            apiKey: String?,
            projectId: String?
        ): FirebaseProject? =
            if (appId.isNullOrBlank() || apiKey.isNullOrBlank() || projectId.isNullOrBlank()) {
                null
            } else {
                FirebaseProject(appId, apiKey, projectId)
            }
    }
}
