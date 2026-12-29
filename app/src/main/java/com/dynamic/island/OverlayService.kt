package com.dynamic.island

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.media.AudioManager
import androidx.compose.ui.graphics.Color
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class OverlayService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    override val viewModelStore = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private var windowManager: WindowManager? = null
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val settings by lazy { SettingsStore(applicationContext) }

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    // Broadcast colok daya tidak membawa level baterai
                    val level = context.getSystemService(BatteryManager::class.java)
                        .getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
                    IslandState.postCharging(IslandEvent.Charging(level = level))
                }
                Intent.ACTION_POWER_DISCONNECTED -> IslandState.postCharging(null)
                Intent.ACTION_BATTERY_LOW -> announce("Baterai lemah")
                AudioManager.RINGER_MODE_CHANGED_ACTION -> if (!isInitialStickyBroadcast) {
                    announce(
                        when (intent.getIntExtra(AudioManager.EXTRA_RINGER_MODE, -1)) {
                            AudioManager.RINGER_MODE_SILENT -> "Mode senyap"
                            AudioManager.RINGER_MODE_VIBRATE -> "Mode getar"
                            else -> "Suara aktif"
                        }
                    )
                }
            }
        }
    }

    private fun announce(title: String) = IslandState.postNotification(
        IslandEvent.Notification(
            key = "system", packageName = "", appName = "Sistem", title = title, text = "",
            icon = null, contentIntent = null, accent = Color(0xFFFF9F0A),
            postedAt = System.currentTimeMillis()
        )
    )

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        startForegroundInternal()
        // Pasang ulang window tiap layanan aksesibilitas menyala atau mati
        scope.launch {
            IslandAccessibilityService.instance.collect {
                removeOverlay()
                createOverlay(it)
            }
        }
        registerPower()
        observeLayout()
        lifecycleRegistry.currentState = Lifecycle.State.STARTED
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_HIDE) {
            IslandState.collapse()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        runCatching { unregisterReceiver(powerReceiver) }
        removeOverlay()
        scope.cancel()
        viewModelStore.clear()
        super.onDestroy()
    }

    private fun startForegroundInternal() {
        val nm = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.overlay_channel_name), NotificationManager.IMPORTANCE_MIN).apply {
            description = getString(R.string.overlay_channel_desc)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }
        nm.createNotificationChannel(channel)
        val pending = PendingIntent.getActivity(
            this,
            1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.overlay_notification_title))
            .setContentText(getString(R.string.overlay_notification_text))
            .setContentIntent(pending)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun createOverlay(accessibility: IslandAccessibilityService?) {
        if (overlayView != null) return
        val host: Context = accessibility ?: this
        val wm = host.getSystemService(WINDOW_SERVICE) as WindowManager
        windowManager = wm
        val layout = IslandState.state.value.layout
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            // Hanya window aksesibilitas yang bisa menerima sentuhan di area status bar
            if (accessibility != null) WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            else WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = layout.offsetX
            y = if (layout.notch) 0 else layout.offsetY
            // Poni harus boleh menempati area potongan kamera
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else if (android.os.Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            // FLAG_NOT_FOCUSABLE keeps touches outside the island passing through to apps below.
        }
        layoutParams = params

        val view = ComposeView(host).apply {
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
            setViewTreeViewModelStoreOwner(this@OverlayService)
            setContent { IslandOverlayContent() }
        }
        overlayView = view
        wm.addView(view, params)
    }

    private fun observeLayout() {
        scope.launch {
            settings.layout.collectLatest { layout ->
                IslandState.updateLayout(layout)
                layoutParams?.let { params ->
                    params.x = layout.offsetX
                    params.y = if (layout.notch) 0 else layout.offsetY
                    overlayView?.let { v -> runCatching { windowManager?.updateViewLayout(v, params) } }
                }
            }
        }
    }

    private fun registerPower() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_LOW)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
        }
        registerReceiver(powerReceiver, filter)
    }

    private fun removeOverlay() {
        val wm = windowManager
        val view = overlayView
        if (wm != null && view != null) {
            // Clear composition before detaching to release Bitmap-backed drawables held by Compose.
            runCatching { view.disposeComposition() }
            runCatching { wm.removeViewImmediate(view) }
        }
        overlayView = null
        layoutParams = null
        windowManager = null
    }

    companion object {
        const val CHANNEL_ID = "dynamic_island_overlay"
        const val NOTIF_ID = 42
        const val ACTION_HIDE = "com.dynamic.island.action.HIDE"

        fun start(context: Context) {
            val intent = Intent(context, OverlayService::class.java)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, OverlayService::class.java))
        }
    }
}
