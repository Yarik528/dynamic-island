package com.qwen.dynamicisland

import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.graphics.Bitmap
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.graphics.drawable.toBitmap
import androidx.core.graphics.scale

class IslandListenerService : NotificationListenerService() {

    private var activeController: MediaController? = null
    private val pendingIntents = mutableMapOf<String, PendingIntent>()

    private val mediaCallback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: android.media.MediaMetadata?) = emitMedia()
        override fun onPlaybackStateChanged(state: PlaybackState?) = emitMedia()
        override fun onSessionDestroyed() {
            activeController = null
            refreshSessions()
        }
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        pickController(controllers)
    }

    override fun onListenerConnected() {
        IslandBus.listenerConnected.value = true
        IslandBus.playPause = {
            activeController?.let { c ->
                if (c.playbackState?.state == PlaybackState.STATE_PLAYING) {
                    c.transportControls.pause()
                } else {
                    c.transportControls.play()
                }
            }
        }
        IslandBus.next = { activeController?.transportControls?.skipToNext() }
        IslandBus.previous = { activeController?.transportControls?.skipToPrevious() }
        IslandBus.seekTo = { ms -> activeController?.transportControls?.seekTo(ms) }
        IslandBus.openNotification = { key ->
            pendingIntents.remove(key)?.let { pi ->
                runCatching { pi.send() }
            }
        }
        runCatching {
            val msm = getSystemService(MediaSessionManager::class.java)
            msm.addOnActiveSessionsChangedListener(
                sessionsListener,
                ComponentName(this, IslandListenerService::class.java)
            )
        }
        refreshSessions()
    }

    override fun onListenerDisconnected() {
        cleanup()
        requestRebind(ComponentName(this, IslandListenerService::class.java))
    }

    override fun onDestroy() {
        cleanup()
        super.onDestroy()
    }

    private fun cleanup() {
        IslandBus.listenerConnected.value = false
        IslandBus.media.value = null
        IslandBus.resetMediaControls()
        pendingIntents.clear()
        activeController?.unregisterCallback(mediaCallback)
        activeController = null
        runCatching {
            getSystemService(MediaSessionManager::class.java)
                .removeOnActiveSessionsChangedListener(sessionsListener)
        }
    }

    private fun refreshSessions() {
        val controllers = runCatching {
            getSystemService(MediaSessionManager::class.java)
                .getActiveSessions(ComponentName(this, IslandListenerService::class.java))
        }.getOrNull()
        pickController(controllers)
    }

    private fun pickController(controllers: List<MediaController>?) {
        val chosen = controllers?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: controllers?.firstOrNull()
        if (chosen?.sessionToken == activeController?.sessionToken) {
            emitMedia()
            return
        }
        activeController?.unregisterCallback(mediaCallback)
        activeController = chosen
        chosen?.registerCallback(mediaCallback)
        emitMedia()
    }

    private fun emitMedia() {
        val c = activeController
        if (c == null) {
            IslandBus.media.value = null
            return
        }
        val md = c.metadata
        val ps = c.playbackState
        val title = md?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)
            ?: md?.getString(android.media.MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: runCatching {
                val pm = packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(c.packageName, 0)).toString()
            }.getOrDefault("Без названия")
        val artist = md?.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST)
            ?: md?.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val art = (md?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: md?.getBitmap(android.media.MediaMetadata.METADATA_KEY_ART)
            ?: md?.getBitmap(android.media.MediaMetadata.METADATA_KEY_DISPLAY_ICON))
            ?.let { scaleDown(it, 256) }
        val duration = md?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        IslandBus.media.value = MediaInfo(
            title = title,
            artist = artist,
            art = art,
            isPlaying = ps?.state == PlaybackState.STATE_PLAYING,
            durationMs = if (duration > 0) duration else 0L,
            positionMs = ps?.position ?: 0L,
            positionUpdateTimeMs = ps?.lastPositionUpdateTime ?: SystemClock.elapsedRealtime(),
            playbackSpeed = ps?.playbackSpeed ?: 1f,
            packageName = c.packageName,
            canSeek = (ps?.actions ?: 0L) and PlaybackState.ACTION_SEEK_TO != 0L
        )
    }

    private fun scaleDown(bitmap: Bitmap, max: Int): Bitmap {
        if (bitmap.width <= max && bitmap.height <= max) return bitmap
        val ratio = max.toFloat() / maxOf(bitmap.width, bitmap.height)
        return bitmap.scale((bitmap.width * ratio).toInt().coerceAtLeast(1), (bitmap.height * ratio).toInt().coerceAtLeast(1))
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val n = sbn.notification ?: return
        if (sbn.packageName == packageName) return
        if (n.category == Notification.CATEGORY_TRANSPORT ||
            n.extras.containsKey(Notification.EXTRA_MEDIA_SESSION)
        ) {
            refreshSessions()
            return
        }
        if (n.flags and Notification.FLAG_FOREGROUND_SERVICE != 0) return
        val title = n.extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return
        val appName = runCatching {
            val pm = packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(sbn.packageName, 0)).toString()
        }.getOrDefault(sbn.packageName)
        val icon = runCatching { n.smallIcon?.loadDrawable(this)?.toBitmap(96, 96) }.getOrNull()
        n.contentIntent?.let { pendingIntents[sbn.key] = it }
        IslandBus.notifications.tryEmit(NotifInfo(sbn.key, appName, title, text, icon))
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        pendingIntents.remove(sbn.key)
    }
}
