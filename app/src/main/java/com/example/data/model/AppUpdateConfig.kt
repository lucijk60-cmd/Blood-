package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AppUpdateConfig(
    val latestVersionCode: Long = 16L,
    val latestVersionName: String = "1.15",
    val apkDownloadUrl: String = "https://github.com/lucijk60-cmd/Blood-/releases/latest/download/app-release.apk",
    val releaseNotes: String = "নতুন সোশ্যাল ফিডে ছবি, পছন্দ, মন্তব্য, শেয়ার ও সংরক্ষণ একসাথে দেখুন।",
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
