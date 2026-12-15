package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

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
    /** One of: none, vivid, warm, cool, mono (applied when the photo is displayed). */
    val filter: String = "none",
    val likeCount: Long = 0L,
    val likedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "postId" to postId,
        "userId" to userId,
        "authorName" to authorName,
        "authorEmail" to authorEmail,
        "caption" to caption,
        "imageUrl" to imageUrl,
        "location" to location,
        "tags" to tags,
        "filter" to filter,
        "likeCount" to likedBy.size.toLong(),
        "likedBy" to likedBy
    )
}
