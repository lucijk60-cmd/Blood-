package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val name: String = "",
    val bloodGroup: String = "O+",
    val phone: String? = null,
    @get:PropertyName("isAvailableDonor")
    @PropertyName("isAvailableDonor")
    val isAvailableDonor: Boolean = true,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val hasLocation: Boolean = false,
    val locationName: String? = null,
    val notificationsEnabled: Boolean = true,
    val fcmToken: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>(
            "userId" to userId,
            "email" to email,
            "name" to name,
            "bloodGroup" to bloodGroup,
            "isAvailableDonor" to isAvailableDonor,
            "hasLocation" to hasLocation,
            "notificationsEnabled" to notificationsEnabled
        )
        phone?.takeIf { it.isNotBlank() }?.let { map["phone"] = it }
        latitude?.let { map["latitude"] = it }
        longitude?.let { map["longitude"] = it }
        locationName?.takeIf { it.isNotBlank() }?.let { map["locationName"] = it }
        fcmToken?.takeIf { it.isNotBlank() }?.let { map["fcmToken"] = it }
        return map
    }
}
