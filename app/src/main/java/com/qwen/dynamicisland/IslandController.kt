package com.qwen.dynamicisland

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class TimerUi(
    val remainingMs: Long = 0,
    val totalMs: Long = 0,
    val running: Boolean = false
) {
    val active: Boolean get() = totalMs > 0 && (running || remainingMs > 0)
}

class IslandController(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val prefs = Prefs(context)

    private val _state = MutableStateFlow<IslandState>(IslandState.Idle)
    val state: StateFlow<IslandState> = _state

    private val _timer = MutableStateFlow(TimerUi())
    val timer: StateFlow<TimerUi> = _timer

    private var transientJob: Job? = null
    private var collapseJob: Job? = null
    private var timerJob: Job? = null
    private var timerEndAt = 0L

    fun start() {
        scope.launch { IslandBus.media.collect { onMediaChanged(it) } }
        scope.launch { IslandBus.notifications.collect { onNotification(it) } }
    }

    fun stop() {
        transientJob?.cancel()
        collapseJob?.cancel()
        timerJob?.cancel()
    }

    private fun onMediaChanged(media: MediaInfo?) {
        when (_state.value) {
            is IslandState.Player -> {
                if (media == null) settle() else poke()
            }
            is IslandState.Charging, is IslandState.Notif, is IslandState.TimerDone, is IslandState.Dashboard -> Unit
            else -> settle()
        }
    }

    private fun onNotification(info: NotifInfo) {
        if (!prefs.notifEnabled) return
        if (isExpanded()) return
        showTransient(IslandState.Notif(info), 4200)
    }

    fun onPowerConnected(level: Int) {
        if (!prefs.chargingEnabled) return
        if (isExpanded()) return
        showTransient(IslandState.Charging(level), 4000)
    }

    private fun showTransient(state: IslandState, durationMs: Long) {
        transientJob?.cancel()
        _state.value = state
        transientJob = scope.launch {
            delay(durationMs)
            settle()
        }
    }

    private fun isExpanded(): Boolean = when (_state.value) {
        is IslandState.Player, is IslandState.Dashboard, is IslandState.TimerDone -> true
        else -> false
    }

    private fun persistentState(): IslandState {
        val media = IslandBus.media.value
        return when {
            _timer.value.active && prefs.timerEnabled -> IslandState.TimerCompact
            media != null && media.isPlaying && prefs.musicEnabled -> IslandState.Music
            else -> IslandState.Idle
        }
    }

    fun settle() {
        transientJob?.cancel()
        collapseJob?.cancel()
        _state.value = persistentState()
    }

    private fun enterExpanded(state: IslandState, timeoutMs: Long = 9000) {
        transientJob?.cancel()
        collapseJob?.cancel()
        _state.value = state
        collapseJob = scope.launch {
            delay(timeoutMs)
            settle()
        }
    }

    private fun poke() {
        if (!isExpanded()) return
        collapseJob?.cancel()
        collapseJob = scope.launch {
            delay(9000)
            settle()
        }
    }

    fun tap() {
        when (val s = _state.value) {
            is IslandState.Idle, is IslandState.TimerCompact, is IslandState.Charging -> openDashboard()
            is IslandState.Music -> if (IslandBus.media.value != null) enterExpanded(IslandState.Player) else openDashboard()
            is IslandState.Notif -> {
                IslandBus.openNotification(s.info.key)
                settle()
            }
            is IslandState.TimerDone -> settle()
            is IslandState.Player, is IslandState.Dashboard -> poke()
        }
    }

    fun longPress() = openDashboard()

    fun collapse() = settle()

    fun openDashboard() = enterExpanded(IslandState.Dashboard)

    fun openPlayer() {
        if (IslandBus.media.value != null) enterExpanded(IslandState.Player)
    }

    fun playPause() {
        IslandBus.playPause()
        poke()
    }

    fun next() {
        IslandBus.next()
        poke()
    }

    fun previous() {
        IslandBus.previous()
        poke()
    }

    fun seekTo(ms: Long) {
        IslandBus.seekTo(ms)
        poke()
    }

    fun startTimer(minutes: Int) {
        val total = minutes * 60_000L
        timerEndAt = SystemClock.elapsedRealtime() + total
        _timer.value = TimerUi(total, total, true)
        runTimer()
        poke()
    }

    fun pauseTimer() {
        val remaining = (timerEndAt - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        timerJob?.cancel()
        _timer.value = _timer.value.copy(remainingMs = remaining, running = false)
        poke()
    }

    fun resumeTimer() {
        val t = _timer.value
        if (t.remainingMs <= 0) return
        timerEndAt = SystemClock.elapsedRealtime() + t.remainingMs
        _timer.value = t.copy(running = true)
        runTimer()
        poke()
    }

    fun resetTimer() {
        timerJob?.cancel()
        _timer.value = TimerUi()
        if (_state.value is IslandState.TimerCompact || _state.value is IslandState.TimerDone) settle() else poke()
    }

    private fun runTimer() {
        timerJob?.cancel()
        timerJob = scope.launch {
            while (isActive) {
                val remaining = (timerEndAt - SystemClock.elapsedRealtime()).coerceAtLeast(0)
                _timer.value = _timer.value.copy(remainingMs = remaining, running = remaining > 0)
                if (remaining <= 0) {
                    onTimerFinished()
                    break
                }
                delay(250)
            }
        }
    }

    private fun onTimerFinished() {
        _timer.value = TimerUi()
        vibrate()
        enterExpanded(IslandState.TimerDone, 12_000)
    }

    private fun vibrate() {
        val vibrator = context.getSystemService(Vibrator::class.java) ?: return
        val pattern = longArrayOf(0, 120, 90, 120, 90, 240)
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        }
    }
}
