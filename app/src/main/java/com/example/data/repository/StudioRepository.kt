package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.ChatMessageRecord
import com.example.data.model.InstagramPostRecord
import com.example.data.model.StudioProject
import com.example.data.model.UserProfile
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudioRepository(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth?
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        auth = Firebase.auth
    )

    companion object {
        fun offlineFallback(): StudioRepository = StudioRepository(db = null, auth = null)
    }

    private fun requireUserId(): String {
        return auth?.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun handleStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth?.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val firestore = db
        if (firestore == null || auth == null) {
            emit(UserProfile(userId = userId, displayName = "Himanshu"))
            return@flow
        }
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid"
        emitAll(
            firestore.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    handleStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        email: String
    ): Result<Unit> {
        val firestore = db ?: return Result.success(Unit)
        if (auth == null) return Result.success(Unit)
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile write." }
            val docRef = firestore.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Himanshu" }.take(100)
                val safeEmail = email.trim().take(150)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "instagramConnected" to false,
                    "instagramHandle" to "",
                    "instagramAccountId" to "",
                    "instagramFollowers" to 0L,
                    "instagramMediaCount" to 0L,
                    "instagramTotalViews" to 0L,
                    "instagramTotalLikes" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateInstagramConnection(
        userId: String,
        connected: Boolean,
        handle: String,
        accountId: String,
        followers: Long,
        mediaCount: Long,
        totalViews: Long,
        totalLikes: Long
    ): Result<Unit> {
        val firestore = db ?: return Result.success(Unit)
        if (auth == null) return Result.success(Unit)
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user profile update." }
            val docRef = firestore.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                ensureUserProfile(
                    userId = uid,
                    displayName = auth.currentUser?.displayName ?: "Himanshu",
                    email = auth.currentUser?.email ?: ""
                ).getOrThrow()
            }
            docRef.update(
                mapOf(
                    "instagramConnected" to connected,
                    "instagramHandle" to handle.trim().removePrefix("@").take(60),
                    "instagramAccountId" to accountId.trim().take(60),
                    "instagramFollowers" to followers.coerceAtLeast(0L),
                    "instagramMediaCount" to mediaCount.coerceAtLeast(0L),
                    "instagramTotalViews" to totalViews.coerceAtLeast(0L),
                    "instagramTotalLikes" to totalLikes.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeChatHistory(userId: String): Flow<List<ChatMessageRecord>> = flow {
        val firestore = db
        if (firestore == null || auth == null) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid/chats"
        emitAll(
            firestore.collection("users").document(uid).collection("chats")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessageRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveChatMessage(
        userId: String,
        role: String,
        text: String,
        hasImage: Boolean,
        languageMode: String
    ): Result<Unit> {
        val firestore = db ?: return Result.success(Unit)
        if (auth == null) return Result.success(Unit)
        val path = "users/$userId/chats"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user chat write." }
            val safeRole = if (role == "model") "model" else "user"
            val safeLang = if (languageMode in listOf("AUTO", "HINDI", "ENGLISH", "HINGLISH")) {
                languageMode
            } else "AUTO"
            val safeText = text.trim().ifBlank { " " }.take(20000)
            val docRef = firestore.collection("users").document(uid).collection("chats").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "role" to safeRole,
                    "text" to safeText,
                    "hasImage" to hasImage,
                    "languageMode" to safeLang,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistory(userId: String): Result<Unit> {
        val firestore = db ?: return Result.success(Unit)
        if (auth == null) return Result.success(Unit)
        val path = "users/$userId/chats"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user chat delete." }
            val docs = firestore.collection("users").document(uid).collection("chats").get().await()
            val batch = firestore.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeProjects(userId: String): Flow<List<StudioProject>> = flow {
        val firestore = db
        if (firestore == null || auth == null) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid/projects"
        emitAll(
            firestore.collection("users").document(uid).collection("projects")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudioProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun saveStudioProject(
        userId: String,
        kind: String,
        title: String,
        summary: String,
        payloadJson: String,
        aspectRatio: String = "9:16"
    ): Result<String> {
        val firestore = db ?: return Result.success("local_${System.currentTimeMillis()}")
        if (auth == null) return Result.success("local_${System.currentTimeMillis()}")
        val path = "users/$userId/projects"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user project write." }
            val validKind = if (kind in listOf("VIDEO_MAKER", "VIDEO_EDITOR", "TYPOGRAPHY_REEL", "APP_BUILDER")) {
                kind
            } else "VIDEO_MAKER"
            val docRef = firestore.collection("users").document(uid).collection("projects").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "kind" to validKind,
                    "title" to title.trim().ifBlank { "Untitled Project" }.take(140),
                    "summary" to summary.trim().take(2000),
                    "payloadJson" to payloadJson.take(60000),
                    "aspectRatio" to aspectRatio.take(20),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudioProject(userId: String, projectId: String): Result<Unit> {
        val firestore = db ?: return Result.success(Unit)
        if (auth == null) return Result.success(Unit)
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user project delete." }
            require(projectId.isNotBlank()) { "Project ID must not be blank" }
            firestore.collection("users").document(uid).collection("projects").document(projectId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeInstagramPosts(userId: String): Flow<List<InstagramPostRecord>> = flow {
        val firestore = db
        if (firestore == null || auth == null) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId()
        check(uid == userId) { "User ID mismatch" }
        val path = "users/$uid/instagram_posts"
        emitAll(
            firestore.collection("users").document(uid).collection("instagram_posts")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        InstagramPostRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    handleStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun recordInstagramPost(
        userId: String,
        mediaType: String,
        caption: String,
        hashtags: String,
        igMediaId: String,
        status: String = "PUBLISHED",
        viewsCount: Long = 0L,
        likesCount: Long = 0L
    ): Result<Unit> {
        val firestore = db ?: return Result.success(Unit)
        if (auth == null) return Result.success(Unit)
        val path = "users/$userId/instagram_posts"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Refusing cross-user IG post write." }
            val validMediaType = if (mediaType in listOf("REELS", "IMAGE", "STORIES")) mediaType else "REELS"
            val validStatus = if (status in listOf("PUBLISHED", "PENDING")) status else "PUBLISHED"
            val docRef = firestore.collection("users").document(uid).collection("instagram_posts").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "mediaType" to validMediaType,
                    "caption" to caption.take(2200),
                    "hashtags" to hashtags.take(1000),
                    "igMediaId" to igMediaId.take(100),
                    "status" to validStatus,
                    "viewsCount" to viewsCount.coerceAtLeast(0L),
                    "likesCount" to likesCount.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
