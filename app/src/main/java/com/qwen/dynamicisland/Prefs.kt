package com.qwen.dynamicisland

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("island", Context.MODE_PRIVATE)

    var musicEnabled: Boolean
        get() = sp.getBoolean("music", true)
        set(v) = sp.edit().putBoolean("music", v).apply()

    var notifEnabled: Boolean
        get() = sp.getBoolean("notif", true)
        set(v) = sp.edit().putBoolean("notif", v).apply()

    var chargingEnabled: Boolean
        get() = sp.getBoolean("charging", true)
        set(v) = sp.edit().putBoolean("charging", v).apply()

    var timerEnabled: Boolean
        get() = sp.getBoolean("timer", true)
        set(v) = sp.edit().putBoolean("timer", v).apply()

    var offsetYdp: Int
        get() = sp.getInt("offset_y", 12)
        set(v) = sp.edit().putInt("offset_y", v).apply()

    var scale: Float
        get() = sp.getFloat("scale", 1f)
        set(v) = sp.edit().putFloat("scale", v).apply()

    /** Масштаб с учётом ширины экрана: самый широкий островок (360 dp) должен помещаться с полями. */
    fun fittedScale(screenWidthDp: Int): Float =
        minOf(scale, (screenWidthDp - 16) / 360f)
}
