package com.dynamic.island

import android.app.PendingIntent
import android.graphics.Bitmap
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.media.session.MediaController
import android.content.Context

private val PureBlack = Color(0xFF000000)
private val TextPrimary = Color(0xFFF5F5F7)
private val TextSecondary = Color(0xFF8E8E93)

@Composable
fun IslandOverlayContent() {
    val state by IslandState.state.collectAsState()
    val layout = state.layout
    val active = state.active
    val expanded = state.expanded && active != null

    // Posisi lagu berubah tiap detik, jadi sengaja tidak ikut pemicu
    val trigger = when (active) {
        is IslandEvent.Media -> "${active.title}|${active.isPlaying}"
        is IslandEvent.Notification -> if (active.kind == NotifKind.RIDE) "${active.key}|${active.title}" else if (active.live) active.key else "${active.key}|${active.postedAt}"
        is IslandEvent.Charging -> active.key
        null -> null
    }
    var peek by remember { mutableStateOf(false) }
    LaunchedEffect(trigger) {
        peek = trigger != null
        delay(3000)
        peek = false
    }
    LaunchedEffect(expanded, trigger) {
        if (expanded) {
            delay(6000)
            IslandState.collapse()
        }
    }

    val widthTarget = when {
        !expanded && peek -> (layout.widthDp + 100).coerceAtMost(340).dp
        !expanded -> layout.widthDp.dp
        active is IslandEvent.Media -> (layout.widthDp + 140).coerceIn(280, 380).dp
        else -> (layout.widthDp + 100).coerceIn(260, 360).dp
    }
    val heightTarget = when {
        !expanded -> layout.heightDp.dp
        active is IslandEvent.Media -> 150.dp
        active is IslandEvent.Notification -> if (active.kind == NotifKind.CHAT) 108.dp else 92.dp
        active is IslandEvent.Charging -> 72.dp
        else -> layout.heightDp.dp
    } + if (layout.notch && expanded) layout.heightDp.dp else 0.dp

    val width by animateDpAsState(
        targetValue = widthTarget,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "w"
    )
    val height by animateDpAsState(
        targetValue = heightTarget,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow),
        label = "h"
    )
    val radius by animateDpAsState(
        targetValue = if (expanded) 36.dp else height / 2,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "r"
    )
    val accent by animateColorAsState(
        targetValue = active?.accent ?: Color(0xFF2C2C2E),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "a"
    )

    val view = LocalView.current
    Box(
        modifier = Modifier
            .padding(horizontal = 8.dp, vertical = if (layout.notch) 0.dp else 4.dp)
            .width(width)
            .height(height)
            .clip(
                if (layout.notch) {
                    val corner = radius.coerceIn(0.dp, if (expanded) 36.dp else 20.dp)
                    RoundedCornerShape(bottomStart = corner, bottomEnd = corner)
                } else RoundedCornerShape(radius.coerceAtLeast(0.dp))
            )
            .background(PureBlack)
            .pointerInput(Unit) {
                // State dibaca langsung karena blok ini tidak dibuat ulang saat recompose
                detectTapGestures(
                    onTap = {
                        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        val now = IslandState.state.value
                        val event = now.active
                        when {
                            event is IslandEvent.Notification -> {
                                event.contentIntent?.sendCatching()
                                IslandState.collapse()
                            }
                            now.expanded -> IslandState.collapse()
                            event is IslandEvent.Media -> view.context.packageManager
                                .getLaunchIntentForPackage(event.packageName)
                                ?.let { view.context.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                    },
                    onLongPress = {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        IslandState.toggleExpanded()
                    }
                )
            }
            .pointerInput(Unit) {
                var drag = 0f
                detectHorizontalDragGestures(
                    onDragStart = { drag = 0f },
                    onDragEnd = {
                        if (kotlin.math.abs(drag) > 40.dp.toPx()) {
                            if (IslandState.state.value.expanded) IslandState.collapse()
                            else IslandState.dismissActive()
                        }
                    }
                ) { _, delta -> drag += delta }
            }
    ) {
        // Poni dibiarkan hitam polos supaya menyatu dengan lubang kamera
        if (!layout.notch) AccentGlow(accent = accent, expanded = expanded)
        AnimatedContent(
            targetState = Triple(expanded, active?.key, active?.let { it::class }),
            transitionSpec = {
                (fadeIn(spring(stiffness = Spring.StiffnessMediumLow)) + scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.8f))) togetherWith
                        (fadeOut(spring(stiffness = Spring.StiffnessMediumLow)) + scaleOut(targetScale = 0.96f))
            },
            label = "content",
            modifier = Modifier
                .fillMaxSize()
                .padding(top = if (layout.notch && expanded) layout.heightDp.dp else 0.dp)
        ) { (_, _, _) ->
            if (layout.notch && !expanded) NotchCompact(active, peek)
            else when (val event = active) {
                null -> IdlePill()
                is IslandEvent.Notification -> if (expanded) ExpandedNotification(event) else if (event.live) CompactLive(event) else CompactNotification(event)
                is IslandEvent.Media -> if (expanded) ExpandedMedia(event) else CompactMedia(event, peek)
                is IslandEvent.Charging -> if (expanded) ExpandedCharging(event) else CompactCharging(event)
            }
        }
    }
}

