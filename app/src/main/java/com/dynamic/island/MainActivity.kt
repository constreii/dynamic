package com.dynamic.island

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.dynamic.island.ui.theme.DynamicIslandTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DynamicIslandTheme {
                SettingsScreen()
            }
        }
    }
}

@Composable
private fun SettingsScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val store = remember { SettingsStore(context.applicationContext) }
    val layout by store.layout.collectAsStateWithLifecycle(initialValue = OverlayLayout())
    val scope = rememberCoroutineScope()

    var overlayGranted by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var notifListenerGranted by remember { mutableStateOf(context.isNotificationListenerEnabled()) }
    var postNotifGranted by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val postNotifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> postNotifGranted = granted }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                overlayGranted = Settings.canDrawOverlays(context)
                notifListenerGranted = context.isNotificationListenerEnabled()
                postNotifGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
                } else true
                if (overlayGranted) OverlayService.start(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(containerColor = Color(0xFF0A0A0A)) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Text(
                text = "Dynamic Island",
                color = Color(0xFFF5F5F7),
                fontSize = 28.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Notifikasi, media, dan status daya dalam satu kapsul.",
                color = Color(0xFF8E8E93),
                fontSize = 14.sp
            )

            Spacer(modifier = Modifier.height(28.dp))

            SectionLabel("Izin")
            Spacer(modifier = Modifier.height(10.dp))
            SettingsCard {
                PermissionRow(
                    title = "Tampil di atas aplikasi",
                    granted = overlayGranted,
                    onClick = { context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION)) }
                )
                DividerLine()
                PermissionRow(
                    title = "Akses notifikasi",
                    granted = notifListenerGranted,
                    onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    DividerLine()
                    PermissionRow(
                        title = "Izin notifikasi",
                        granted = postNotifGranted,
                        onClick = { postNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            SectionLabel("Layanan")
            Spacer(modifier = Modifier.height(10.dp))
            SettingsCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Overlay aktif",
                            color = Color(0xFFF5F5F7),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (overlayGranted) "Berjalan di latar depan" else "Butuh izin overlay",
                            color = Color(0xFF8E8E93),
                            fontSize = 12.sp
                        )
                    }
                    StatusPill(active = overlayGranted)
                }
                DividerLine()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ActionChip(
                        label = "Mulai",
                        enabled = overlayGranted,
                        modifier = Modifier.weight(1f),
                        onClick = { OverlayService.start(context) }
                    )
                    ActionChip(
                        label = "Hentikan",
                        enabled = true,
                        muted = true,
                        modifier = Modifier.weight(1f),
                        onClick = { OverlayService.stop(context) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            SectionLabel("Kalibrasi")
            Spacer(modifier = Modifier.height(10.dp))
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Model poni (water drop)", color = Color(0xFFF5F5F7), fontSize = 14.sp, modifier = Modifier.weight(1f))
                    androidx.compose.material3.Switch(
                        checked = layout.notch,
                        onCheckedChange = { on -> scope.launch { store.update { it.copy(notch = on) } } }
                    )
                }
                DividerLine()
                CalibrationSlider(
                    label = "Posisi X",
                    value = layout.offsetX.toFloat(),
                    range = -200f..200f,
                    display = "${layout.offsetX} dp",
                    onChange = { v ->
                        scope.launch { store.update { it.copy(offsetX = v.roundToInt()) } }
                    }
                )
                DividerLine()
                CalibrationSlider(
                    label = "Posisi Y",
                    value = layout.offsetY.toFloat(),
                    range = 0f..200f,
                    display = "${layout.offsetY} dp",
                    onChange = { v ->
                        scope.launch { store.update { it.copy(offsetY = v.roundToInt()) } }
                    }
                )
                DividerLine()
                CalibrationSlider(
                    label = "Lebar",
                    value = layout.widthDp.toFloat(),
                    range = 140f..360f,
                    display = "${layout.widthDp} dp",
                    onChange = { v ->
                        scope.launch { store.update { it.copy(widthDp = v.roundToInt()) } }
                    }
                )
                DividerLine()
                CalibrationSlider(
                    label = "Tinggi",
                    value = layout.heightDp.toFloat(),
                    range = 28f..72f,
                    display = "${layout.heightDp} dp",
                    onChange = { v ->
                        scope.launch { store.update { it.copy(heightDp = v.roundToInt()) } }
                    }
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            SectionLabel("Pratinjau")
            Spacer(modifier = Modifier.height(10.dp))
            SettingsCard {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .width(layout.widthDp.dp)
                            .height(layout.heightDp.dp)
                            .clip(
                                if (layout.notch) RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
                                else RoundedCornerShape((layout.heightDp / 2).dp)
                            )
                            .background(Color(0xFF000000))
                            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape((layout.heightDp / 2).dp))
                    )
                }
                Text(
                    text = "Pratinjau proporsi relatif terhadap nilai kalibrasi.",
                    color = Color(0xFF8E8E93),
                    fontSize = 12.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 0.dp).padding(bottom = 14.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        color = Color(0xFF8E8E93),
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.4.sp
    )
}

@Composable
private fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF141414))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp)),
        content = content
    )
}

@Composable
private fun DividerLine() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(Color.White.copy(alpha = 0.06f))
    )
}

@Composable
private fun PermissionRow(title: String, granted: Boolean, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Surface(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    color = Color(0xFFF5F5F7),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (granted) "Diizinkan" else "Belum diizinkan",
                    color = if (granted) Color(0xFF7DDFA3) else Color(0xFF8E8E93),
                    fontSize = 12.sp
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (granted) Color(0xFF1F3A2A) else Color(0xFF2A1F1F))
                    .border(1.dp, Color.White.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.Check else Icons.Rounded.Close,
                    contentDescription = null,
                    tint = if (granted) Color(0xFF7DDFA3) else Color(0xFF8E8E93),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun StatusPill(active: Boolean) {
    val bg = if (active) Color(0xFF1F3A2A) else Color(0xFF2A2A2A)
    val fg = if (active) Color(0xFF7DDFA3) else Color(0xFF8E8E93)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bg)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(text = if (active) "Aktif" else "Mati", color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ActionChip(
    label: String,
    enabled: Boolean,
    muted: Boolean = false,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val bg = when {
        !enabled -> Color(0xFF1A1A1A)
        muted -> Color(0xFF1A1A1A)
        else -> Color(0xFFF5F5F7)
    }
    val fg = when {
        !enabled -> Color(0xFF5A5A5A)
        muted -> Color(0xFFF5F5F7)
        else -> Color(0xFF0A0A0A)
    }
    Surface(
        onClick = {
            if (enabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            }
        },
        color = bg,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text = label, color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CalibrationSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: String,
    onChange: (Float) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                color = Color(0xFFF5F5F7),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = display,
                color = Color(0xFF8E8E93),
                fontSize = 12.sp
            )
        }
        Slider(
            value = value,
            onValueChange = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onChange(it)
            },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color(0xFFF5F5F7),
                activeTrackColor = Color(0xFFF5F5F7),
                inactiveTrackColor = Color(0xFF2C2C2E)
            )
        )
    }
}

private fun Context.isNotificationListenerEnabled(): Boolean {
    val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
    if (flat.isBlank()) return false
    val me = ComponentName(this, IslandNotificationListener::class.java).flattenToString()
    return flat.split(':').any {
        val cn = ComponentName.unflattenFromString(it)
        cn?.flattenToString() == me || it.equals(me, ignoreCase = true)
    }
}
