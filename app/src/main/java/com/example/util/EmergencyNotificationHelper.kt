package com.example.util

import android.Manifest
import android.annotation.SuppressLint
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
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.BloodRequest
import com.example.ui.alert.WhatsAppTrampolineActivity

enum class EmergencyNotificationResult {
    READY_TO_POST,
    POSTED,
    ALREADY_HANDLED,
    PERMISSION_DENIED,
    APP_NOTIFICATIONS_DISABLED,
    CHANNEL_DISABLED,
    FAILED
}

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

    fun notificationAvailability(context: Context): EmergencyNotificationResult {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return EmergencyNotificationResult.PERMISSION_DENIED
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return EmergencyNotificationResult.APP_NOTIFICATIONS_DISABLED
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID)?.importance == NotificationManager.IMPORTANCE_NONE) {
                return EmergencyNotificationResult.CHANNEL_DISABLED
            }
        }
        return EmergencyNotificationResult.READY_TO_POST
    }

    @SuppressLint("MissingPermission")
    fun sendEmergencyAlertNotification(
        context: Context,
        request: BloodRequest,
        distanceKm: Double? = null
    ): EmergencyNotificationResult {
        createNotificationChannel(context)
        val availability = notificationAvailability(context)
        if (availability != EmergencyNotificationResult.READY_TO_POST) return availability

        val bagsText = GeoUtils.toBengaliNumber(request.bagsCount)
        val distanceInfo = if (distanceKm != null) " • ${GeoUtils.formatDistanceBengali(distanceKm)} দূরে" else ""
        val title = "জরুরি রক্তের প্রয়োজন [${request.bloodGroup}]"
        val contentText = "${request.patientName}-এর জন্য $bagsText ব্যাগ ${request.bloodGroup} রক্ত প্রয়োজন$distanceInfo"

        val locationText = request.locationName?.takeIf { it.isNotBlank() } ?: "জরুরি বিভাগ / হাসপাতাল"
        val reasonText = request.reason?.takeIf { it.isNotBlank() } ?: "জরুরি রক্তের প্রয়োজন"

        val expandedBody = buildString {
            append("রোগী: ${request.patientName}\n")
            append("রক্তের গ্রুপ: ${request.bloodGroup} ($bagsText ব্যাগ)\n")
            append("স্থান: $locationText\n")
            append("কারণ: $reasonText\n")
            if (distanceKm != null) {
                append("দূরত্ব: প্রায় ${GeoUtils.formatDistanceBengali(distanceKm)}\n")
            }
            append("হোয়াটসঅ্যাপ: ${request.whatsappNumber}\n\n")
            append("নিচের \"WhatsApp\" বাটনে চাপ দিয়ে সরাসরি যোগাযোগ করুন।")
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("EXTRA_REQ_ID", request.requestId)
            putExtra("EXTRA_PATIENT_NAME", request.patientName)
            putExtra("EXTRA_BLOOD_GROUP", request.bloodGroup)
            putExtra("EXTRA_BAGS_COUNT", request.bagsCount)
            putExtra("EXTRA_LOCATION_NAME", request.locationName)
            putExtra("EXTRA_WHATSAPP", request.whatsappNumber)
            putExtra("EXTRA_REASON", request.reason)
            request.latitude?.let { putExtra("EXTRA_LAT", it) }
            request.longitude?.let { putExtra("EXTRA_LON", it) }
            distanceKm?.let { putExtra("EXTRA_DISTANCE_KM", it) }
        }

        val contentPendingIntent = PendingIntent.getActivity(
            context,
            request.requestId.hashCode(),
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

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

        val cleanedDialNumber = WhatsAppHelper.cleanPhoneNumber(request.whatsappNumber)
            .ifBlank { request.whatsappNumber.filter { it.isDigit() || it == '+' } }
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$cleanedDialNumber")).apply {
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
            .setSmallIcon(R.drawable.ic_blood_drop_notif)
            .setColor(0xFFB71C1C.toInt())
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
                "WhatsApp",
                waPendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_call,
                "সরাসরি কল",
                dialPendingIntent
            )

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
                "ম্যাপ",
                mapPendingIntent
            )
        }

        val notification = builder.build()

        return try {
            NotificationManagerCompat.from(context).notify(request.requestId.hashCode(), notification)
            EmergencyNotificationResult.POSTED
        } catch (e: Exception) {
            Log.w(TAG, "Notification post failed: ${e.message}")
            EmergencyNotificationResult.FAILED
        }
    }

    @SuppressLint("MissingPermission")
    fun sendTestNotification(context: Context): EmergencyNotificationResult {
        createNotificationChannel(context)
        val availability = notificationAvailability(context)
        if (availability != EmergencyNotificationResult.READY_TO_POST) return availability
        return try {
            val diagnostic = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_blood_drop_notif)
                .setContentTitle("নোটিফিকেশন পরীক্ষা")
                .setContentText("এই ডিভাইসে নোটিফিকেশন প্রদর্শন করা যাচ্ছে।")
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(context).notify(0xB10D, diagnostic)
            EmergencyNotificationResult.POSTED
        } catch (e: Exception) {
            Log.w(TAG, "Diagnostic notification failed: ${e.message}")
            EmergencyNotificationResult.FAILED
        }
    }
}
