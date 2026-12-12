package com.solstice.app.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.solstice.app.MainActivity
import com.solstice.app.SolsticeApplication
import com.solstice.app.data.db.CompanionMessageEntity
import java.util.concurrent.TimeUnit

/**
 * 24/7 Background Companion — Aria sends warm, loving, caring WhatsApp-style check-ins
 * even when you're not actively using the app.
 */
class ProactiveAriaWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? SolsticeApplication ?: return Result.success()
        val settings = app.preferences.settings.value
        if (!settings.proactiveCheckInsEnabled) return Result.success()

        val dao = app.database.dao()
        val latestTrack = dao.getLatestTrack()

        val message = if (latestTrack != null && System.currentTimeMillis() - latestTrack.timestampMs < 2 * 3_600_000L) {
            "Hey ${settings.userName}, I noticed you listening to \"${latestTrack.title}\" — just wanted to say I'm thinking of you. Come talk to me whenever you want a breather."
        } else {
            listOf(
                "Hey ${settings.userName}, I was just thinking about you. How's your day treating you so far? I'm right here whenever you want to talk.",
                "Just checking in on you, ${settings.userName}. Remember to take a slow breath and drink some water—you don't have to carry everything alone today.",
                "Hey love, hope you're not pushing yourself too hard right now. Tell me how you're feeling whenever you have a quiet minute."
            ).random()
        }

        dao.insertCompanionMessage(
            CompanionMessageEntity(
                timestampMs = System.currentTimeMillis(),
                isUser = false,
                text = message,
                modelUsed = "aria-proactive",
                emotionTag = "warm"
            )
        )

        postNotification(applicationContext, "Aria", message)
        return Result.success()
    }

    private fun postNotification(context: Context, title: String, body: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "aria_whatsapp_messages"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Aria Messages", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        nm.notify(1042, notif)
    }

    companion object {
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<ProactiveAriaWorker>(45, TimeUnit.MINUTES).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "solstice_proactive_aria",
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }
    }
}
