package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class SocialPost(
    @DocumentId val id: String = "",
    val postId: String = "",
    val userId: String = "",
    val authorName: String = "রক্তদাতা",
    val authorEmail: String = "",
    val caption: String = "",
    val imageUrl: String? = null,
    val location: String? = null,
    val tags: List<String> = emptyList(),
    val likeCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>(
            "postId" to postId,
            "userId" to userId,
            "authorName" to authorName,
            "authorEmail" to authorEmail,
            "caption" to caption,
            "tags" to tags.take(10),
            "likeCount" to likeCount.coerceAtLeast(0L)
        )
        imageUrl?.takeIf { it.isNotBlank() }?.let { map["imageUrl"] = it }
        location?.takeIf { it.isNotBlank() }?.let { map["location"] = it }
        return map
    }
}
