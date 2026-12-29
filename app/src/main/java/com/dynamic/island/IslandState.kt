package com.dynamic.island

import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object IslandState {
    private val _state = MutableStateFlow(IslandUiState())
    val state = _state.asStateFlow()

    private val handler = Handler(Looper.getMainLooper())
    private var token = 0L
    private var hiddenMedia: String? = null
    private var hiddenLive: String? = null

    private val IslandUiState.resting: IslandEvent? get() = live ?: media

    private val IslandEvent?.isTransient
        get() = this is IslandEvent.Charging || (this is IslandEvent.Notification && !live)

    fun updateLayout(layout: OverlayLayout) = _state.update { it.copy(layout = layout) }

    fun toggleExpanded() = _state.update { it.copy(expanded = !it.expanded) }

    fun collapse() = _state.update { it.copy(expanded = false) }

    fun postNotification(event: IslandEvent.Notification) = show(event, 4500)

    fun postCharging(event: IslandEvent.Charging?) {
        _state.update { it.copy(charging = event) }
        if (event != null && !(_state.value.active is IslandEvent.Notification && _state.value.active.isTransient)) {
            show(event, 2600)
        }
    }

    private fun show(event: IslandEvent, millis: Long) {
        val current = ++token
        _state.update { it.copy(active = event, expanded = false) }
        handler.postDelayed({ if (current == token && _state.value.active.isTransient) rest() }, millis)
    }

    private fun rest() = _state.update { it.copy(active = it.resting, expanded = false) }

    fun postMedia(event: IslandEvent.Media?) {
        // Lagu yang digeser tetap tersembunyi sampai dijeda atau ganti lagu
        if (event?.isPlaying == false || event?.title != hiddenMedia) hiddenMedia = null
        val media = event?.takeIf { it.title != hiddenMedia }
        _state.update {
            val next = if (it.active.isTransient) it.active else it.live ?: media
            it.copy(media = media, active = next)
        }
    }

    fun postLive(event: IslandEvent.Notification) {
        if (event.key == hiddenLive) return
        // Status ojol tidak boleh menimpa navigasi yang sedang jalan
        if (event.kind == NotifKind.RIDE && _state.value.live?.kind == NotifKind.NAV) return
        _state.update { it.copy(live = event, active = if (it.active.isTransient) it.active else event) }
    }

    fun removeLive(key: String) {
        if (hiddenLive == key) hiddenLive = null
        _state.update {
            if (it.live?.key != key) return@update it
            val next = if (it.active?.key == key) it.media else it.active
            it.copy(live = null, active = next)
        }
    }

    fun dismissActive() {
        val active = _state.value.active ?: return
        when {
            active is IslandEvent.Media -> {
                hiddenMedia = active.title
                _state.update { it.copy(media = null) }
            }
            active is IslandEvent.Notification && active.live -> {
                hiddenLive = active.key
                _state.update { it.copy(live = null) }
            }
        }
        rest()
    }
}
