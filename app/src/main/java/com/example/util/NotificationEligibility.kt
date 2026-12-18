package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.model.BloodRequest

data class AlertEligibilityResult(
    val shouldAlert: Boolean,
    val distanceKm: Double? = null,
    val reason: String = ""
)

object NotificationEligibility {
    const val DEFAULT_MAX_ALERT_AGE_MS = 30 * 60 * 1000L

    fun isValidCoordinate(lat: Double?, lon: Double?): Boolean {
        if (lat == null || lon == null) return false
        if (lat.isNaN() || lon.isNaN() || lat.isInfinite() || lon.isInfinite()) return false
        if (lat == 0.0 && lon == 0.0) return false
        return lat in -90.0..90.0 && lon in -180.0..180.0
    }

    fun shouldTriggerEmergencyAlert(
        currentUserId: String?,
        currentUserEmail: String?,
        donorBloodGroup: String?,
        isAvailableDonor: Boolean,
        notificationsEnabled: Boolean,
        donorLat: Double?,
        donorLon: Double?,
        request: BloodRequest,
        ownCreatedRequestIds: Set<String> = emptySet(),
        maxAgeMillis: Long = DEFAULT_MAX_ALERT_AGE_MS,
        nowMillis: Long = System.currentTimeMillis()
    ): AlertEligibilityResult {
        if (!notificationsEnabled) {
            return AlertEligibilityResult(false, reason = "notifications_disabled")
        }
        if (!isAvailableDonor) {
            return AlertEligibilityResult(false, reason = "donor_unavailable")
        }
        if (!request.status.equals("ACTIVE", ignoreCase = true)) {
            return AlertEligibilityResult(false, reason = "request_not_active")
        }
        if (request.requestId.isBlank()) {
            return AlertEligibilityResult(false, reason = "missing_request_id")
        }

        val isOwnRequest = (!currentUserId.isNullOrBlank() && request.userId == currentUserId) ||
            (!currentUserEmail.isNullOrBlank() && request.userId.equals(currentUserEmail, ignoreCase = true)) ||
            request.requestId in ownCreatedRequestIds
        if (isOwnRequest) {
            return AlertEligibilityResult(false, reason = "own_request")
        }

        if (maxAgeMillis > 0L) {
            val createdAtMillis = request.createdAt?.toDate()?.time
            if (createdAtMillis != null && (nowMillis - createdAtMillis) > maxAgeMillis) {
                return AlertEligibilityResult(false, reason = "stale_request")
            }
        }

        if (!donorBloodGroup.isNullOrBlank() && !GeoUtils.isBloodCompatible(donorBloodGroup, request.bloodGroup)) {
            return AlertEligibilityResult(false, reason = "blood_group_incompatible")
        }

        var distanceKm: Double? = null
        if (isValidCoordinate(donorLat, donorLon) && isValidCoordinate(request.latitude, request.longitude)) {
            distanceKm = GeoUtils.calculateDistanceKm(
                donorLat!!,
                donorLon!!,
                request.latitude!!,
                request.longitude!!
            )
            if (distanceKm > GeoUtils.ALERT_RADIUS_KM) {
                return AlertEligibilityResult(false, distanceKm = distanceKm, reason = "outside_30km_radius")
            }
        }

        return AlertEligibilityResult(true, distanceKm = distanceKm, reason = "eligible")
    }
}

object SafeUrlValidator {
    private val HTTP_URL_REGEX = Regex(
        "^https?://[A-Za-z0-9.-]+(:[0-9]{1,5})?(/.*)?$",
        RegexOption.IGNORE_CASE
    )

    fun isValidHttpUrl(url: String?, allowBlank: Boolean = false): Boolean {
        val trimmed = url?.trim().orEmpty()
        if (trimmed.isEmpty()) return allowBlank
        if (trimmed.length > 1000) return false
        return HTTP_URL_REGEX.matches(trimmed)
    }

    /**
     * App-update APK links must use HTTPS so that a network attacker cannot swap
     * the installer binary for a malicious one.
     */
    fun isValidHttpsUrl(url: String?, allowBlank: Boolean = false): Boolean {
        if (!isValidHttpUrl(url, allowBlank)) return false
        val trimmed = url?.trim().orEmpty()
        return trimmed.isEmpty() || trimmed.startsWith("https://", ignoreCase = true)
    }

    fun openSafeWebUrl(context: Context, url: String?): Boolean {
        val trimmed = url?.trim().orEmpty()
        if (!isValidHttpUrl(trimmed, allowBlank = false)) {
            Toast.makeText(context, "নিরাপদ ওয়েব লিংক পাওয়া যায়নি।", Toast.LENGTH_SHORT).show()
            return false
        }
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            Toast.makeText(context, "লিংকটি খোলা সম্ভব হয়নি।", Toast.LENGTH_SHORT).show()
            false
        }
    }

    fun isValidPhoneNumber(rawPhone: String?): Boolean {
        val cleaned = WhatsAppHelper.cleanPhoneNumber(rawPhone.orEmpty())
        if (cleaned.length !in 10..15) return false
        if (cleaned.startsWith("8801") && cleaned.length != 13) return false
        return true
    }
}
