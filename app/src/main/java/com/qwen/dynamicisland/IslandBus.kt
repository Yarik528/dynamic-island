package com.qwen.dynamicisland

import android.graphics.Bitmap
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow

data class MediaInfo(
    val title: String,
    val artist: String,
    val art: Bitmap?,
    val isPlaying: Boolean,
    val durationMs: Long,
    val positionMs: Long,
    val positionUpdateTimeMs: Long,
    val playbackSpeed: Float,
    val packageName: String,
    val canSeek: Boolean
) {
    fun livePosition(): Long {
        if (durationMs <= 0) return 0
        if (!isPlaying) return positionMs.coerceIn(0, durationMs)
        val delta = ((SystemClock.elapsedRealtime() - positionUpdateTimeMs) * playbackSpeed).toLong()
        return (positionMs + delta).coerceIn(0, durationMs)
    }
}

data class NotifInfo(
    val key: String,
    val appName: String,
    val title: String,
    val text: String,
    val icon: Bitmap?
)

data class BatteryInfo(val level: Int, val charging: Boolean)

object IslandBus {
    val media = MutableStateFlow<MediaInfo?>(null)
    val notifications = MutableSharedFlow<NotifInfo>(extraBufferCapacity = 16)
    val battery = MutableStateFlow(BatteryInfo(0, false))
    val listenerConnected = MutableStateFlow(false)
    val serviceRunning = MutableStateFlow(false)
    val settingsChanged = MutableSharedFlow<Unit>(extraBufferCapacity = 8)

    var playPause: () -> Unit = {}
    var next: () -> Unit = {}
    var previous: () -> Unit = {}
    var seekTo: (Long) -> Unit = {}
    var openNotification: (String) -> Unit = {}

    fun resetMediaControls() {
        playPause = {}
        next = {}
        previous = {}
        seekTo = {}
        openNotification = {}
    }
}