@Composable
private fun AccentGlow(accent: Color, expanded: Boolean) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                    radius = 600f
                )
            )
    )
    if (expanded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(accent.copy(alpha = 0.10f), Color.Transparent)
                    )
                )
        )
    }
}

@Composable
private fun IdlePill() {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(Color(0xFF2C2C2E))
        )
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(Color(0xFF2C2C2E))
        )
    }
}

@Composable
private fun CompactNotification(event: IslandEvent.Notification) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(bitmap = event.icon, size = 20.dp, fallback = event.appName)
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = if (event.kind == NotifKind.CHAT) "${event.title}: ${event.text}" else event.title,
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(event.accent)
        )
    }
}

@Composable
private fun ExpandedNotification(event: IslandEvent.Notification) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(bitmap = event.icon, size = 22.dp, fallback = event.appName)
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = event.appName,
                color = TextSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = event.title,
            color = TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (event.text.isNotBlank()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = event.text,
                color = TextSecondary,
                fontSize = 12.sp,
                maxLines = if (event.kind == NotifKind.CHAT) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactMedia(event: IslandEvent.Media, showTitle: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ArtThumb(bitmap = event.art, size = 24.dp, accent = event.accent)
        Spacer(modifier = Modifier.width(8.dp))
        if (showTitle) {
            Text(
                text = event.title,
                color = TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        } else {
            MiniBars(active = event.isPlaying, color = event.accent, modifier = Modifier.weight(1f))
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = formatTime(event.position),
            color = TextSecondary,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun ExpandedMedia(event: IslandEvent.Media) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArtThumb(bitmap = event.art, size = 48.dp, accent = event.accent, corner = 12.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = event.title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (event.artist.isNotBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = event.artist,
                        color = TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column {
            ProgressLine(progress = event.progress, accent = event.accent)
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(text = formatTime(event.position), color = TextSecondary, fontSize = 10.sp)
                Text(
                    text = if (event.duration > 0) formatTime(event.duration) else "--:--",
                    color = TextSecondary,
                    fontSize = 10.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ControlIcon(icon = Icons.Rounded.SkipPrevious, accent = event.accent) {
                dispatchMedia(context, event.token, android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS)
            }
            ControlIcon(
                icon = if (event.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                accent = event.accent,
                prominent = true
            ) {
                dispatchMedia(context, event.token, android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            }
            ControlIcon(icon = Icons.Rounded.SkipNext, accent = event.accent) {
                dispatchMedia(context, event.token, android.view.KeyEvent.KEYCODE_MEDIA_NEXT)
            }
        }
    }
}

@Composable
private fun CompactCharging(event: IslandEvent.Charging) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Rounded.Bolt,
            contentDescription = null,
            tint = event.accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${event.level}%",
            color = TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.weight(1f))
        ChargingPulse(accent = event.accent)
    }
}

@Composable
private fun ExpandedCharging(event: IslandEvent.Charging) {
    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(event.accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = event.accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column {
            Text(
                text = "${event.level}%",
                color = TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Mengisi daya",
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ControlIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    prominent: Boolean = false,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val bg = if (prominent) accent.copy(alpha = 0.22f) else Color.Transparent
    val size = if (prominent) 40.dp else 34.dp
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = TextPrimary,
            modifier = Modifier.size(if (prominent) 22.dp else 20.dp)
        )
    }
}

@Composable
private fun ProgressLine(progress: Float, accent: Color) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(4.dp)
            .clip(CircleShape)
            .background(Color(0xFF2C2C2E))
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .clip(CircleShape)
                .background(Brush.horizontalGradient(listOf(accent, accent.copy(alpha = 0.7f))))
        )
    }
}

@Composable
private fun ArtThumb(bitmap: Bitmap?, size: Dp, accent: Color, corner: Dp = 8.dp) {
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(accent.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(size * 0.5f)
            )
        }
    }
}

