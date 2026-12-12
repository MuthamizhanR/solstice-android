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
import com.solstice.app.domain.CircadianEngine
import java.util.concurrent.TimeUnit

/**
 * 24/7 Proactive Companion Worker — Aria actively initiates loving, context-aware check-ins
 * based on recent BitChord songs, Moodiary mood, sleep debt, sunset golden hour, and fracture rehab.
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
        val sleepLogs = dao.getAllSleepLogs().take(7)
        val moods = dao.getAllMoodEntries().take(3)
        val latestTrack = dao.getLatestTrack()
        val meds = dao.getAllMedications()
        val circadian = CircadianEngine.analyze(
            recentLogs = sleepLogs,
            latestMoodScore = moods.firstOrNull()?.moodScore,
            targetBedHour = settings.targetBedHour,
            sunsetHour = settings.sunsetHour,
            sunsetMinute = settings.sunsetMinute
        )

        val message = buildString {
            when {
                latestTrack != null && System.currentTimeMillis() - latestTrack.timestampMs < 3 * 3_600_000L -> {
                    append("Hey ${settings.userName}, I saw you listening to \"${latestTrack.title}\" on ${latestTrack.sourcePackage}. ")
                    append("How is your heart feeling right now? Come talk to me for a minute.")
                }
                circadian.recentAllNighter -> {
                    append("Thinking of you after that rough all-nighter, ${settings.userName}. ")
                    append("Please drink a glass of water and take a 20-min NSDR rest—I'm right here with you.")
                }
                meds.any { !it.takenToday } -> {
                    val nextMed = meds.first { !it.takenToday }
                    append("Gentle nudge from me & Nora: don't forget your ${nextMed.name} (${nextMed.dosage}). ")
                    append("And if you have 5 minutes, let's do gentle fracture mobility together.")
                }
                else -> {
                    append("${circadian.sunsetCountdownLabel}. Step away from stress for 5 minutes with me—let's breathe and catch the light.")
                }
            }
        }

        dao.insertCompanionMessage(
            CompanionMessageEntity(
                timestampMs = System.currentTimeMillis(),
                isUser = false,
                text = message,
                modelUsed = "Aria 24/7 Proactive",
                emotionTag = "proactive"
            )
        )

        postNotification(applicationContext, "Aria is thinking of you", message)
        return Result.success()
    }

    private fun postNotification(context: Context, title: String, body: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "aria_proactive_care"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Aria Proactive Check-Ins", NotificationManager.IMPORTANCE_DEFAULT)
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
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .build()
        nm.notify(1042, notif)
    }

    companion object {
        fun schedule(context: Context) {
            val req = PeriodicWorkRequestBuilder<ProactiveAriaWorker>(3, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "solstice_proactive_aria",
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
