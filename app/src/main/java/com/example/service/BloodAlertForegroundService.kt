package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.BloodRequest
import com.example.util.EmergencyNotificationHelper
import com.example.util.EmergencyNotificationResult
import com.example.util.FirestoreProvider
import com.example.util.NotificationEligibility
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration

class BloodAlertForegroundService : Service() {

    private var firestoreListener: ListenerRegistration? = null
    private var authListener: FirebaseAuth.AuthStateListener? = null
    private var currentObservedUid: String? = null
    private var isInitialSnapshot = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createServiceNotificationChannel()
        EmergencyNotificationHelper.createNotificationChannel(applicationContext)

        authListener = FirebaseAuth.AuthStateListener { auth ->
            val user = auth.currentUser
            if (user == null) {
                stopFirestoreListener()
                currentObservedUid = null
            } else if (user.uid != currentObservedUid) {
                stopFirestoreListener()
                currentObservedUid = user.uid
                isInitialSnapshot = true
                startFirestoreRealtimeListener(user.uid, user.email)
            }
        }
        FirebaseAuth.getInstance().addAuthStateListener(authListener!!)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                SERVICE_NOTIFICATION_ID,
                buildServiceNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(SERVICE_NOTIFICATION_ID, buildServiceNotification())
        }

        val user = FirebaseAuth.getInstance().currentUser
        if (user != null && firestoreListener == null) {
            currentObservedUid = user.uid
            isInitialSnapshot = true
            startFirestoreRealtimeListener(user.uid, user.email)
        }

        return START_STICKY
    }

    private fun createServiceNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                SERVICE_CHANNEL_ID,
                "ব্লাড ডোনার অ্যালার্ট মনিটর",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "জরুরি রক্তের আবেদন পর্যবেক্ষণ ও সার্বক্ষণিক অ্যালার্ট সেবা।"
                setShowBadge(false)
            }

            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildServiceNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, SERVICE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_blood_drop_notif)
            .setContentTitle("ব্লাড ডোনার অ্যালার্ট সক্রিয়")
            .setContentText("৩০ কিমির মধ্যে জরুরি রক্তের আবেদন পর্যবেক্ষণ চলছে।")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    @Synchronized
    private fun startFirestoreRealtimeListener(uid: String, email: String?) {
        if (firestoreListener != null) return

        try {
            val db = FirestoreProvider.get(applicationContext)

            firestoreListener = db.collection("requests")
                .whereEqualTo("status", "ACTIVE")
                .addSnapshotListener { snapshots, error ->
                    if (error != null) {
                        Log.e(TAG, "Firestore listener error: ${error.code} - ${error.message}", error)
                        if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            stopFirestoreListener()
                        }
                        return@addSnapshotListener
                    }

                    if (snapshots == null) return@addSnapshotListener

                    if (isInitialSnapshot) {
                        isInitialSnapshot = false
                        for (doc in snapshots.documents) {
                            markRequestAsSeenSilently(applicationContext, doc.id)
                        }
                        return@addSnapshotListener
                    }

                    val locPrefs = getSharedPreferences("user_location_prefs", Context.MODE_PRIVATE)
                    val savedLat = if (locPrefs.contains(scopedPreferenceKey(applicationContext, "last_lat"))) locPrefs.getFloat(scopedPreferenceKey(applicationContext, "last_lat"), 0f).toDouble() else null
                    val savedLon = if (locPrefs.contains(scopedPreferenceKey(applicationContext, "last_lon"))) locPrefs.getFloat(scopedPreferenceKey(applicationContext, "last_lon"), 0f).toDouble() else null
                    val cachedGroup = locPrefs.getString(scopedPreferenceKey(applicationContext, "cached_blood_group"), null)
                    val cachedAvailable = locPrefs.getBoolean(scopedPreferenceKey(applicationContext, "cached_is_available"), false)
                    val cachedNotifEnabled = locPrefs.getBoolean(scopedPreferenceKey(applicationContext, "cached_notifications_enabled"), true)

                    val ownCreatedIds = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        .getStringSet(scopedPreferenceKey(applicationContext, KEY_OWN_CREATED_IDS), emptySet()) ?: emptySet()

                    for (dc in snapshots.documentChanges) {
                        if (dc.type != DocumentChange.Type.ADDED) continue

                        try {
                            val req = dc.document
                                .toObject(BloodRequest::class.java)
                                .copy(requestId = dc.document.id)

                            val eligibility = NotificationEligibility.shouldTriggerEmergencyAlert(
                                currentUserId = uid,
                                currentUserEmail = email,
                                donorBloodGroup = cachedGroup,
                                isAvailableDonor = cachedAvailable,
                                notificationsEnabled = cachedNotifEnabled,
                                donorLat = savedLat,
                                donorLon = savedLon,
                                request = req,
                                ownCreatedRequestIds = ownCreatedIds
                            )

                            if (!eligibility.shouldAlert) {
                                Log.d(TAG, "Skipped request ${req.requestId}: ${eligibility.reason}")
                                continue
                            }

                            val postResult = postAlertOnce(
                                context = applicationContext,
                                request = req,
                                distanceKm = eligibility.distanceKm
                            )
                            if (postResult != EmergencyNotificationResult.POSTED) {
                                Log.i(TAG, "Alert ${req.requestId} not posted: $postResult")
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Failed processing blood request change", e)
                        }
                    }
                }
        } catch (e: Exception) {
            Log.e(TAG, "Failed starting Firestore listener", e)
        }
    }

    @Synchronized
    private fun stopFirestoreListener() {
        try {
            firestoreListener?.remove()
        } catch (_: Exception) {}
        firestoreListener = null
    }

    override fun onDestroy() {
        authListener?.let { FirebaseAuth.getInstance().removeAuthStateListener(it) }
        authListener = null
        stopFirestoreListener()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "BloodAlertService"
        private const val SERVICE_NOTIFICATION_ID = 9001
        private const val SERVICE_CHANNEL_ID = "blood_alert_background_service_channel"

        const val PREFS_NAME = "blood_alert_service_prefs"
        const val KEY_NOTIFIED_IDS = "notified_req_ids"
        const val KEY_OWN_CREATED_IDS = "own_created_req_ids"
        private const val MAX_NOTIFIED_IDS = 500

        fun scopedPreferenceKey(context: Context, key: String): String {
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: "anonymous"
            return "${key}_$uid"
        }

        fun isValidCoordinate(lat: Double?, lon: Double?): Boolean =
            NotificationEligibility.isValidCoordinate(lat, lon)

        @Synchronized
        fun postAlertOnce(
            context: Context,
            request: BloodRequest,
            distanceKm: Double? = null
        ): EmergencyNotificationResult {
            val requestId = request.requestId
            if (requestId.isBlank()) return EmergencyNotificationResult.FAILED
            return try {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val ids = prefs.getStringSet(scopedPreferenceKey(context, KEY_NOTIFIED_IDS), emptySet())?.toMutableSet() ?: mutableSetOf()
                if (requestId in ids) return EmergencyNotificationResult.ALREADY_HANDLED
                val result = EmergencyNotificationHelper.sendEmergencyAlertNotification(context, request, distanceKm)
                if (result == EmergencyNotificationResult.POSTED) {
                    markRequestAsSeenSilently(context, requestId)
                }
                result
            } catch (e: Exception) {
                Log.w(TAG, "Error posting notification: ${e.message}")
                EmergencyNotificationResult.FAILED
            }
        }

        @Synchronized
        fun markRequestAsSeenSilently(context: Context, requestId: String) {
            if (requestId.isBlank()) return
            try {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val ids = prefs.getStringSet(scopedPreferenceKey(context, KEY_NOTIFIED_IDS), emptySet())?.toMutableSet() ?: mutableSetOf()
                if (requestId !in ids) {
                    ids.add(requestId)
                    val limited = ids.toList().takeLast(MAX_NOTIFIED_IDS).toSet()
                    prefs.edit().putStringSet(scopedPreferenceKey(context, KEY_NOTIFIED_IDS), limited).commit()
                }
            } catch (_: Exception) {}
        }

        @Synchronized
        fun recordOwnCreatedRequest(context: Context, requestId: String) {
            if (requestId.isBlank()) return
            try {
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val ownSet = prefs.getStringSet(scopedPreferenceKey(context, KEY_OWN_CREATED_IDS), emptySet())?.toMutableSet() ?: mutableSetOf()
                ownSet.add(requestId)

                val notifiedSet = prefs.getStringSet(scopedPreferenceKey(context, KEY_NOTIFIED_IDS), emptySet())?.toMutableSet() ?: mutableSetOf()
                notifiedSet.add(requestId)

                prefs.edit()
                    .putStringSet(scopedPreferenceKey(context, KEY_OWN_CREATED_IDS), ownSet)
                    .putStringSet(scopedPreferenceKey(context, KEY_NOTIFIED_IDS), notifiedSet)
                    .commit()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to record own created request: ${e.message}")
            }
        }

        fun saveUserLocation(context: Context, lat: Double, lon: Double) {
            try {
                val prefs = context.getSharedPreferences("user_location_prefs", Context.MODE_PRIVATE)
                prefs.edit()
                    .putFloat(scopedPreferenceKey(context, "last_lat"), lat.toFloat())
                    .putFloat(scopedPreferenceKey(context, "last_lon"), lon.toFloat())
                    .putLong(scopedPreferenceKey(context, "last_time"), System.currentTimeMillis())
                    .apply()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to save user location: ${e.message}")
            }
        }

        fun saveDonorProfileCache(
            context: Context,
            bloodGroup: String?,
            isAvailable: Boolean,
            notificationsEnabled: Boolean = true
        ) {
            try {
                val prefs = context.getSharedPreferences("user_location_prefs", Context.MODE_PRIVATE)
                val editor = prefs.edit()
                    .putBoolean(scopedPreferenceKey(context, "cached_is_available"), isAvailable)
                    .putBoolean(scopedPreferenceKey(context, "cached_notifications_enabled"), notificationsEnabled)
                if (bloodGroup != null) {
                    editor.putString(scopedPreferenceKey(context, "cached_blood_group"), bloodGroup)
                }
                editor.apply()
            } catch (_: Exception) {}
        }

        fun startService(context: Context) {
            try {
                val intent = Intent(context, BloodAlertForegroundService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Cannot start foreground service", e)
            }
        }
    }
}