@Composable
private fun AppIcon(bitmap: Bitmap?, size: Dp, fallback: String) {
    val shape = CircleShape
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Color(0xFF1C1C1E)),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = fallback.take(1).uppercase(),
                color = TextPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun MiniBars(active: Boolean, color: Color, modifier: Modifier = Modifier) {
    val a1 = remember { Animatable(0.25f) }
    val a2 = remember { Animatable(0.5f) }
    val a3 = remember { Animatable(0.35f) }
    LaunchedEffect(active) {
        if (active) {
            while (true) {
                a1.animateTo(0.9f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                a1.animateTo(0.2f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
            }
        } else {
            a1.snapTo(0.25f)
        }
    }
    LaunchedEffect(active) {
        if (active) {
            while (true) {
                a2.animateTo(0.25f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
                a2.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMediumLow))
            }
        } else {
            a2.snapTo(0.5f)
        }
    }
    LaunchedEffect(active) {
        if (active) {
            while (true) {
                a3.animateTo(0.8f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
                a3.animateTo(0.3f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium))
            }
        } else {
            a3.snapTo(0.35f)
        }
    }
    Row(
        modifier = modifier.height(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
    ) {
        Bar(level = a1.value, color = color)
        Bar(level = a2.value, color = color)
        Bar(level = a3.value, color = color)
        Bar(level = ((a1.value + a3.value) / 2f), color = color)
    }
}

@Composable
private fun Bar(level: Float, color: Color) {
    Box(
        modifier = Modifier
            .width(3.dp)
            .fillMaxHeight(level.coerceIn(0.15f, 1f))
            .clip(CircleShape)
            .background(color)
    )
}

@Composable
private fun ChargingPulse(accent: Color) {
    val pulse = remember { Animatable(0.4f) }
    LaunchedEffect(Unit) {
        while (true) {
            pulse.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
            pulse.animateTo(0.35f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessLow))
        }
    }
    Box(
        modifier = Modifier
            .width(44.dp)
            .height(6.dp)
            .clip(CircleShape)
            .background(Color(0xFF2C2C2E))
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(pulse.value)
                .clip(CircleShape)
                .background(accent)
        )
    }
}

private fun dispatchMedia(context: Context, token: android.media.session.MediaSession.Token?, keyCode: Int) {
    val controller = token?.let { MediaController(context, it) } ?: return
    controller.dispatchMediaButtonEvent(
        android.view.KeyEvent(android.view.KeyEvent.ACTION_DOWN, keyCode)
    )
    controller.dispatchMediaButtonEvent(
        android.view.KeyEvent(android.view.KeyEvent.ACTION_UP, keyCode)
    )
}

private fun PendingIntent.sendCatching() {
    runCatching { send() }
}

private fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}

@Composable
private fun CompactLive(event: IslandEvent.Notification) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(event.since) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(bitmap = event.icon, size = 22.dp, fallback = event.appName)
        Text(
            text = event.title,
            color = TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
        )
        val status = when {
            event.since > 0 -> formatTime(kotlin.math.abs(now - event.since))
            event.progress >= 0 -> "${(event.progress * 100).toInt()}%"
            else -> ""
        }
        Text(text = status, color = event.accent, fontSize = 12.sp, maxLines = 1)
    }
}

// Isi dibagi ke kiri dan kanan, bagian tengah dikosongkan untuk kamera
@Composable
private fun NotchCompact(event: IslandEvent?, peek: Boolean) {
    Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            val title = when (event) {
                is IslandEvent.Media -> {
                    ArtThumb(bitmap = event.art, size = 22.dp, accent = event.accent)
                    event.title
                }
                is IslandEvent.Notification -> {
                    AppIcon(bitmap = event.icon, size = 20.dp, fallback = event.appName)
                    event.title
                }
                is IslandEvent.Charging -> {
                    Icon(Icons.Rounded.Bolt, null, tint = event.accent, modifier = Modifier.size(18.dp))
                    ""
                }
                null -> ""
            }
            if (peek) {
                Text(
                    text = title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 6.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(48.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            when (event) {
                is IslandEvent.Media -> MiniBars(active = event.isPlaying, color = event.accent, modifier = Modifier.width(28.dp))
                is IslandEvent.Notification -> if (event.live) NotchStatus(event) else {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(event.accent))
                }
                is IslandEvent.Charging -> Text("${event.level}%", color = event.accent, fontSize = 13.sp)
                null -> Unit
            }
        }
    }
}

@Composable
private fun NotchStatus(event: IslandEvent.Notification) {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(event.since) {
        while (true) {
            now = System.currentTimeMillis()
            delay(1000)
        }
    }
    val status = when {
        event.since > 0 -> formatTime(kotlin.math.abs(now - event.since))
        event.progress >= 0 -> "${(event.progress * 100).toInt()}%"
        else -> ""
    }
    Text(text = status, color = event.accent, fontSize = 12.sp, maxLines = 1)
}
