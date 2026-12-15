package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AdminUser(
    val email: String = "",
    val role: String = "ADMIN", // "SUPER_ADMIN" or "ADMIN"
    val addedBy: String = SUPER_ADMIN_EMAIL,
    @ServerTimestamp val addedAt: Timestamp? = null
) {
    companion object {
        const val SUPER_ADMIN_EMAIL = "jabedbsjb5.ss@gmail.com"

        fun isSuperAdmin(email: String?): Boolean {
            return email != null && email.trim().equals(SUPER_ADMIN_EMAIL, ignoreCase = true)
        }
    }
}
