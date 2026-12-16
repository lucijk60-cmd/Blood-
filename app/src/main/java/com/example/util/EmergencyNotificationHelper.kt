package com.example.util

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.data.model.BloodRequest
import com.example.ui.alert.WhatsAppTrampolineActivity

/**
 * Standard App-Style Push Notification Helper.
 * Delivers clean, modern Android heads-up push notifications (matching apps like WhatsApp/Uber/Foodpanda),
 * equipped with direct 1-click WhatsApp messaging and direct phone dialer actions.
 */
object EmergencyNotificationHelper {
    private const val TAG = "EmergencyNotification"
    // Versioned channel avoids inheriting a previously disabled/low-importance channel setting.
    const val CHANNEL_ID = "blood_donation_request_channel_v2"
    private const val CHANNEL_NAME = "জরুরি রক্তের নোটিফিকেশন"
    private const val CHANNEL_DESC = "রক্তের জন্য আবেদন করা মাত্রই তাৎক্ষণিক নোটিফিকেশন ও হোয়াটসঅ্যাপ সংযোগ।"

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val importance = NotificationManager.IMPORTANCE_HIGH
            val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_COMMUNICATION_INSTANT)
                .build()

            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, importance).apply {
                description = CHANNEL_DESC
                enableLights(true)
                lightColor = android.graphics.Color.RED
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 300, 200, 300)
                setSound(defaultSoundUri, audioAttributes)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PRIVATE
            }

            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * Dispatches a standard modern notification to the user's status bar / heads-up banner.
     * Features direct 1-click WhatsApp messaging and direct dialing.
     */
    fun sendEmergencyAlertNotification(
        context: Context,
        request: BloodRequest,
        distanceKm: Double? = null
    ) {
        // Ensure channel exists
        createNotificationChannel(context)

        // 1. Gently wake the device screen so the notification banner is immediately visible
        try {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
            @Suppress("DEPRECATION")
            val wakeLock = powerManager?.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                        PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        PowerManager.ON_AFTER_RELEASE,
                "BloodAlert:NotificationWakeLock"
            )
            wakeLock?.acquire(4000L) // 4 seconds screen wakeup
        } catch (e: Exception) {
            Log.w(TAG, "Screen wakeup failed: ${e.message}")
        }

        val bagsText = GeoUtils.toBengaliNumber(request.bagsCount)
        val distanceInfo = if (distanceKm != null) " • ${GeoUtils.formatDistanceBengali(distanceKm)} দূরে" else ""
        val title = "🩸 জরুরি রক্তের প্রয়োজন [${request.bloodGroup}]"
        val contentText = "${request.patientName}-এর জন্য $bagsText ব্যাগ ${request.bloodGroup} রক্ত প্রয়োজন$distanceInfo"

        val locationText = request.locationName?.takeIf { it.isNotBlank() } ?: "জরুরি বিভাগ / হাসপাতাল"
        val reasonText = request.reason?.takeIf { it.isNotBlank() } ?: "জরুরি রক্তের প্রয়োজন"

        val expandedBody = buildString {
            append("👤 রোগী: ${request.patientName}\n")
            append("🩸 রক্তের গ্রুপ: ${request.bloodGroup} ($bagsText ব্যাগ)\n")
            append("🏥 স্থান: $locationText\n")
            append("📝 কারণ: $reasonText\n")
            if (distanceKm != null) {
                append("📍 দূরত্ব: প্রায় ${GeoUtils.formatDistanceBengali(distanceKm)}\n")
            }
            append("📞 হোয়াটসঅ্যাপ: ${request.whatsappNumber}\n\n")
            append("👉 নিচের \"WhatsApp\" বাটনে চাপ দিয়ে সরাসরি যোগাযোগ করুন।")
        }

        // 2. Main Tap Intent: Opens the app directly to the Blood Requests home screen
        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("EXTRA_REQ_ID", request.requestId)
            putExtra("EXTRA_PATIENT_NAME", request.patientName)
            putExtra("EXTRA_BLOOD_GROUP", request.bloodGroup)
            putExtra("EXTRA_BAGS_COUNT", request.bagsCount)
            putExtra("EXTRA_LOCATION_NAME", request.locationName)
            putExtra("EXTRA_WHATSAPP", request.whatsappNumber)
            putExtra("EXTRA_REASON", request.reason)
            distanceKm?.let { putExtra("EXTRA_DISTANCE_KM", it) }
        }

        val contentPendingIntent = PendingIntent.getActivity(
            context,
            request.requestId.hashCode(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 3. Direct WhatsApp Action: Opens WhatsApp directly with pre-filled message via Trampoline Activity
        val waIntent = Intent(context, WhatsAppTrampolineActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(WhatsAppTrampolineActivity.EXTRA_PHONE, request.whatsappNumber)
            putExtra(WhatsAppTrampolineActivity.EXTRA_PATIENT, request.patientName)
            putExtra(WhatsAppTrampolineActivity.EXTRA_GROUP, request.bloodGroup)
            putExtra(WhatsAppTrampolineActivity.EXTRA_BAGS, request.bagsCount)
        }
        val waPendingIntent = PendingIntent.getActivity(
            context,
            request.requestId.hashCode() + 1,
            waIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // 4. Direct Call Action: Opens dialer with requester phone number
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${request.whatsappNumber}")).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val dialPendingIntent = PendingIntent.getActivity(
            context,
            request.requestId.hashCode() + 2,
            dialIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_more)
            .setColor(0xFFC62828.toInt())
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .setBigContentTitle(title)
                    .setSummaryText(request.bloodGroup)
                    .bigText(expandedBody)
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setVibrate(longArrayOf(0, 300, 200, 300))
            .addAction(
                android.R.drawable.ic_menu_send,
                "💬 WhatsApp",
                waPendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_call,
                "📞 সরাসরি কল",
                dialPendingIntent
            )

        // 5. Add Google Maps Navigation action if location coordinates are available
        if (request.latitude != null && request.longitude != null) {
            val mapUri = Uri.parse("https://www.google.com/maps/dir/?api=1&destination=${request.latitude},${request.longitude}")
            val mapIntent = Intent(Intent.ACTION_VIEW, mapUri).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            val mapPendingIntent = PendingIntent.getActivity(
                context,
                request.requestId.hashCode() + 3,
                mapIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                android.R.drawable.ic_dialog_map,
                "📍 ম্যাপ",
                mapPendingIntent
            )
        }

        val notification = builder.build()

        // 6. Post notification if permission granted (Android 13+ check)
        var canPost = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    android.Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                canPost = false
                Log.w(TAG, "POST_NOTIFICATIONS permission not granted. Notification display skipped.")
            }
        }

        if (canPost) {
            try {
                NotificationManagerCompat.from(context).notify(
                    request.requestId.hashCode(),
                    notification
                )
                Log.i(TAG, "Standard notification posted for request: ${request.requestId}")
            } catch (e: Exception) {
                Log.w(TAG, "Notification post failed: ${e.message}")
            }
        }
    }

    /**
     * Sends an immediate test notification with sound, vibration, and WhatsApp/Call actions
     * to verify speaker, notifications channel, and lockscreen alert functionality.
     */
    fun sendTestNotification(context: Context) {
        val testRequest = BloodRequest(
            requestId = "test_alert_" + System.currentTimeMillis(),
            patientName = "টেস্ট রোগী (পরীক্ষামূলক অ্যালার্ট)",
            bloodGroup = "O+",
            bagsCount = 1,
            locationName = "ঢাকা মেডিকেল কলেজ হাসপাতাল",
            whatsappNumber = "01700000000",
            reason = "নোটিফিকেশন সিস্টেম ও সাউন্ড সফলভাবে সক্রিয় রয়েছে!",
            latitude = 23.7259,
            longitude = 90.3976
        )
        sendEmergencyAlertNotification(context, testRequest, distanceKm = 2.5)
    }
}
