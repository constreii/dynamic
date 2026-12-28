package com.dynamic.island

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object IslandState {
    private val _state = MutableStateFlow(IslandUiState())
    val state: StateFlow<IslandUiState> = _state.asStateFlow()

    private var dismissToken: Long = 0L

    fun updateLayout(layout: OverlayLayout) {
        _state.update { it.copy(layout = layout) }
    }

    fun toggleExpanded() {
        _state.update { it.copy(expanded = !it.expanded) }
    }

    fun collapse() {
        _state.update { if (it.expanded) it.copy(expanded = false) else it }
    }

    fun postNotification(event: IslandEvent.Notification) {
        dismissToken += 1
        val token = dismissToken
        _state.update { current ->
            val keepExpanded = current.expanded && current.active is IslandEvent.Notification
            current.copy(active = event, expanded = keepExpanded)
        }
        scheduleDismiss(token, event.key, 4500L)
    }

    fun postMedia(event: IslandEvent.Media?) {
        _state.update { current ->
            val nextActive = when {
                event != null -> event
                current.active is IslandEvent.Media -> null
                else -> current.active
            }
            current.copy(media = event, active = nextActive)
        }
    }

    fun postCharging(event: IslandEvent.Charging?) {
        _state.update { current ->
            val nextActive = when {
                event != null && current.active == null -> event
                event == null && current.active is IslandEvent.Charging -> current.media
                else -> current.active
            }
            current.copy(charging = event, active = nextActive)
        }
        if (event != null) {
            dismissToken += 1
            val token = dismissToken
            scheduleDismiss(token, event.key, 2600L)
        }
    }

    fun dismissActive() {
        _state.update { current ->
            val next = when (current.active) {
                is IslandEvent.Notification -> current.media ?: current.charging
                is IslandEvent.Charging -> current.media
                is IslandEvent.Media -> null
                null -> null
            }
            current.copy(active = next, expanded = false)
        }
    }

    private fun scheduleDismiss(token: Long, key: String, delayMs: Long) {
        android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
            if (token != dismissToken) return@postDelayed
            _state.update { current ->
                val active = current.active ?: return@update current
                if (active.key != key) return@update current
                val next = when (active) {
                    is IslandEvent.Notification -> current.media ?: current.charging
                    is IslandEvent.Charging -> current.media
                    is IslandEvent.Media -> current.active
                }
                val collapse = next !== active && active !is IslandEvent.Media
                current.copy(active = next, expanded = if (collapse) false else current.expanded)
            }
        }, delayMs)
    }
}
