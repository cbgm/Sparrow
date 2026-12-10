package com.cbgm.sparrow.feature.notification.device

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.cbgm.sparrow.feature.notification.presentation.InvitationNotificationPresenter
import com.cbgm.sparrow.resources.R as ResourcesR

/**
 * Invitations get their own channel with Sparrow's invitation sound and a vibration, also while the app is open, since
 * they are rare and wait for an answer. Users can change the sound for the channel in Android's settings.
 */
class AndroidInvitationNotificationPresenter(
    private val context: Context
) : InvitationNotificationPresenter {
    @SuppressLint("MissingPermission")
    override fun show(invitationId: String, senderName: String?) {
        createChannel()
        if (!canPostNotifications()) return

        val text =
            senderName?.let { name -> context.getString(ResourcesR.string.notification_invitation_text, name) }
                ?: context.getString(ResourcesR.string.notification_invitation_text_unknown)
        val openApp =
            context.packageManager.getLaunchIntentForPackage(context.packageName)?.let { launch ->
                PendingIntent.getActivity(context, invitationId.hashCode(), launch, PendingIntent.FLAG_IMMUTABLE)
            }
        val notification =
            NotificationCompat
                .Builder(context, CHANNEL_ID)
                .setSmallIcon(ResourcesR.drawable.ic_sparrow_notification)
                .setContentTitle(context.getString(ResourcesR.string.notification_invitation_title))
                .setContentText(text)
                .setContentIntent(openApp)
                .setCategory(NotificationCompat.CATEGORY_SOCIAL)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                // Android 7 and older have no channels and take sound and vibration from the notification.
                .setSound(soundUri())
                .setVibrate(VIBRATION)
                .setAutoCancel(true)
                .build()
        NotificationManagerCompat.from(context).notify(notificationId(invitationId), notification)
    }

    override fun cancel(invitationId: String) {
        NotificationManagerCompat.from(context).cancel(notificationId(invitationId))
    }

    private fun createChannel() {
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(ResourcesR.string.notification_channel_invitations),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(ResourcesR.string.notification_channel_invitations_description)
                setSound(
                    soundUri(),
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                enableVibration(true)
                vibrationPattern = VIBRATION
            }
        )
    }

    private fun soundUri(): Uri =
        Uri
            .Builder()
            .scheme(ContentResolver.SCHEME_ANDROID_RESOURCE)
            .authority(context.packageName)
            .appendPath(context.resources.getResourceTypeName(ResourcesR.raw.invitation_alert))
            .appendPath(context.resources.getResourceEntryName(ResourcesR.raw.invitation_alert))
            .build()

    private fun canPostNotifications(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    // Kept apart from the conversations' ids, which are conversation id hashes.
    private fun notificationId(invitationId: String): Int = "invitation:$invitationId".hashCode()

    private companion object {
        // A channel's sound and vibration are fixed once created; a new id is needed to change them.
        const val CHANNEL_ID = "sparrow-invitations"
        val VIBRATION = longArrayOf(0, 250, 150, 250)
    }
}
