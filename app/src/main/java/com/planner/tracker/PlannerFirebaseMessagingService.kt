package com.planner.tracker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.planner.tracker.data.CloudService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class PlannerFirebaseMessagingService : FirebaseMessagingService() {
    companion object {
        private const val TAG = "PlannerFCM"
        const val PREFS_FCM = "fcm_prefs"
        const val KEY_PENDING_TOKEN = "pending_fcm_token"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = CloudService.auth.currentUser?.uid
        if (uid == null) {
            getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
                .edit().putString(KEY_PENDING_TOKEN, token).apply()
            return
        }
        serviceScope.launch {
            val res = CloudService.saveFcmToken(uid, token)
            if (res.isFailure) {
                Log.w(TAG, "Failed saving rotated FCM token", res.exceptionOrNull())
                getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
                    .edit().putString(KEY_PENDING_TOKEN, token).apply()
            } else {
                getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
                    .edit().remove(KEY_PENDING_TOKEN).apply()
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return

        val title = message.notification?.title ?: message.data["title"] ?: "Planner"
        val body = message.notification?.body ?: message.data["body"] ?: ""
        val deepLinkRaw = message.data["deepLink"]

        val channelId = "fcm_group"
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(channelId, "그룹 알림", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "그룹 멤버의 새 기록 및 응원 알림"
        }
        manager.createNotificationChannel(channel)

        val parsedUri = deepLinkRaw?.let { runCatching { Uri.parse(it) }.getOrNull() }
            ?.takeIf { it.scheme == "planner" }

        val intent = if (parsedUri != null) {
            Intent(Intent.ACTION_VIEW, parsedUri, this, MainActivity::class.java)
        } else {
            Intent(this, MainActivity::class.java)
        }.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

        val notifId = ((message.messageId?.hashCode() ?: System.nanoTime().toInt()) and 0x7FFFFFFF)
        val pendingIntent = PendingIntent.getActivity(
            this,
            notifId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_stat_planner)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setGroup("planner_group_notifications")
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(notifId, notification)
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
