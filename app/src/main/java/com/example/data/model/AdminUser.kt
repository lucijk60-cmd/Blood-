package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class AdminUser(
    val email: String = "",
    val role: String = "ADMIN", // "SUPER_ADMIN" or "ADMIN"
    val addedBy: String = "jabedbsjb5.ss@gmail.com",
    @ServerTimestamp val addedAt: Timestamp? = null
) {
    companion object {
        const val SUPER_ADMIN_EMAIL = "jabedbsjb5.ss@gmail.com"

        fun isSuperAdmin(email: String?): Boolean {
            return email != null && email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true)
        }
    }
}
