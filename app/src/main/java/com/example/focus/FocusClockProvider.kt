package com.example.focus

import android.content.Context
import android.os.SystemClock
import android.provider.Settings

/**
 * Clock abstraction pairing monotonic uptime (SystemClock.elapsedRealtime, which continues
 * advancing accurately while the screen is off or the device enters deep sleep / Doze)
 * with wall-clock timestamps and OS boot count for deterministic reboot detection.
 */
interface FocusClock {
    fun elapsedRealtimeMs(): Long
    fun wallTimeMs(): Long
    fun bootCount(): Int
}

class AndroidFocusClock(private val context: Context) : FocusClock {
    private val appContext = context.applicationContext

    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()

    override fun wallTimeMs(): Long = System.currentTimeMillis()

    override fun bootCount(): Int = try {
        Settings.Global.getInt(appContext.contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (_: Exception) {
        -1
    }
}
