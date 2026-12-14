package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.model.BloodRequest
import com.example.data.model.SocialPost
import com.example.data.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class BloodAlertRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        com.example.util.FirestoreProvider.get(context)
    )

    private val auth = FirebaseAuth.getInstance()
    private val storage = FirebaseStorage.getInstance()

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("রক্তদাতা বা গ্রহীতাকে অবশ্যই Google অ্যাকাউন্টে সাইন ইন থাকতে হবে।")
    }

    /**
     * Observes current user profile in real-time.
     */
    fun observeUserProfile(userId: String): Flow<UserProfile?> = callbackFlow {
        val docRef = db.collection("users").document(userId)
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.GET, docRef.path)
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val profile = snapshot.toObject(UserProfile::class.java)
                trySend(profile)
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

    /**
     * Saves or updates user profile.
     */
    suspend fun saveUserProfile(profile: UserProfile): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        return try {
            val existingSnapshot = docRef.get().await()
            val payload = profile.toMap().toMutableMap()
            payload["userId"] = uid
            auth.currentUser?.email?.let { payload["email"] = it }
            if (!existingSnapshot.exists()) {
                payload["createdAt"] = FieldValue.serverTimestamp()
            } else {
                val existingCreatedAt = existingSnapshot.get("createdAt")
                if (existingCreatedAt != null) {
                    payload["createdAt"] = existingCreatedAt
                }
            }
            payload["updatedAt"] = FieldValue.serverTimestamp()

            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Automatically initializes or syncs essential user profile state (location, donor status)
     * using Firestore merge so that other users and the 30km radius system can detect them.
     */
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
                updates["name"] = name ?: "রক্তদাতা"
                // A new account is NOT a donor until the person picks a blood group and opts in.
                updates["isAvailableDonor"] = false
                updates["notificationsEnabled"] = true
                updates["hasLocation"] = false
            }
            email?.let { updates["email"] = it }
            if (latitude != null && longitude != null) {
                updates["latitude"] = latitude
                updates["longitude"] = longitude
                updates["hasLocation"] = true
                locationName?.let { updates["locationName"] = it }
            }
            docRef.set(updates, SetOptions.merge()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Observes all active emergency blood requests.
     */
    fun observeActiveRequests(): Flow<List<BloodRequest>> {
        val path = "requests"
        return db.collection(path)
            .whereEqualTo("status", "ACTIVE")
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

    /**
     * Observes blood requests created by the current user.
     */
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

    /**
     * Submits a new emergency blood request.
     */
    suspend fun createBloodRequest(request: BloodRequest): Result<String> {
        val uid = requireUserId()
        val collectionRef = db.collection("requests")
        val docRef = collectionRef.document()
        val generatedId = docRef.id

        return try {
            val payload = request.toMap().toMutableMap()
            payload["requestId"] = generatedId
            payload["userId"] = uid
            payload["status"] = "ACTIVE"
            payload["createdAt"] = FieldValue.serverTimestamp()
            payload["updatedAt"] = FieldValue.serverTimestamp()

            docRef.set(payload).await()
            Result.success(generatedId)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Updates request status (e.g. FULFILLED or CANCELLED).
     */
    suspend fun updateRequestStatus(requestId: String, newStatus: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("requests").document(requestId)
        return try {
            val updates = mapOf(
                "status" to newStatus,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Deletes a blood request (allowed for owner or admin).
     */
    suspend fun deleteBloodRequest(requestId: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("requests").document(requestId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Observes In-App update configuration in real-time.
     */
    fun observeAppUpdateConfig(): Flow<com.example.data.model.AppUpdateConfig?> = callbackFlow {
        val docRef = db.collection("app_config").document("update")
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(null)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val config = snapshot.toObject(com.example.data.model.AppUpdateConfig::class.java)
                trySend(config)
            } else {
                trySend(null)
            }
        }
        awaitClose { registration.remove() }
    }.catch {
        emit(null)
    }

    /**
     * Publishes a new In-App APK update (Super Admin or Admin only).
     */
    suspend fun publishAppUpdate(config: com.example.data.model.AppUpdateConfig): Result<Unit> {
        requireUserId()
        val docRef = db.collection("app_config").document("update")
        return try {
            val payload = config.toMap().toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Observes Home Screen promotional/awareness banner in real-time.
     */
    fun observeHomeBanner(): Flow<com.example.data.model.HomeBannerConfig?> = callbackFlow {
        val docRef = db.collection("app_config").document("banner")
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                trySend(null)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                val config = snapshot.toObject(com.example.data.model.HomeBannerConfig::class.java)
                trySend(config)
            } else {
                trySend(null)
            }
        }
        awaitClose { registration.remove() }
    }.catch {
        emit(null)
    }

    /**
     * Updates Home Screen promotional banner (Super Admin or Admin only).
     */
    suspend fun updateHomeBanner(config: com.example.data.model.HomeBannerConfig): Result<Unit> {
        requireUserId()
        val docRef = db.collection("app_config").document("banner")
        return try {
            val payload = config.toMap().toMutableMap()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Observes registered admin list.
     */
    fun observeAdmins(): Flow<List<com.example.data.model.AdminUser>> {
        val path = "admins"
        return db.collection(path)
            .snapshots()
            .map { snapshot ->
                val list = snapshot.toObjects(com.example.data.model.AdminUser::class.java).toMutableList()
                // Ensure Super Admin is always present at top
                if (list.none { it.email.equals(com.example.data.model.AdminUser.SUPER_ADMIN_EMAIL, ignoreCase = true) }) {
                    list.add(
                        0,
                        com.example.data.model.AdminUser(
                            email = com.example.data.model.AdminUser.SUPER_ADMIN_EMAIL,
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
                        com.example.data.model.AdminUser(
                            email = com.example.data.model.AdminUser.SUPER_ADMIN_EMAIL,
                            role = "SUPER_ADMIN",
                            addedBy = "SYSTEM"
                        )
                    )
                )
            }
    }

    /**
     * Adds a new Admin (ONLY Super Admin can execute).
     */
    suspend fun addAdmin(targetEmail: String, currentEmail: String?): Result<Unit> {
        if (!com.example.data.model.AdminUser.isSuperAdmin(currentEmail)) {
            return Result.failure(IllegalStateException("শুধুমাত্র সুপার অ্যাডমিন (jabedbsjb5.ss@gmail.com) নতুন অ্যাডমিন যোগ করতে পারেন।"))
        }
        val cleanEmail = targetEmail.trim().lowercase()
        val docRef = db.collection("admins").document(cleanEmail)
        return try {
            val adminData = mapOf(
                "email" to cleanEmail,
                "role" to "ADMIN",
                "addedBy" to (currentEmail ?: com.example.data.model.AdminUser.SUPER_ADMIN_EMAIL),
                "addedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(adminData).await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Removes an Admin (ONLY Super Admin can remove; Super Admin can NEVER be removed).
     */
    suspend fun removeAdmin(targetEmail: String, currentEmail: String?): Result<Unit> {
        if (!com.example.data.model.AdminUser.isSuperAdmin(currentEmail)) {
            return Result.failure(IllegalStateException("শুধুমাত্র সুপার অ্যাডমিন (jabedbsjb5.ss@gmail.com) অন্য অ্যাডমিনদের রিমুভ করতে পারেন।"))
        }
        if (com.example.data.model.AdminUser.isSuperAdmin(targetEmail)) {
            return Result.failure(IllegalStateException("সুপার অ্যাডমিনকে কখনোই মুছে ফেলা বা ক্ষমতাচ্যুত করা যাবে না!"))
        }
        val cleanEmail = targetEmail.trim().lowercase()
        val docRef = db.collection("admins").document(cleanEmail)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    /**
     * Observes all registered donors (Admin only).
     */
    fun observeAllDonors(): Flow<List<UserProfile>> {
        return db.collection("users")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserProfile::class.java)
            }
            .catch {
                emit(emptyList())
            }
    }

    /** Real-time community feed for the in-app social media area. */
    fun observeSocialPosts(): Flow<List<SocialPost>> {
        return db.collection("social_posts")
            .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(SocialPost::class.java)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch {
                emit(emptyList())
            }
    }

    /** Creates a post owned by the currently authenticated Gmail/Firebase account. */
    suspend fun createSocialPost(post: SocialPost): Result<String> {
        val uid = requireUserId()
        val docRef = db.collection("social_posts").document()
        return try {
            val payload = post.toMap().toMutableMap()
            payload["postId"] = docRef.id
            payload["userId"] = uid
            payload["createdAt"] = FieldValue.serverTimestamp()
            payload["updatedAt"] = FieldValue.serverTimestamp()
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    /** Uploads a gallery-selected image to the owner's private path and returns its public download URL. */
    suspend fun uploadSocialImage(uri: Uri): Result<String> {
        val uid = requireUserId()
        return try {
            val fileName = "${System.currentTimeMillis()}_${java.util.UUID.randomUUID()}.jpg"
            val ref = storage.reference.child("social_posts/$uid/$fileName")
            ref.putFile(uri).await()
            Result.success(ref.downloadUrl.await().toString())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
