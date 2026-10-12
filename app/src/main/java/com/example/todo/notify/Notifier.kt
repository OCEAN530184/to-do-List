package com.example.todo.notify

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.todo.MainActivity
import com.example.todo.data.Settings

object Notifier {
    private fun channelId(s: Settings): String =
        "todo_" + (if (s.sound) s.soundKind else "none") + "_" + (if (s.vibrate) "v" else "q")

    private fun ensureChannel(ctx: Context, s: Settings): String {
        val id = channelId(s)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(id) == null) {
            val ch = NotificationChannel(id, "할 일 알림", NotificationManager.IMPORTANCE_HIGH)
            ch.enableVibration(s.vibrate)
            if (s.vibrate) ch.vibrationPattern = longArrayOf(0, 250, 150, 250)
            if (s.sound) {
                val type = when (s.soundKind) {
                    "ALARM" -> RingtoneManager.TYPE_ALARM
                    "RINGTONE" -> RingtoneManager.TYPE_RINGTONE
                    else -> RingtoneManager.TYPE_NOTIFICATION
                }
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                ch.setSound(RingtoneManager.getDefaultUri(type), attrs)
            } else {
                ch.setSound(null, null)
            }
            nm.createNotificationChannel(ch)
        }
        return id
    }

    @SuppressLint("MissingPermission")
    fun show(ctx: Context, s: Settings, title: String, text: String, taskId: Long?, notifId: Int) {
        val channel = ensureChannel(ctx, s)
        val intent = Intent(ctx, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (taskId != null) intent.putExtra(MainActivity.EXTRA_TASK_ID, taskId)
        intent.data = Uri.parse("todo://notif/$notifId")
        val pi = PendingIntent.getActivity(
            ctx, notifId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        val mgr = NotificationManagerCompat.from(ctx)
        if (!mgr.areNotificationsEnabled()) return
        mgr.notify(notifId, n)
    }
}
