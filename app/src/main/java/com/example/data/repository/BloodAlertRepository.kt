package com.example.data.repository

import android.util.Log
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.model.AdminUser
import com.example.data.model.AppUpdateConfig
import com.example.data.model.BloodRequest
import com.example.data.model.HomeBannerConfig
import com.example.data.model.SocialComment
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import com.example.util.FirestoreProvider
import com.example.util.SafeUrlValidator
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.concurrent.atomic.AtomicBoolean
import java.util.UUID

sealed interface RequestsFeedState {
    data object Loading : RequestsFeedState
    data class Ready(val requests: List<BloodRequest>) : RequestsFeedState
    data class Error(val message: String) : RequestsFeedState
}

sealed interface SocialFeedState {
    data object Loading : SocialFeedState
    data class Ready(val posts: List<SocialPost>) : SocialFeedState
    data class Error(val message: String, val errorCode: String? = null) : SocialFeedState
}

sealed interface SocialCommentsState {
    data object Loading : SocialCommentsState
    data class Ready(val comments: List<SocialComment>) : SocialCommentsState
    data class Error(val message: String) : SocialCommentsState
}

class BloodAlertRepository(
    private val context: Context,
    private val db: FirebaseFirestore
) {

    constructor(context: Context) : this(
        context = context.applicationContext,
        db = FirestoreProvider.get(context)
    )

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("রক্তদাতা বা গ্রহীতাকে অবশ্যই Google অ্যাকান্টে সাইন ইন থাকতে হবে।")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = callbackFlow {
        val docRef = db.collection("users").document(userId)
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, docRef.path)
                trySend(null)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                trySend(snapshot.toObject(UserProfile::class.java))
            } else {
                trySend(null)
            }
        }
        awaitClose { registration.remove() }
    }.catch { error ->
        if (error is Exception) {
            handleFirestoreError(error, OperationType.GET, "users/$userId")
        }
        emit(null)
    }

    suspend fun saveUserProfile(profile: UserProfile): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        return try {
            val cleanGroup = profile.bloodGroup.trim().uppercase()
            if (cleanGroup !in VALID_BLOOD_GROUPS) {
                return Result.failure(IllegalArgumentException("সঠিক রক্তের গ্রুপ নির্বাচন করুন।"))
            }
            val existingSnapshot = docRef.get().await()
            val payload = profile.copy(
                name = profile.name.trim().ifBlank { "রক্তদাতা" }.take(100),
                bloodGroup = cleanGroup
            ).toMap().toMutableMap()
            payload["userId"] = uid
            auth.currentUser?.email?.let { payload["email"] = it }
            if (!existingSnapshot.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
            } else {
                existingSnapshot.get("createdAt")?.let { payload["createdAt"] = it }
            }
            payload["updatedAt"] = FieldValue.serverTimestamp()

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun autoSyncUserProfile(
        uid: String,
        name: String?,
        email: String?,
        latitude: Double? = null,
        longitude: Double? = null,
        locationName: String? = null
    ): Result<Unit> {
        val docRef = db.collection("users").document(uid)
        return try {
            val existing = docRef.get().await()
            val updates = mutableMapOf<String, Any>(
                "userId" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!existing.exists()) {
                updates["createdAt"] = FieldValue.serverTimestamp()
                updates["name"] = name?.trim()?.takeIf { it.isNotBlank() }?.take(100) ?: "রক্তদাতা"
                updates["isAvailableDonor"] = true
                updates["notificationsEnabled"] = true
                updates["bloodGroup"] = "O+"
                updates["hasLocation"] = false
            } else {
                existing.get("createdAt")?.let { updates["createdAt"] = it }
                if (!existing.contains("isAvailableDonor")) updates["isAvailableDonor"] = true
                if (!existing.contains("notificationsEnabled")) updates["notificationsEnabled"] = true
            }
            email?.takeIf { it.isNotBlank() }?.let { updates["email"] = it.take(160) }
            if (latitude != null && longitude != null &&
                latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
                !(latitude == 0.0 && longitude == 0.0)
            ) {
                updates["latitude"] = latitude
                updates["longitude"] = longitude
                updates["hasLocation"] = true
                locationName?.trim()?.takeIf { it.isNotBlank() }?.let {
                    updates["locationName"] = it.take(180)
                }
            }
            docRef.set(updates, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeActiveRequestsState(): Flow<RequestsFeedState> = callbackFlow {
        trySend(RequestsFeedState.Loading)
        val firstCallback = CompletableDeferred<Unit>()
        val timeoutJob = launch {
            val received = withTimeoutOrNull(15_000L) {
                firstCallback.await()
                true
            } ?: false
            if (!received) {
                trySend(RequestsFeedState.Error("সার্ভার থেকে আবেদন পেতে ১৫ সেকেন্ডের বেশি সময় লাগছে। সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।"))
            }
        }
        val query = db.collection("requests").whereEqualTo("status", "ACTIVE")
        val registration = query.addSnapshotListener { snapshot, error ->
            firstCallback.complete(Unit)
            timeoutJob.cancel()
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "requests")
                trySend(
                    RequestsFeedState.Error(
                        error.localizedMessage ?: "সক্রিয় আবেদন লোড করা যায়নি।"
                    )
                )
                return@addSnapshotListener
            }
            if (snapshot == null) {
                trySend(RequestsFeedState.Error("সার্ভার থেকে আবেদনের তথ্য পাওয়া যায়নি। আবার চেষ্টা করুন।"))
                return@addSnapshotListener
            }
            var malformedDocuments = 0
            val list = snapshot.documents.mapNotNull { doc ->
                try {
                    doc.toObject(BloodRequest::class.java)?.copy(
                        requestId = doc.id,
                        createdAt = doc.getTimestamp(
                            "createdAt",
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    )
                } catch (parseError: Exception) {
                    malformedDocuments++
                    handleFirestoreError(parseError, OperationType.LIST, "requests/${doc.id}")
                    null
                }
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            if (snapshot.documents.isNotEmpty() && list.isEmpty() && malformedDocuments > 0) {
                trySend(RequestsFeedState.Error("আবেদনের তথ্যের ফরম্যাট সঠিক নয়। অ্যাডমিনকে জানান।"))
                return@addSnapshotListener
            }
            trySend(RequestsFeedState.Ready(list))
        }
        awaitClose {
            timeoutJob.cancel()
            registration.remove()
        }
    }.catch { error ->
        if (error is Exception) {
            handleFirestoreError(error, OperationType.LIST, "requests")
        }
        emit(RequestsFeedState.Error(error.localizedMessage ?: "তথ্য লোড করতে সমস্যা হয়েছে।"))
    }

    fun observeActiveRequests(): Flow<List<BloodRequest>> {
        val path = "requests"
        return db.collection(path)
            .whereEqualTo("status", "ACTIVE")
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(BloodRequest::class.java)?.copy(
                        requestId = doc.id,
                        createdAt = doc.getTimestamp(
                            "createdAt",
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    )
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    fun observeUserRequests(userId: String): Flow<List<BloodRequest>> {
        val path = "requests"
        return db.collection(path)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(BloodRequest::class.java)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    suspend fun createBloodRequest(request: BloodRequest): Result<String> {
        val uid = requireUserId()
        val patientName = request.patientName.trim()
        val bloodGroup = request.bloodGroup.trim().uppercase()
        val phone = request.whatsappNumber.trim()
        val location = request.locationName?.trim().orEmpty()

        if (patientName.isEmpty()) {
            return Result.failure(IllegalArgumentException("অনুগ্রহ করে রোগীর নাম লিখুন।"))
        }
        if (bloodGroup !in VALID_BLOOD_GROUPS) {
            return Result.failure(IllegalArgumentException("সঠিক রক্তের গ্রুপ নির্বাচন করুন।"))
        }
        if (!SafeUrlValidator.isValidPhoneNumber(phone)) {
            return Result.failure(IllegalArgumentException("সঠিক ১১ ডিজিটের মোবাইল বা WhatsApp নম্বর দিন।"))
        }
        if (location.isEmpty()) {
            return Result.failure(IllegalArgumentException("হাসপাতাল বা এলাকার নাম প্রদান করুন।"))
        }

        val docRef = db.collection("requests").document()
        val generatedId = docRef.id

        return try {
            val cleanRequest = request.copy(
                requestId = generatedId,
                userId = uid,
                patientName = patientName.take(120),
                bloodGroup = bloodGroup,
                bagsCount = request.bagsCount.coerceIn(1L, 10L),
                whatsappNumber = phone.take(25),
                locationName = location.take(200),
                reason = request.reason?.trim()?.takeIf { it.isNotBlank() }?.take(300),
                status = "ACTIVE"
            )
            val payload = cleanRequest.toMap().toMutableMap()
            payload["requestId"] = generatedId
            payload["userId"] = uid
            payload["status"] = "ACTIVE"
            payload["createdAt"] = FieldValue.serverTimestamp()
            payload["updatedAt"] = FieldValue.serverTimestamp()

            docRef.set(payload).await()
            Result.success(generatedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateRequestStatus(requestId: String, newStatus: String): Result<Unit> {
        requireUserId()
        if (newStatus !in VALID_REQUEST_STATUSES) {
            return Result.failure(IllegalArgumentException("অবৈধ স্ট্যাটাস।"))
        }
        val docRef = db.collection("requests").document(requestId)
        return try {
            val updates = mapOf(
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteBloodRequest(requestId: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("requests").document(requestId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeAppUpdateConfig(): Flow<AppUpdateConfig?> = callbackFlow {
        val docRef = db.collection("app_config").document("update")
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(null)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                trySend(snapshot.toObject(AppUpdateConfig::class.java))
            } else {
                trySend(null)
            }
        }
        awaitClose { registration.remove() }
    }.catch {
        emit(null)
    }

    suspend fun publishAppUpdate(config: AppUpdateConfig): Result<Unit> {
        requireUserId()
        if (!SafeUrlValidator.isValidHttpsUrl(config.apkDownloadUrl, allowBlank = false)) {
            return Result.failure(IllegalArgumentException("সঠিক HTTPS ডাউনলোড লিংক প্রদান করুন।"))
        }
        if (config.latestVersionCode < 1L || config.latestVersionName.isBlank()) {
            return Result.failure(IllegalArgumentException("সঠিক ভার্সন কোড ও ভার্সন নাম প্রদান করুন।"))
        }
        val docRef = db.collection("app_config").document("update")
        return try {
            val payload = config.copy(
                apkDownloadUrl = config.apkDownloadUrl.trim(),
                latestVersionName = config.latestVersionName.trim().take(32),
                releaseNotes = config.releaseNotes.trim().take(1000)
            ).toMap().toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeHomeBanner(): Flow<HomeBannerConfig?> = callbackFlow {
        val docRef = db.collection("app_config").document("banner")
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(null)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                trySend(snapshot.toObject(HomeBannerConfig::class.java))
            } else {
                trySend(null)
            }
        }
        awaitClose { registration.remove() }
    }.catch {
        emit(null)
    }

    suspend fun updateHomeBanner(config: HomeBannerConfig): Result<Unit> {
        requireUserId()
        if (!SafeUrlValidator.isValidHttpUrl(config.imageUrl, allowBlank = true)) {
            return Result.failure(IllegalArgumentException("ছবির লিংকটি অবশ্যই সঠিক HTTP/HTTPS হতে হবে।"))
        }
        if (!SafeUrlValidator.isValidHttpUrl(config.clickActionUrl, allowBlank = true)) {
            return Result.failure(IllegalArgumentException("ক্লিক অ্যাকশন লিংকটি অবশ্যই সঠিক HTTP/HTTPS হতে হবে।"))
        }
        val docRef = db.collection("app_config").document("banner")
        return try {
            val payload = config.copy(
                imageUrl = config.imageUrl.trim(),
                clickActionUrl = config.clickActionUrl.trim(),
                title = config.title.trim().take(120),
                subtitle = config.subtitle.trim().take(300)
            ).toMap().toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Live admin status for the signed-in user.
     * Reads only the caller's own `admins/{email}` document so that the full
     * admin directory is never exposed to ordinary users.
     */
    fun observeIsAdmin(email: String?): Flow<Boolean> {
        val cleanEmail = email?.trim()?.lowercase()
        if (cleanEmail.isNullOrBlank() || !cleanEmail.contains("@")) {
            return kotlinx.coroutines.flow.flowOf(false)
        }
        return db.collection("admins").document(cleanEmail)
            .snapshots()
            .map { snapshot -> snapshot.exists() }
            .catch { emit(false) }
    }

    fun observeAdmins(): Flow<List<AdminUser>> {
        val path = "admins"
        return db.collection(path)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(AdminUser::class.java).toMutableList()
                if (list.none { it.email.equals(AdminUser.SUPER_ADMIN_EMAIL, ignoreCase = true) }) {
                    list.add(
                        0,
                        AdminUser(
                            email = AdminUser.SUPER_ADMIN_EMAIL,
                            role = "SUPER_ADMIN",
                            addedBy = "SYSTEM"
                        )
                    )
                }
                list.toList()
            }
            .catch {
                emit(
                    listOf(
                        AdminUser(
                            email = AdminUser.SUPER_ADMIN_EMAIL,
                            role = "SUPER_ADMIN",
                            addedBy = "SYSTEM"
                        )
                    )
                )
            }
    }

    suspend fun addAdmin(targetEmail: String, currentEmail: String?): Result<Unit> {
        if (!AdminUser.isSuperAdmin(currentEmail)) {
            return Result.failure(IllegalStateException("শুধুমাত্র সুপার অ্যাডমিন নতুন অ্যাডমিন যোগ করতে পারেন।"))
        }
        val cleanEmail = targetEmail.trim().lowercase()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            return Result.failure(IllegalArgumentException("সঠিক ইমেইল ঠিকানা লিখুন।"))
        }
        val docRef = db.collection("admins").document(cleanEmail)
        return try {
            val adminData = mapOf(
                "email" to cleanEmail,
                "role" to "ADMIN",
                "addedBy" to (currentEmail?.trim()?.lowercase() ?: AdminUser.SUPER_ADMIN_EMAIL),
                "addedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(adminData).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun removeAdmin(targetEmail: String, currentEmail: String?): Result<Unit> {
        if (!AdminUser.isSuperAdmin(currentEmail)) {
            return Result.failure(IllegalStateException("শুধুমাত্র সুপার অ্যাডমিন অন্য অ্যাডমিনদের রিমুভ করতে পারেন।"))
        }
        if (AdminUser.isSuperAdmin(targetEmail)) {
            return Result.failure(IllegalStateException("সুপার অ্যাডমিনকে কখনোই মুছে ফেলা যাবে না!"))
        }
        val cleanEmail = targetEmail.trim().lowercase()
        val docRef = db.collection("admins").document(cleanEmail)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeAllDonors(): Flow<List<UserProfile>> {
        return db.collection("users")
            .snapshots()
            .map { snapshot -> snapshot.toObjects(UserProfile::class.java) }
            .catch { emit(emptyList()) }
    }

    fun observeSocialPostsState(): Flow<SocialFeedState> = callbackFlow {
        trySend(SocialFeedState.Loading)
        val firstSnapshotReceived = AtomicBoolean(false)
        val timeoutJob = launch {
            delay(SOCIAL_FEED_FIRST_SNAPSHOT_TIMEOUT_MS)
            if (firstSnapshotReceived.compareAndSet(false, true)) {
                trySend(
                    SocialFeedState.Error(
                        "কমিউনিটি ফিড ১৫ সেকেন্ডের মধ্যে উত্তর দেয়নি। ইন্টারনেট ও Firebase সংযোগ পরীক্ষা করে আবার চেষ্টা করুন।",
                        "TIMEOUT"
                    )
                )
            }
        }
        val query = db.collection("social_posts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(80)
        val registration = query.addSnapshotListener { snapshot, error ->
            firstSnapshotReceived.set(true)
            timeoutJob.cancel()
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "social_posts")
                trySend(
                    SocialFeedState.Error(
                        error.localizedMessage ?: "কমিউনিটি পোস্ট লোড করা যায়নি।",
                        (error as? FirebaseFirestoreException)?.code?.name
                    )
                )
                return@addSnapshotListener
            }
            val documents = snapshot?.documents.orEmpty()
            val posts = documents.mapNotNull { doc ->
                try {
                    doc.toObject(SocialPost::class.java)?.copy(
                        postId = doc.id,
                        createdAt = doc.getTimestamp(
                            "createdAt",
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    )
                } catch (e: Exception) {
                    // A single malformed legacy document must not strand the entire feed in Loading.
                    Log.w(TAG_SOCIAL_FEED, "Skipping unreadable social post document")
                    null
                }
            }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            if (documents.isNotEmpty() && posts.isEmpty()) {
                trySend(
                    SocialFeedState.Error(
                        "কমিউনিটি ফিডের পুরনো কিছু পোস্ট পড়া যাচ্ছে না। আবার চেষ্টা করুন বা সহায়তার জন্য জানান।",
                        "DATA_FORMAT"
                    )
                )
                return@addSnapshotListener
            }
            trySend(SocialFeedState.Ready(posts))
        }
        awaitClose {
            timeoutJob.cancel()
            registration.remove()
        }
    }.catch { error ->
        if (error is Exception) {
            handleFirestoreError(error, OperationType.LIST, "social_posts")
        }
        emit(
            SocialFeedState.Error(
                error.localizedMessage ?: "পোস্ট লোড করতে সমস্যা হয়েছে।",
                (error as? FirebaseFirestoreException)?.code?.name
            )
        )
    }

    fun observeSocialPosts(): Flow<List<SocialPost>> {
        return db.collection("social_posts")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(80)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SocialPost::class.java)?.copy(
                        postId = doc.id,
                        createdAt = doc.getTimestamp(
                            "createdAt",
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    )
                }.sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                if (error is Exception) {
                    handleFirestoreError(error, OperationType.LIST, "social_posts")
                }
                emit(emptyList())
            }
    }

    suspend fun createSocialPost(post: SocialPost): Result<String> {
        val uid = requireUserId()
        val cleanCaption = post.caption.trim().take(1500)
        val cleanImageUrl = post.imageUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanCaption.isEmpty() && cleanImageUrl == null) {
            return Result.failure(IllegalArgumentException("পোস্ট করার জন্য ছবি অথবা বার্তা লিখুন।"))
        }
        if (cleanImageUrl != null && !SafeUrlValidator.isValidHttpUrl(cleanImageUrl, allowBlank = false)) {
            return Result.failure(IllegalArgumentException("ছবির লিংকটি নিরাপদ নয়।"))
        }

        val docRef = db.collection("social_posts").document()
        return try {
            val cleanPost = post.copy(
                postId = docRef.id,
                userId = uid,
                authorName = post.authorName.trim().ifBlank { "রক্তদাতা" }.take(100),
                caption = cleanCaption,
                imageUrl = cleanImageUrl,
                location = post.location?.trim()?.takeIf { it.isNotBlank() }?.take(180),
                likeCount = post.likeCount.coerceAtLeast(0L)
            )
            val payload = cleanPost.toMap().toMutableMap()
            payload["postId"] = docRef.id
            payload["userId"] = uid
            payload["createdAt"] = FieldValue.serverTimestamp()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteSocialPost(postId: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("social_posts").document(postId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeSocialPostLiked(postId: String, userId: String): Flow<Boolean> = callbackFlow {
        if (postId.isBlank() || userId.isBlank()) {
            trySend(false)
            close()
            return@callbackFlow
        }
        val ref = db.collection("social_posts").document(postId)
            .collection("likes").document(userId)
        val registration = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, ref.path)
                trySend(false)
            } else {
                trySend(snapshot?.exists() == true)
            }
        }
        awaitClose { registration.remove() }
    }.catch { emit(false) }

    fun observeSocialPostLikeCount(postId: String): Flow<Long?> = callbackFlow {
        if (postId.isBlank() || postId.length > 128) {
            trySend(null)
            close()
            return@callbackFlow
        }
        val ref = db.collection("social_posts").document(postId).collection("likes")
        val registration = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, ref.path)
                trySend(null)
            } else {
                trySend(snapshot?.size()?.toLong() ?: 0L)
            }
        }
        awaitClose { registration.remove() }
    }.catch { emit(null) }

    suspend fun setSocialPostLiked(postId: String, liked: Boolean): Result<Unit> {
        val uid = requireUserId()
        if (postId.isBlank() || postId.length > 128) {
            return Result.failure(IllegalArgumentException("পোস্টটি পাওয়া যায়নি।"))
        }
        val ref = db.collection("social_posts").document(postId)
            .collection("likes").document(uid)
        return try {
            db.runTransaction { transaction ->
                val existing = transaction.get(ref)
                if (liked && !existing.exists()) {
                    transaction.set(
                        ref,
                        mapOf(
                            "userId" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else if (!liked && existing.exists()) {
                    transaction.delete(ref)
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (liked) OperationType.CREATE else OperationType.DELETE, ref.path)
            Result.failure(e)
        }
    }

    fun observeSocialComments(postId: String): Flow<SocialCommentsState> = callbackFlow {
        trySend(SocialCommentsState.Loading)
        if (postId.isBlank() || postId.length > 128) {
            trySend(SocialCommentsState.Error("পোস্টটি পাওয়া যায়নি।"))
            close()
            return@callbackFlow
        }
        val query = db.collection("social_posts").document(postId)
            .collection("comments")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .limit(MAX_SOCIAL_COMMENTS)
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, "social_posts/$postId/comments")
                trySend(SocialCommentsState.Error("মন্তব্য লোড করা যায়নি। আবার চেষ্টা করুন।"))
                return@addSnapshotListener
            }
            val comments = snapshot?.documents.orEmpty().mapNotNull { doc ->
                try {
                    doc.toObject(SocialComment::class.java)?.copy(commentId = doc.id)
                } catch (e: Exception) {
                    Log.w(TAG_SOCIAL_FEED, "Skipping unreadable social comment document")
                    null
                }
            }
            trySend(SocialCommentsState.Ready(comments))
        }
        awaitClose { registration.remove() }
    }.catch { error ->
        if (error is Exception) {
            handleFirestoreError(error, OperationType.LIST, "social_posts/$postId/comments")
        }
        emit(SocialCommentsState.Error("মন্তব্য লোড করা যায়নি। আবার চেষ্টা করুন।"))
    }

    suspend fun createSocialComment(
        postId: String,
        authorName: String,
        text: String
    ): Result<Unit> {
        val uid = requireUserId()
        val cleanText = text.trim().take(MAX_SOCIAL_COMMENT_LENGTH)
        if (postId.isBlank() || postId.length > 128) {
            return Result.failure(IllegalArgumentException("পোস্টটি পাওয়া যায়নি।"))
        }
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("মন্তব্য লিখুন।"))
        }
        val postRef = db.collection("social_posts").document(postId)
        val commentRef = postRef.collection("comments").document()
        return try {
            commentRef.set(
                mapOf(
                    "commentId" to commentRef.id,
                    "userId" to uid,
                    "authorName" to authorName.trim().ifBlank { "রক্তদাতা" }.take(100),
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun uploadSocialImage(uri: Uri): Result<String> {
        val uid = requireUserId()
        return try {
            val resolver = context.contentResolver
            val mimeType = resolver.getType(uri)?.lowercase() ?: "image/jpeg"
            if (mimeType !in ALLOWED_IMAGE_MIMES) {
                return Result.failure(IllegalArgumentException("শুধুমাত্র JPG, PNG অথবা WEBP ছবি আপলোড করা যাবে।"))
            }
            val sizeBytes = resolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (idx != -1 && cursor.moveToFirst()) cursor.getLong(idx) else -1L
            } ?: -1L
            if (sizeBytes > MAX_SOCIAL_IMAGE_BYTES) {
                return Result.failure(IllegalArgumentException("ছবির আকার ১০ মেগাবাইটের বেশি হতে পারবে না।"))
            }

            val ext = when (mimeType) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }
            val fileName = "${System.currentTimeMillis()}_${UUID.randomUUID()}.$ext"
            val ref = storage.reference.child("social_posts/$uid/$fileName")
            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType)
                .build()
            ref.putFile(uri, metadata).await()
            Result.success(ref.downloadUrl.await().toString())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG_SOCIAL_FEED = "SocialFeed"
        private const val SOCIAL_FEED_FIRST_SNAPSHOT_TIMEOUT_MS = 15_000L
        private const val MAX_SOCIAL_COMMENTS = 100L
        private const val MAX_SOCIAL_COMMENT_LENGTH = 1000
        private val VALID_BLOOD_GROUPS = setOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-")
        private val VALID_REQUEST_STATUSES = setOf("ACTIVE", "FULFILLED", "CANCELLED")
        private val ALLOWED_IMAGE_MIMES = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")
        private const val MAX_SOCIAL_IMAGE_BYTES = 10L * 1024L * 1024L
    }
}
