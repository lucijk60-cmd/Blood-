package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class HomeBannerConfig(
    val imageUrl: String = "",
    val title: String = "জরুরি রক্তদানে এগিয়ে আসুন",
    val subtitle: String = "আপনার এক ব্যাগ রক্ত বাঁচাতে পারে একটি মুমূর্ষু জীবন",
    val clickActionUrl: String = "",
    @get:PropertyName("isVisible")
    @PropertyName("isVisible")
    val isVisible: Boolean = true,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "imageUrl" to imageUrl,
            "title" to title,
            "subtitle" to subtitle,
            "clickActionUrl" to clickActionUrl,
            "isVisible" to isVisible,
            "updatedBy" to updatedBy
        )
    }
}
