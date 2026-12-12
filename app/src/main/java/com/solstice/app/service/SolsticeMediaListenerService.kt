package com.solstice.app.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.solstice.app.SolsticeApplication
import com.solstice.app.data.db.MemoryNodeEntity
import com.solstice.app.data.db.MusicTrackEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Real-time BitChord (`com.music.bitchord`) & Android Media Notification Listener.
 * Works across ANY Google account signed into BitChord because it observes live Android
 * media session notifications directly on-device—feeding Aria's Digital Mind automatically.
 */
class SolsticeMediaListenerService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val musicPackages = setOf(
        "com.music.bitchord",
        "com.google.android.apps.youtube.music",
        "com.spotify.music",
        "app.revanced.android.apps.youtube.music",
        "com.zionhuang.music"
    )

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName.orEmpty()
        val extras = sbn.notification?.extras ?: return
        val isMediaStyle = sbn.notification.category == Notification.CATEGORY_TRANSPORT ||
            extras.containsKey(Notification.EXTRA_MEDIA_SESSION) ||
            pkg in musicPackages

        if (!isMediaStyle) return

        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val artist = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val album = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank()) return

        val app = application as? SolsticeApplication ?: return
        val dao = app.database.dao()

        scope.launch {
            val latest = dao.getLatestTrack()
            // Deduplicate repeated progress updates for the same song
            if (latest != null && latest.title == title && latest.artist == artist &&
                System.currentTimeMillis() - latest.timestampMs < 180_000L
            ) {
                return@launch
            }

            val vibe = inferVibe(title, artist)
            val sourceLabel = if (pkg == "com.music.bitchord") "BitChord" else pkg.substringAfterLast(".")
            dao.insertMusicTrack(
                MusicTrackEntity(
                    timestampMs = System.currentTimeMillis(),
                    title = title,
                    artist = artist.ifBlank { "Unknown Artist" },
                    album = album,
                    sourcePackage = sourceLabel,
                    inferredVibe = vibe
                )
            )
            dao.insertMemoryNode(
                MemoryNodeEntity(
                    timestampMs = System.currentTimeMillis(),
                    category = "BITCHORD_MUSIC",
                    content = "Listened to \"$title\" by ${artist.ifBlank { "Unknown" }} on $sourceLabel (vibe: $vibe)",
                    tags = "music,$sourceLabel,$vibe",
                    importance = 4
                )
            )
        }
    }

    private fun inferVibe(title: String, artist: String): String {
        val text = "$title $artist".lowercase()
        return when {
            listOf("sad", "lonely", "cry", "rain", "night", "broken", "hurt", "empty").any { text.contains(it) } -> "melancholic"
            listOf("lofi", "chill", "sunset", "calm", "ambient", "piano", "acoustic").any { text.contains(it) } -> "soothing"
            listOf("gym", "beast", "phonk", "power", "rise", "fire", "run").any { text.contains(it) } -> "energizing"
            listOf("love", "heart", "sweet", "dream", "star").any { text.contains(it) } -> "warm-romantic"
            else -> "reflective"
        }
    }
}
