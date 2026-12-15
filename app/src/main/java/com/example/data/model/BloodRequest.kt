package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class BloodRequest(
    @DocumentId val id: String = "",
    val requestId: String = "",
    val userId: String = "",
    val patientName: String = "",
    val bloodGroup: String = "A+",
    val bagsCount: Long = 1L,
    val reason: String? = null,
    val whatsappNumber: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationName: String? = null,
    val status: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>(
            "requestId" to requestId,
            "userId" to userId,
            "patientName" to patientName,
            "bloodGroup" to bloodGroup,
            "bagsCount" to bagsCount.coerceIn(1L, 10L),
            "whatsappNumber" to whatsappNumber,
            "status" to status
        )
        reason?.takeIf { it.isNotBlank() }?.let { map["reason"] = it }
        latitude?.let { map["latitude"] = it }
        longitude?.let { map["longitude"] = it }
        locationName?.takeIf { it.isNotBlank() }?.let { map["locationName"] = it }
        return map
    }
}
