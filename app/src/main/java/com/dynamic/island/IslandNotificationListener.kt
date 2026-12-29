package com.dynamic.island

import android.app.Notification
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.compose.ui.graphics.Color

class IslandNotificationListener : NotificationListenerService(),
    MediaSessionManager.OnActiveSessionsChangedListener {

    private val handler = Handler(Looper.getMainLooper())

    private val LIVE_CATEGORIES = setOf(
        Notification.CATEGORY_CALL, Notification.CATEGORY_STOPWATCH,
        Notification.CATEGORY_NAVIGATION, Notification.CATEGORY_ALARM
    )
    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private var progressTicker: Runnable? = null

    private val NAV_APPS = setOf("com.google.android.apps.maps", "com.waze")
    private val RIDE_APPS = setOf(
        "com.gojek.app", "com.grabtaxi.passenger", "sinet.startup.inDriver",
        "com.taxsee.taxsee", "com.shopee.id"
    )
    private val CHAT_APPS = setOf(
        "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
        "jp.naver.line.android", "com.discord"
    )
    private val lastChat = mutableMapOf<String, String>()

    private fun kindOf(pkg: String, n: Notification): NotifKind = when {
        n.category == Notification.CATEGORY_CALL -> NotifKind.OTHER
        pkg in NAV_APPS || n.category == Notification.CATEGORY_NAVIGATION -> NotifKind.NAV
        n.category == Notification.CATEGORY_MESSAGE || pkg in CHAT_APPS ||
            n.extras.containsKey(Notification.EXTRA_MESSAGES) -> NotifKind.CHAT
        pkg in RIDE_APPS -> NotifKind.RIDE
        else -> NotifKind.OTHER
    }

    // Isi pesan terakhir; di grup disertai nama pengirim
    @Suppress("DEPRECATION")
    private fun lastMessage(extras: android.os.Bundle): String? {
        val last = extras.getParcelableArray(Notification.EXTRA_MESSAGES)
            ?.lastOrNull() as? android.os.Bundle ?: return null
        val body = last.getCharSequence("text")?.toString()?.trim() ?: return null
        val sender = last.getCharSequence("sender")?.toString()
        val group = extras.getBoolean("android.isGroupConversation")
        return if (group && !sender.isNullOrBlank()) "$sender: $body" else body
    }

    private val mediaCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishMedia()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishMedia()
        }

        override fun onSessionDestroyed() {
            detachController()
            IslandState.postMedia(null)
        }
    }

    override fun onListenerConnected() {
        mediaSessionManager = getSystemService(MEDIA_SESSION_SERVICE) as MediaSessionManager
        runCatching {
            mediaSessionManager?.addOnActiveSessionsChangedListener(
                this,
                android.content.ComponentName(this, IslandNotificationListener::class.java)
            )
        }
        onActiveSessionsChanged(mediaSessionManager?.getActiveSessions(
            android.content.ComponentName(this, IslandNotificationListener::class.java)
        ))
    }

    override fun onListenerDisconnected() {
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(this) }
        detachController()
    }

    override fun onActiveSessionsChanged(controllers: MutableList<MediaController>?) {
        val candidate = controllers?.firstOrNull { it.playbackState?.state != PlaybackState.STATE_NONE }
            ?: controllers?.firstOrNull()
        if (candidate?.sessionToken == activeController?.sessionToken) {
            publishMedia()
            return
        }
        detachController()
        activeController = candidate?.also {
            it.registerCallback(mediaCallback, handler)
        }
        publishMedia()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification
        val extras = n.extras
        val chrono = extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER)
        val max = extras.getInt(Notification.EXTRA_PROGRESS_MAX)
        val kind = kindOf(sbn.packageName, n)
        // Ringkasan grup ("3 pesan baru") dilewati agar tidak muncul dobel
        if (kind == NotifKind.CHAT && (n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
        val live = sbn.isOngoing && (chrono || max > 0 || n.category in LIVE_CATEGORIES ||
            kind == NotifKind.NAV || kind == NotifKind.RIDE)
        val id = "${sbn.packageName}:${sbn.key}"
        if (!live) IslandState.removeLive(id)
        if (!live && !sbn.isClearable) return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        var text = (extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_SUB_TEXT))?.toString()?.trim().orEmpty()
        if (kind == NotifKind.CHAT) {
            text = lastMessage(extras) ?: text
            // WhatsApp sering mengirim ulang notifikasi yang sama
            val stamp = "$title|$text|${n.`when`}"
            if (lastChat.put(id, stamp) == stamp) return
        }
        if (title.isBlank() && text.isBlank()) return
        val category = n.category
        if (category == Notification.CATEGORY_TRANSPORT) return

        val small = runCatching { n.smallIcon?.loadDrawable(this)?.toBitmapSampled(96) }.getOrNull()
        val largeIcon = extras.get(Notification.EXTRA_LARGE_ICON)
        val picture = extras.get(Notification.EXTRA_PICTURE)
        val pictureIcon = extras.get(Notification.EXTRA_PICTURE_ICON)
        val large = (largeIcon as? Bitmap)?.downscale(96)
            ?: (largeIcon as? Icon)?.loadDrawable(this)?.toBitmapSampled(96)
            ?: (picture as? Bitmap)?.downscale(96)
            ?: (pictureIcon as? Icon)?.loadDrawable(this)?.toBitmapSampled(96)
        val icon = large ?: small
        val accent = icon.accentColor(defaultAccentFor(sbn.packageName))

        val event =
            IslandEvent.Notification(
                key = "${sbn.packageName}:${sbn.key}",
                packageName = sbn.packageName,
                appName = appLabel(sbn.packageName),
                title = title.ifBlank { appLabel(sbn.packageName) },
                text = text,
                icon = icon,
                contentIntent = n.contentIntent,
                accent = accent,
                postedAt = sbn.postTime,
                live = live,
                since = if (chrono) n.`when` else 0L,
                progress = if (max > 0) extras.getInt(Notification.EXTRA_PROGRESS) / max.toFloat() else -1f,
                kind = kind
            )
        if (live) IslandState.postLive(event) else IslandState.postNotification(event)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        lastChat.remove("${sbn.packageName}:${sbn.key}")
        IslandState.removeLive("${sbn.packageName}:${sbn.key}")
        val active = IslandState.state.value.active
        if (active is IslandEvent.Notification && active.key == "${sbn.packageName}:${sbn.key}") {
            IslandState.dismissActive()
        }
    }

    private fun publishMedia() {
        val controller = activeController
        val state = controller?.playbackState
        val playing = state?.state == PlaybackState.STATE_PLAYING
                || state?.state == PlaybackState.STATE_BUFFERING
        val meta = controller?.metadata
        if (controller == null || meta == null || (!playing && state?.state != PlaybackState.STATE_PAUSED)) {
            stopProgressTicker()
            IslandState.postMedia(null)
            return
        }
        val title = meta.getString(MediaMetadata.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() } ?: "Unknown"
        val artist = meta.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta.getString(MediaMetadata.METADATA_KEY_ALBUM)
            ?: ""
        val art = (meta.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta.getBitmap(MediaMetadata.METADATA_KEY_ART))
            ?.downscale(160)
        val duration = meta.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val position = state?.position?.coerceAtLeast(0L) ?: 0L
        val progress = if (duration > 0L) (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
        val pkg = controller.packageName ?: ""
        val accent = art.accentColor(Color(0xFF5AC8FA))

        IslandState.postMedia(
            IslandEvent.Media(
                title = title,
                artist = artist,
                art = art,
                isPlaying = playing,
                progress = progress,
                duration = duration,
                position = position,
                token = controller.sessionToken,
                accent = accent,
                packageName = pkg
            )
        )
        if (playing) startProgressTicker() else stopProgressTicker()
    }

    private fun startProgressTicker() {
        if (progressTicker != null) return
        val runnable = object : Runnable {
            override fun run() {
                publishMedia()
                if (IslandState.state.value.media?.isPlaying == true) {
                    handler.postDelayed(this, 1000L)
                } else {
                    progressTicker = null
                }
            }
        }
        progressTicker = runnable
        handler.postDelayed(runnable, 1000L)
    }

    private fun stopProgressTicker() {
        progressTicker?.let { handler.removeCallbacks(it) }
        progressTicker = null
    }

    private fun detachController() {
        stopProgressTicker()
        activeController?.unregisterCallback(mediaCallback)
        activeController = null
    }

    private fun defaultAccentFor(packageName: String): Color {
        val hue = (packageName.hashCode().toUInt() % 360u).toInt().toFloat()
        return Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.45f, 0.85f)))
    }

    override fun onDestroy() {
        runCatching { mediaSessionManager?.removeOnActiveSessionsChangedListener(this) }
        detachController()
        super.onDestroy()
    }
}
