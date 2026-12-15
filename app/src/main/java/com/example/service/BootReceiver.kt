package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.google.firebase.auth.FirebaseAuth

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == "android.intent.action.QUICKBOOT_POWERON"
        ) {
            // Android 14+ forbids starting dataSync foreground services directly from BOOT_COMPLETED;
            // closed-app alerts on Android 14+ are handled via high-priority FCM push delivery.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                Log.i("BootReceiver", "Skipping boot foreground service on Android 14+; FCM handles background push.")
                return
            }

            if (FirebaseAuth.getInstance().currentUser != null) {
                try {
                    BloodAlertForegroundService.startService(context)
                } catch (e: Exception) {
                    Log.w("BootReceiver", "Unable to start foreground monitor on boot: ${e.message}")
                }
            }
        }
    }
}
