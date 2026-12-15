package com.example.service

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.data.model.BloodRequest
import com.example.util.EmergencyNotificationHelper
import com.example.util.GeoUtils
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Handles incoming Firebase Cloud Messaging (FCM) high-priority push notifications.
 * Delivers instant blood request alerts with WhatsApp and Call buttons even when
 * the application is completely closed or running in background.
 */
class BloodAlertFCMService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "BloodAlertFCMService"
        private const val PREFS_FCM = "blood_alert_fcm_prefs"
        private const val KEY_CACHED_TOKEN = "cached_fcm_token"

        /**
         * Ensures current device FCM registration token is synced to the user profile in Firestore.
         */
        fun syncFCMTokenWithFirestore(context: Context, uid: String?) {
            if (uid.isNullOrBlank()) return
            try {
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    if (!task.isSuccessful) {
                        Log.w(TAG, "Fetching FCM registration token failed", task.exception)
                        return@addOnCompleteListener
                    }
                    val token = task.result
                    if (!token.isNullOrBlank()) {
                        saveFCMTokenToFirestore(context, uid, token)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to register FCM token listener", e)
            }
        }

        private fun saveFCMTokenToFirestore(context: Context, uid: String, token: String) {
            val prefs = context.getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
            val lastToken = prefs.getString(KEY_CACHED_TOKEN, null)
            if (lastToken == token) {
                // Token already synced
                return
            }

            val tokenData = mapOf(
                "fcmToken" to token,
                "userId" to uid,
                "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
            )

            val db = com.example.util.FirestoreProvider.get(context)
            db.collection("users").document(uid)
                .set(tokenData, SetOptions.merge())
                .addOnSuccessListener {
                    Log.i(TAG, "FCM token successfully registered in Firestore for user: $uid")
                    prefs.edit().putString(KEY_CACHED_TOKEN, token).apply()
                }
                .addOnFailureListener { e ->
                    Log.w(TAG, "Could not update FCM token in Firestore", e)
                }

            // Keep every signed-in device token instead of allowing one phone to overwrite another.
            val deviceId = Base64.encodeToString(
                token.toByteArray(Charsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            db.collection("users").document(uid)
                .collection("devices").document(deviceId)
                .set(
                    mapOf(
                        "token" to token,
                        "userId" to uid,
                        "platform" to "android",
                        "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
                .addOnFailureListener { e ->
                    Log.w(TAG, "Could not save per-device FCM token", e)
                }
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i(TAG, "New FCM Token received: $token")
        val uid = FirebaseAuth.getInstance().currentUser?.uid
        if (!uid.isNullOrBlank()) {
            saveFCMTokenToFirestore(applicationContext, uid, token)
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        Log.i(TAG, "FCM Message received from: ${remoteMessage.from}")

        val data = remoteMessage.data
        if (data.isEmpty()) {
            Log.d(TAG, "Empty FCM data payload")
            return
        }

        try {
            val requestId = data["requestId"] ?: return
            val currentUid = FirebaseAuth.getInstance().currentUser?.uid
            val creatorUid = data["userId"]

            // Exclude the requester themselves
            if (!currentUid.isNullOrBlank() && (creatorUid == currentUid || data["userId"] == currentUid)) {
                Log.d(TAG, "FCM received for own request ($requestId). Skipping notification.")
                return
            }

            // Exclude requests created from this device
            val servicePrefs = getSharedPreferences("blood_alert_service_prefs", Context.MODE_PRIVATE)
            val ownCreatedIds = servicePrefs.getStringSet("own_created_req_ids", emptySet()) ?: emptySet()
            if (requestId in ownCreatedIds) {
                Log.d(TAG, "FCM received for request created on this device ($requestId). Skipping.")
                return
            }

            val patientName = data["patientName"] ?: "জরুরি রক্তের প্রয়োজন"
            val bloodGroup = data["bloodGroup"] ?: "O+"
            val bagsCount = data["bagsCount"]?.toLongOrNull() ?: 1L
            val locationName = data["locationName"] ?: "হাসপাতাল / স্বাস্থ্যকেন্দ্র"
            val whatsappNumber = data["whatsappNumber"] ?: ""
            val reason = data["reason"] ?: ""
            val reqLat = data["latitude"]?.toDoubleOrNull()
            val reqLon = data["longitude"]?.toDoubleOrNull()

            val request = BloodRequest(
                requestId = requestId,
                userId = creatorUid ?: "",
                patientName = patientName,
                bloodGroup = bloodGroup,
                bagsCount = bagsCount,
                locationName = locationName,
                whatsappNumber = whatsappNumber,
                reason = reason,
                latitude = reqLat,
                longitude = reqLon
            )

            // Check donor's saved location
            val locPrefs = getSharedPreferences("user_location_prefs", Context.MODE_PRIVATE)
            val savedLat = if (locPrefs.contains("last_lat")) locPrefs.getFloat("last_lat", 0f).toDouble() else null
            val savedLon = if (locPrefs.contains("last_lon")) locPrefs.getFloat("last_lon", 0f).toDouble() else null

            val isDonorValid = BloodAlertForegroundService.isValidCoordinate(savedLat, savedLon)
            val isPatientValid = BloodAlertForegroundService.isValidCoordinate(reqLat, reqLon)

            var distanceKm: Double? = null
            if (isDonorValid && isPatientValid) {
                distanceKm = GeoUtils.calculateDistanceKm(
                    savedLat!!,
                    savedLon!!,
                    reqLat!!,
                    reqLon!!
                )
            }

            // Strict 30 KM radius enforcement
            if (distanceKm != null && distanceKm > GeoUtils.ALERT_RADIUS_KM) {
                Log.d(TAG, "Distance $distanceKm km exceeds 30 km radius. Skipping FCM alert.")
                return
            }

            // Atomic deduplication so Foreground Service or UI doesn't alert twice
            if (!BloodAlertForegroundService.claimAlertNotification(applicationContext, requestId)) {
                Log.d(TAG, "Request $requestId already claimed for notification.")
                return
            }

            // Dispatch notification with direct WhatsApp and Call buttons
            EmergencyNotificationHelper.sendEmergencyAlertNotification(
                context = applicationContext,
                request = request,
                distanceKm = distanceKm
            )

        } catch (e: Exception) {
            Log.e(TAG, "Error handling FCM message", e)
        }
    }
}
