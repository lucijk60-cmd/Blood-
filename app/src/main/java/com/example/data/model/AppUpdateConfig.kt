package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AppUpdateConfig(
    val latestVersionCode: Long = 15L,
    val latestVersionName: String = "1.14",
    val apkDownloadUrl: String = "https://github.com/lucijk60-cmd/Blood-/releases/latest/download/app-release.apk",
    val releaseNotes: String = "হোমে জরুরি রক্তের আবেদন ও কমিউনিটি মিডিয়া একসাথে দেখুন।",
    val forceUpdate: Boolean = false,
    val updatedBy: String = AdminUser.SUPER_ADMIN_EMAIL,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "latestVersionCode" to latestVersionCode,
            "latestVersionName" to latestVersionName,
            "apkDownloadUrl" to apkDownloadUrl,
            "releaseNotes" to releaseNotes,
            "forceUpdate" to forceUpdate,
            "updatedBy" to updatedBy
        )
    }
}
