package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class AppUpdateConfig(
    val latestVersionCode: Long = 1L,
    val latestVersionName: String = "1.0",
    val apkDownloadUrl: String = "https://ais-pre-gxvkcnzzssukodnc4psclm-689849271941.europe-west1.run.app/BloodAlert.apk",
    val releaseNotes: String = "জরুরি রক্তের নোটিফিকেশন ও দ্রুত হোয়াটসঅ্যাপ যোগাযোগ সুবিধা।",
    val forceUpdate: Boolean = false,
    val updatedBy: String = "jabedbsjb5.ss@gmail.com",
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
