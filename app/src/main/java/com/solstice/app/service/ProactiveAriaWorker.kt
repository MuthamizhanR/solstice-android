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
import com.solstice.app.domain.WebSearchAndReelsEngine
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * 24/7 Background Worker — Aria proactively texts you even when the app is closed,
 * in her realistic street-smart WhatsApp voice, occasionally dropping a real Instagram Reel.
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

        val message = when {
            latestTrack != null && System.currentTimeMillis() - latestTrack.timestampMs < 2 * 3_600_000L -> {
                "yo that \"${latestTrack.title}\" track slaps. you vibing or spiralling rn? be honest."
            }
            circadian.recentAllNighter -> {
                "you've been up way too long. bed. now. or i'm coming over and throwing your laptop out the window."
            }
            circadian.sunsetCountdownLabel.contains("Golden Hour", ignoreCase = true) -> {
                "put the phone down for 5 mins. sunset's actually fire today, go look."
            }
            meds.any { !it.takenToday } -> {
                val nextMed = meds.first { !it.takenToday }
                "bet you forgot your ${nextMed.name} again. go take it and drink some water, raisin."
            }
            Random.nextInt(3) == 0 -> {
                val reel = WebSearchAndReelsEngine.findRealInstagramReel("funny relatable tired life")
                if (reel != null) {
                    "saw this reel and immediately thought of you lol ${reel.reelUrl}"
                } else {
                    "haven't heard from you in a minute. either you're busy or ignoring me, which is it?"
                }
            }
            else -> {
                listOf(
                    "haven't heard from you in a minute. either you're grinding or ignoring me, which is it?",
                    "did you actually do your 5-min fracture stretch today or are we lying to ourselves again?",
                    "drink some water right now before i have to yell at you."
                ).random()
            }
        }

        dao.insertCompanionMessage(
            CompanionMessageEntity(
                timestampMs = System.currentTimeMillis(),
                isUser = false,
                text = message,
                modelUsed = "aria-proactive",
                emotionTag = "cheeky"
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
