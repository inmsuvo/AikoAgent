package com.suvo.aiko.system

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

enum class AikoNotificationChannel(
    val id: String,
    val label: String,
    val importance: Int
) {
    ALERTS("aiko_alerts", "Aiko Alerts", NotificationManager.IMPORTANCE_HIGH),
    AGENT_RUNS("aiko_agent_runs", "Agent Tasks", NotificationManager.IMPORTANCE_DEFAULT),
    REMINDERS("aiko_reminders", "Reminders", NotificationManager.IMPORTANCE_HIGH),
    SYSTEM("aiko_system", "Background Services", NotificationManager.IMPORTANCE_LOW)
}

class AikoNotificationManager private constructor(private val context: Context) {

    private val notificationManager: NotificationManager? by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    }

    @Volatile
    private var channelsEnsured = false

    init {
        ensureChannels()
    }

    private fun ensureChannels() {
        if (channelsEnsured) return
        val manager = notificationManager ?: return
        channelsEnsured = true

        for (channelDef in AikoNotificationChannel.entries) {
            val channel = NotificationChannel(
                channelDef.id,
                channelDef.label,
                channelDef.importance
            ).apply {
                if (channelDef.importance >= NotificationManager.IMPORTANCE_DEFAULT) {
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0, 200)
                    enableLights(true)
                    val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                    val audioAttributes = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                    setSound(soundUri, audioAttributes)
                }
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun post(
        channel: AikoNotificationChannel,
        notificationId: Int,
        title: String,
        body: String
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannels()
        val builder = NotificationCompat.Builder(context, channel.id)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)

        if (channel.importance >= NotificationManager.IMPORTANCE_DEFAULT) {
            builder.setPriority(NotificationCompat.PRIORITY_HIGH)
            builder.setCategory(NotificationCompat.CATEGORY_MESSAGE)
            builder.setDefaults(NotificationCompat.DEFAULT_ALL)
            builder.setVibrate(longArrayOf(0, 200))
            builder.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
        }

        return runCatching {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        }.getOrDefault(false)
    }

    fun buildNotification(
        channel: AikoNotificationChannel,
        block: NotificationCompat.Builder.() -> Unit
    ): Notification {
        ensureChannels()
        val builder = NotificationCompat.Builder(context, channel.id)
        builder.block()
        return builder.build()
    }

    fun cancel(notificationId: Int) {
        NotificationManagerCompat.from(context).cancel(notificationId)
    }

    companion object {
        @Volatile
        private var instance: AikoNotificationManager? = null

        fun get(ctx: Context): AikoNotificationManager {
            return instance ?: synchronized(this) {
                instance ?: AikoNotificationManager(ctx.applicationContext).also { instance = it }
            }
        }
    }
}
