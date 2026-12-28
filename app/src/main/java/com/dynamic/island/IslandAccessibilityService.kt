package com.dynamic.island

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.flow.MutableStateFlow

class IslandAccessibilityService : AccessibilityService() {
    override fun onServiceConnected() {
        instance.value = this
    }

    // Layanan ini hanya dipakai untuk token window, event sengaja diabaikan
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        instance.value = null
        return super.onUnbind(intent)
    }

    companion object {
        val instance = MutableStateFlow<IslandAccessibilityService?>(null)
    }
}
