package com.qwen.dynamicisland

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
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
import com.qwen.dynamicisland.ui.IslandRoot
import com.qwen.dynamicisland.ui.IslandTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class IslandService : Service(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val vmStore = ViewModelStore()
    private val savedStateController = SavedStateRegistryController.create(this)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = vmStore
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var windowManager: WindowManager
    private lateinit var rootView: FrameLayout
    private lateinit var params: WindowManager.LayoutParams
    private lateinit var controller: IslandController
    private lateinit var prefs: Prefs

    private val widthHolder = FloatValueHolder()
    private val heightHolder = FloatValueHolder()
    private var widthSpring: SpringAnimation? = null
    private var heightSpring: SpringAnimation? = null
    private var batteryReceiver: BroadcastReceiver? = null

    /** Один и тот же масштаб для окна и для его содержимого. */
    private val uiScale = mutableFloatStateOf(1f)

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED

        startForegroundCompat()
        IslandBus.serviceRunning.value = true

        prefs = Prefs(this)
        controller = IslandController(this, scope)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val density = resources.displayMetrics.density
        uiScale.floatValue = prefs.fittedScale(resources.configuration.screenWidthDp)
        widthHolder.value = IslandState.Idle.widthDp * uiScale.floatValue * density
        heightHolder.value = IslandState.Idle.heightDp * uiScale.floatValue * density

        params = WindowManager.LayoutParams(
            widthHolder.value.toInt().coerceAtLeast(1),
            heightHolder.value.toInt().coerceAtLeast(1),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = (prefs.offsetYdp * density).toInt()
            title = "DynamicIsland"
            if (Build.VERSION.SDK_INT >= 28) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val composeView = ComposeView(this).apply {
            setContent {
                // fontScale = 1: окно фиксированного размера, крупный системный шрифт обрезался бы
                val scaled = Density(LocalDensity.current.density * uiScale.floatValue, fontScale = 1f)
                CompositionLocalProvider(LocalDensity provides scaled) {
                    IslandTheme {
                        IslandRoot(controller)
                    }
                }
            }
        }

        rootView = object : FrameLayout(this) {
            override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
                if (ev.action == MotionEvent.ACTION_OUTSIDE) {
                    controller.collapse()
                    return true
                }
                return super.dispatchTouchEvent(ev)
            }
        }.apply {
            setViewTreeLifecycleOwner(this@IslandService)
            setViewTreeViewModelStoreOwner(this@IslandService)
            setViewTreeSavedStateRegistryOwner(this@IslandService)
            addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        widthSpring = makeSpring(widthHolder, isWidth = true)
        heightSpring = makeSpring(heightHolder, isWidth = false)

        windowManager.addView(rootView, params)
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED

        controller.start()
        scope.launch {
            controller.state.collect { st -> resizeTo(st) }
        }
        scope.launch {
            IslandBus.settingsChanged.collect {
                params.y = (prefs.offsetYdp * resources.displayMetrics.density).toInt()
                runCatching { windowManager.updateViewLayout(rootView, params) }
                resizeTo(controller.state.value)
            }
        }

        registerBatteryReceiver()
    }

    private fun makeSpring(holder: FloatValueHolder, isWidth: Boolean): SpringAnimation =
        SpringAnimation(holder).apply {
            spring = SpringForce()
                .setStiffness(430f)
                .setDampingRatio(0.82f)
            addUpdateListener { _, value, _ ->
                val px = value.toInt().coerceAtLeast(1)
                if (isWidth) params.width = px else params.height = px
                runCatching { windowManager.updateViewLayout(rootView, params) }
            }
        }

    private fun resizeTo(st: IslandState) {
        val k = prefs.fittedScale(resources.configuration.screenWidthDp)
        uiScale.floatValue = k
        animateSize(st.widthDp * k, st.heightDp * k)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (::controller.isInitialized) resizeTo(controller.state.value)
    }

    private fun animateSize(widthDp: Float, heightDp: Float) {
        val density = resources.displayMetrics.density
        widthSpring?.animateToFinalPosition(widthDp * density)
        heightSpring?.animateToFinalPosition(heightDp * density)
    }

    private fun registerBatteryReceiver() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                val pct = if (level >= 0 && scale > 0) level * 100 / scale
                else IslandBus.battery.value.level
                val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, -1)
                val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                val charging = when {
                    plugged >= 0 -> plugged != 0
                    status >= 0 -> status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    else -> IslandBus.battery.value.charging
                }
                IslandBus.battery.value = BatteryInfo(pct, charging)
                if (intent.action == Intent.ACTION_POWER_CONNECTED) {
                    controller.onPowerConnected(pct)
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        batteryReceiver = receiver
    }

    private fun startForegroundCompat() {
        val channelId = "island_service"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(channelId, "Островок", NotificationManager.IMPORTANCE_LOW)
        )
        val contentIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification: Notification = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Dynamic Island активен")
            .setContentText("Островок показывается поверх приложений")
            .setOngoing(true)
            .setContentIntent(contentIntent)
            .build()
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(this, 1, notification, type)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        IslandBus.serviceRunning.value = false
        scope.cancel()
        controller.stop()
        widthSpring?.cancel()
        heightSpring?.cancel()
        batteryReceiver?.let { runCatching { unregisterReceiver(it) } }
        runCatching { windowManager.removeView(rootView) }
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        vmStore.clear()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, IslandService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, IslandService::class.java))
        }
    }
}
