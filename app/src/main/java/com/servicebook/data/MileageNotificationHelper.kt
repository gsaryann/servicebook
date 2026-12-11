package com.servicebook.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.servicebook.MainActivity
import com.servicebook.R
import com.servicebook.model.MaintenanceReminder

object MileageNotificationHelper {
    private const val CHANNEL_ID = "maintenance_reminders"
    private const val CHANNEL_NAME = "Напоминания о ТО"
    private const val NOTIFICATION_ID = 7201
    private const val ACTION_VIEWED = "com.servicebook.action.MILEAGE_REMINDERS_VIEWED"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Уведомления о достижении пробега для технического обслуживания"
            }
            context.getSystemService(NotificationManager::class.java)
                ?.createNotificationChannel(channel)
        }
    }

    fun show(
        context: Context,
        reminders: List<MaintenanceReminder>,
        carName: String
    ): Boolean {
        if (reminders.isEmpty()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        return try {
            val vehicle = carName.ifBlank { "Ваш автомобиль" }
            val title = if (reminders.size == 1) {
                "Пора пройти ТО: ${reminders.first().title}"
            } else {
                "Наступил срок обслуживания: ${reminders.size} пунктов"
            }
            val visibleLines = reminders.take(5).map { "${it.title} — ${it.targetMileage} км" }
            val hiddenCount = (reminders.size - visibleLines.size).coerceAtLeast(0)
            val lines = if (hiddenCount > 0) {
                visibleLines + "И ещё $hiddenCount пунктов обслуживания"
            } else {
                visibleLines
            }
            val summary = if (reminders.size == 1) {
                "$vehicle достиг пробега ${reminders.first().targetMileage} км."
            } else {
                "$vehicle: ${reminders.size} пунктов ТО требуют внимания. Откройте приложение, чтобы посмотреть список."
            }

            val openIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val openPendingIntent = PendingIntent.getActivity(
                context,
                NOTIFICATION_ID,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val viewedIntent = Intent(context, MileageNotificationDismissReceiver::class.java).apply {
                action = ACTION_VIEWED
                putExtra(MileageNotificationDismissReceiver.EXTRA_NOTIFICATION_ID, NOTIFICATION_ID)
            }
            val viewedPendingIntent = PendingIntent.getBroadcast(
                context,
                NOTIFICATION_ID,
                viewedIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val inboxStyle = NotificationCompat.InboxStyle()
                .setBigContentTitle(title)
                .setSummaryText(summary)
            lines.forEach { inboxStyle.addLine(it) }

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(summary)
                .setStyle(inboxStyle)
                .setContentIntent(openPendingIntent)
                .addAction(
                    R.drawable.ic_launcher_foreground,
                    "Просмотрено",
                    viewedPendingIntent
                )
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setGroup("servicebook_maintenance")
                .build()

            // A stable ID replaces an existing reminder notification instead of flooding the shade.
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
