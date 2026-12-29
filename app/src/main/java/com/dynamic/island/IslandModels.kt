package com.dynamic.island

import android.app.PendingIntent
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color

enum class NotifKind { CHAT, NAV, RIDE, OTHER }

sealed interface IslandEvent {
    val key: String
    val accent: Color

    data class Notification(
        override val key: String,
        val packageName: String,
        val appName: String,
        val title: String,
        val text: String,
        val icon: Bitmap?,
        val contentIntent: PendingIntent?,
        override val accent: Color,
        val postedAt: Long,
        val live: Boolean = false,
        val since: Long = 0L,
        val progress: Float = -1f,
        val kind: NotifKind = NotifKind.OTHER
    ) : IslandEvent

    data class Media(
        override val key: String = "media",
        val title: String,
        val artist: String,
        val art: Bitmap?,
        val isPlaying: Boolean,
        val progress: Float,
        val duration: Long,
        val position: Long,
        val token: android.media.session.MediaSession.Token?,
        override val accent: Color,
        val packageName: String
    ) : IslandEvent

    data class Charging(
        override val key: String = "charging",
        val level: Int,
        override val accent: Color = Color(0xFF34C759)
    ) : IslandEvent
}

data class OverlayLayout(
    val offsetX: Int = 0,
    val offsetY: Int = 12,
    val widthDp: Int = 220,
    val heightDp: Int = 36,
    val notch: Boolean = false
)

data class IslandUiState(
    val expanded: Boolean = false,
    val layout: OverlayLayout = OverlayLayout(),
    val active: IslandEvent? = null,
    val live: IslandEvent.Notification? = null,
    val media: IslandEvent.Media? = null,
    val charging: IslandEvent.Charging? = null
)
