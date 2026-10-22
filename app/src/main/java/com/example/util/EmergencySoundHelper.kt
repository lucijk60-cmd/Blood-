package com.example.util

import android.content.Context

/**
 * Emergency sound manager - silenced per user instruction to use standard app notifications
 * (like WhatsApp / Imo / Messenger) instead of loud siren alarms.
 */
object EmergencySoundHelper {
    fun isAlarmPlaying(): Boolean = false

    fun playEmergencyAlarm(context: Context) {
        // Disabled: No loud sirens or alarm buzzers per user request
    }

    fun stopEmergencyAlarm() {
        // No-op
    }
}
