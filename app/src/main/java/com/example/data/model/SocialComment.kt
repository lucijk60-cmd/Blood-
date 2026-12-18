package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class SocialComment(
    @DocumentId val id: String = "",
    val commentId: String = "",
    val userId: String = "",
    val authorName: String = "রক্তদাতা",
    val text: String = "",
    val createdAt: Timestamp? = null
)
