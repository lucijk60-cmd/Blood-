package com.example.service

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.data.model.BloodRequest
import com.example.util.EmergencyNotificationHelper
import com.example.util.FirestoreProvider
import com.example.util.NotificationEligibility
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import java.util.Date

/**
 * Handles incoming Firebase Cloud Messaging (FCM) high-priority push notifications
 * and keeps per-device FCM tokens synchronized in Firestore.
 */
class BloodAlertFCMService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "BloodAlertFCMService"
        private const val PREFS_FCM = "blood_alert_fcm_prefs"
        private const val KEY_CACHED_TOKEN = "cached_fcm_token"
        private const val KEY_CACHED_UID = "cached_fcm_uid"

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
                        saveFCMTokenToFirestore(context.applicationContext, uid, token)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to register FCM token listener", e)
            }
        }

        private fun saveFCMTokenToFirestore(context: Context, uid: String, token: String) {
            val prefs = context.getSharedPreferences(PREFS_FCM, Context.MODE_PRIVATE)
            val lastToken = prefs.getString(KEY_CACHED_TOKEN, null)
            val lastUid = prefs.getString(KEY_CACHED_UID, null)
            val db = FirestoreProvider.get(context)

            if (lastToken != token || lastUid != uid) {
                val userDocRef = db.collection("users").document(uid)
                userDocRef.get()
                    .addOnSuccessListener { snapshot ->
                        if (snapshot.exists()) {
                            userDocRef.update(
                                mapOf(
                                    "fcmToken" to token,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).addOnSuccessListener {
                                prefs.edit()
                                    .putString(KEY_CACHED_TOKEN, token)
                                    .putString(KEY_CACHED_UID, uid)
                                    .apply()
                            }.addOnFailureListener { e ->
                                Log.w(TAG, "Could not update primary FCM token in Firestore", e)
                            }
                        } else {
                            val currentUser = FirebaseAuth.getInstance().currentUser
                            val seedData = mutableMapOf<String, Any>(
                                "userId" to uid,
                                "name" to (currentUser?.displayName?.trim()?.takeIf { it.isNotBlank() }?.take(100) ?: "রক্তদাতা"),
                                "bloodGroup" to "O+",
                                "isAvailableDonor" to true,
                                "hasLocation" to false,
                                "notificationsEnabled" to true,
                                "fcmToken" to token,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            currentUser?.email?.takeIf { it.isNotBlank() }?.let { seedData["email"] = it.take(160) }
                            userDocRef.set(seedData)
                                .addOnSuccessListener {
                                    prefs.edit()
                                        .putString(KEY_CACHED_TOKEN, token)
                                        .putString(KEY_CACHED_UID, uid)
                                        .apply()
                                }
                                .addOnFailureListener { e ->
                                    Log.w(TAG, "Could not initialize user doc with FCM token", e)
                                }
                        }
                    }
                    .addOnFailureListener { e ->
                        Log.w(TAG, "Could not read user document before FCM sync", e)
                    }
            }

            // Keep every signed-in device token isolated under users/{uid}/devices/{deviceId}
            val deviceId = Base64.encodeToString(
                token.toByteArray(Charsets.UTF_8),
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            ).take(128)
            db.collection("users").document(uid)
                .collection("devices").document(deviceId)
                .set(
                    mapOf(
                        "token" to token,
                        "userId" to uid,
                        "platform" to "android",
                        "updatedAt" to FieldValue.serverTimestamp()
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
        Log.i(TAG, "New FCM Token received")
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
            val requestId = data["requestId"]?.trim().orEmpty()
            if (requestId.isBlank()) return

            val currentUser = FirebaseAuth.getInstance().currentUser
            val currentUid = currentUser?.uid
            val currentEmail = currentUser?.email
            val creatorUid = data["userId"]?.trim().orEmpty()

            val patientName = data["patientName"] ?: "জরুরি রক্তের প্রয়োজন"
            val bloodGroup = data["bloodGroup"] ?: "O+"
            val bagsCount = (data["bagsCount"]?.toLongOrNull() ?: 1L).coerceIn(1L, 10L)
            val locationName = data["locationName"] ?: "হাসপাতাল / স্বাস্থ্যকেন্দ্র"
            val whatsappNumber = data["whatsappNumber"] ?: ""
            val reason = data["reason"] ?: ""
            val reqLat = data["latitude"]?.toDoubleOrNull()
            val reqLon = data["longitude"]?.toDoubleOrNull()
            val timestampMs = data["timestamp"]?.toLongOrNull()

            val request = BloodRequest(
                requestId = requestId,
                userId = creatorUid,
                patientName = patientName,
                bloodGroup = bloodGroup,
                bagsCount = bagsCount,
                locationName = locationName,
                whatsappNumber = whatsappNumber,
                reason = reason,
                latitude = reqLat,
                longitude = reqLon,
                status = "ACTIVE",
                createdAt = timestampMs?.let { Timestamp(Date(it)) }
            )

            val locPrefs = getSharedPreferences("user_location_prefs", Context.MODE_PRIVATE)
            val latKey = BloodAlertForegroundService.scopedPreferenceKey(applicationContext, "last_lat")
            val lonKey = BloodAlertForegroundService.scopedPreferenceKey(applicationContext, "last_lon")
            val groupKey = BloodAlertForegroundService.scopedPreferenceKey(applicationContext, "cached_blood_group")
            val availableKey = BloodAlertForegroundService.scopedPreferenceKey(applicationContext, "cached_is_available")
            val notifKey = BloodAlertForegroundService.scopedPreferenceKey(applicationContext, "cached_notifications_enabled")
            val ownIdsKey = BloodAlertForegroundService.scopedPreferenceKey(applicationContext, BloodAlertForegroundService.KEY_OWN_CREATED_IDS)

            val savedLat = if (locPrefs.contains(latKey)) locPrefs.getFloat(latKey, 0f).toDouble() else null
            val savedLon = if (locPrefs.contains(lonKey)) locPrefs.getFloat(lonKey, 0f).toDouble() else null
            val cachedGroup = locPrefs.getString(groupKey, null)
            val cachedAvailable = locPrefs.getBoolean(availableKey, false)
            val cachedNotifEnabled = locPrefs.getBoolean(notifKey, true)

            val servicePrefs = getSharedPreferences(BloodAlertForegroundService.PREFS_NAME, Context.MODE_PRIVATE)
            val ownCreatedIds = servicePrefs.getStringSet(ownIdsKey, emptySet()) ?: emptySet()

            val eligibility = NotificationEligibility.shouldTriggerEmergencyAlert(
                currentUserId = currentUid,
                currentUserEmail = currentEmail,
                donorBloodGroup = cachedGroup,
                isAvailableDonor = cachedAvailable,
                notificationsEnabled = cachedNotifEnabled,
                donorLat = savedLat,
                donorLon = savedLon,
                request = request,
                ownCreatedRequestIds = ownCreatedIds
            )

            if (!eligibility.shouldAlert) {
                Log.d(TAG, "FCM alert skipped for $requestId: ${eligibility.reason}")
                return
            }

            if (!BloodAlertForegroundService.claimAlertNotification(applicationContext, requestId)) {
                Log.d(TAG, "Request $requestId already claimed for notification.")
                return
            }

            EmergencyNotificationHelper.sendEmergencyAlertNotification(
                context = applicationContext,
                request = request,
                distanceKm = eligibility.distanceKm
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error handling FCM message", e)
        }
    }
}
