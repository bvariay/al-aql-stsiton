package com.alaqel.station.security

import android.content.Context
import com.alaqel.station.BuildConfig

/**
 * Time-limited trial. The expiry date is fixed at build time (BuildConfig.TRIAL_EXPIRES_AT).
 * Moving the device clock backwards is detected and treated as expiry.
 */
object TrialGuard {
    private const val DAY_MS = 24L * 60 * 60 * 1000

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("al_trial", Context.MODE_PRIVATE)

    val hasExpiry: Boolean get() = BuildConfig.TRIAL_EXPIRES_AT > 0L

    fun isExpired(context: Context): Boolean {
        val expiry = BuildConfig.TRIAL_EXPIRES_AT
        if (expiry <= 0L) return false
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val lastSeen = p.getLong("last_seen", 0L)
        if (now < lastSeen - DAY_MS) p.edit().putBoolean("tampered", true).apply()
        if (p.getBoolean("tampered", false)) return true
        if (now > lastSeen) p.edit().putLong("last_seen", now).apply()
        return now >= expiry
    }

    fun daysLeft(): Int {
        val expiry = BuildConfig.TRIAL_EXPIRES_AT
        if (expiry <= 0L) return Int.MAX_VALUE
        return ((expiry - System.currentTimeMillis()) / DAY_MS).toInt().coerceAtLeast(0)
    }
}
