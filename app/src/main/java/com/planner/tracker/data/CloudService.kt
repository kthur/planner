package com.planner.tracker.data

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

object CloudService {
    val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }

    // User profile data
    data class UserProfile(
        val uid: String = "",
        val email: String = "",
        val displayName: String = "",
        val groupId: String? = null
    )

    // Group info data
    data class GroupInfo(
        val groupId: String = "",
        val name: String = "",
        val createdBy: String = "",
        val createdAt: Long = 0,
        val members: List<String> = emptyList()
    )

    // Shared Entry (represented on Firestore)
    data class SharedEntry(
        val id: String = "",
        val category: String = "",
        val minutes: Int = 0,
        val note: String = "",
        val photoUrl: String? = null,
        val userId: String = "",
        val userName: String = "",
        val date: Long = 0,
        val createdAt: Long = 0,
        val locationName: String? = null,
        val reactions: Map<String, String> = emptyMap()
    )

    // Auth Flows
    fun getAuthStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    // Get User Profile
    fun getUserProfileFlow(uid: String): Flow<UserProfile?> = callbackFlow {
        val docRef = firestore.collection("users").document(uid)
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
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
    }

    // Register
    suspend fun registerUser(email: String, password: String, displayName: String): Result<FirebaseUser> {
        return try {
            val authResult = suspendCancellableCoroutine<Result<FirebaseUser>> { continuation ->
                auth.createUserWithEmailAndPassword(email, password)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            val user = task.result?.user
                            if (user != null) {
                                continuation.resume(Result.success(user))
                            } else {
                                continuation.resume(Result.failure(Exception("사용자 정보를 가져올 수 없습니다")))
                            }
                        } else {
                            continuation.resume(Result.failure(task.exception ?: Exception("Registration failed")))
                        }
                    }
            }
            if (authResult.isSuccess) {
                val user = authResult.getOrThrow()
                // Save user profile to Firestore
                suspendCancellableCoroutine<Result<FirebaseUser>> { continuation ->
                    val profile = UserProfile(uid = user.uid, email = email, displayName = displayName)
                    firestore.collection("users").document(user.uid).set(profile)
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                continuation.resume(Result.success(user))
                            } else {
                                continuation.resume(Result.failure(task.exception ?: Exception("Profile saving failed")))
                            }
                        }
                }
            } else {
                authResult
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Login
    suspend fun loginUser(email: String, password: String): Result<FirebaseUser> {
        return suspendCancellableCoroutine<Result<FirebaseUser>> { continuation ->
            auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val user = task.result?.user
                        if (user != null) {
                            continuation.resume(Result.success(user))
                        } else {
                            continuation.resume(Result.failure(Exception("사용자 정보를 가져올 수 없습니다")))
                        }
                    } else {
                        continuation.resume(Result.failure(task.exception ?: Exception("Login failed")))
                    }
                }
        }
    }

    // Logout
    fun logout() {
        auth.signOut()
    }

    // Create Group
    suspend fun createGroup(groupName: String, userId: String): Result<String> {
        val code = "GP-" + UUID.randomUUID().toString().replace("-", "").uppercase()
        val group = GroupInfo(code, groupName, userId, System.currentTimeMillis(), listOf(userId))
        return changeMembership(code, userId, create = group)
    }

    suspend fun joinGroup(groupCode: String, userId: String): Result<String> {
        val code = groupCode.trim().uppercase()
        if (!Regex("GP-([A-Z0-9]{6}|[A-F0-9]{32})").matches(code)) {
            return Result.failure(IllegalArgumentException("초대 코드 형식을 확인하세요."))
        }
        return changeMembership(code, userId)
    }

    suspend fun leaveGroup(userId: String, groupCode: String): Result<Unit> =
        changeMembership(groupCode, userId, leave = true).map { Unit }

    // An invite permits a blind self-join. Never expose group details before joining.
    private suspend fun changeMembership(
        code: String, uid: String, create: GroupInfo? = null, leave: Boolean = false
    ): Result<String> = try {
        val group = firestore.collection("groups").document(code)
        val profile = firestore.collection("users").document(uid)
        firestore.runBatch { batch ->
            when {
                create != null -> batch.set(group, create)
                leave -> batch.update(group, "members", FieldValue.arrayRemove(uid))
                else -> batch.update(group, "members", FieldValue.arrayUnion(uid))
            }
            batch.update(profile, "groupId", if (leave) FieldValue.delete() else code)
        }.await()
        Result.success(code)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun uploadPhoto(groupId: String, localUri: Uri, key: String): String {
        val ref = storage.reference.child("groups/$groupId/photos/$key.jpg")
        ref.putFile(localUri).await()
        return ref.downloadUrl.await().toString()
    }

    // Existing numeric IDs are used only when the legacy document belongs to this user.
    suspend fun writeEntry(groupId: String, uid: String, name: String, entry: Entry, delete: Boolean = false) {
        val entries = firestore.collection("groups").document(groupId).collection("entries")
        firestore.runTransaction { tx ->
            val legacy = entry.legacyId?.let { tx.get(entries.document(it.toString())) }
            val current = legacy?.takeIf { it.getString("userId") == uid }
                ?: tx.get(entries.document(entry.syncId))
            if (delete) {
                if (current.exists()) tx.delete(current.reference)
            } else if (current.exists()) {
                tx.update(current.reference, mapOf(
                    "category" to entry.category, "minutes" to entry.minutes,
                    "note" to entry.note, "photoUrl" to entry.photoUrl,
                    "userName" to name, "date" to entry.date
                ))
            } else {
                tx.set(current.reference, SharedEntry(
                    id = current.id, category = entry.category, minutes = entry.minutes,
                    note = entry.note, photoUrl = entry.photoUrl, userId = uid,
                    locationName = entry.locationName.takeIf { entry.photoUrl != null },
                    userName = name, date = entry.date, createdAt = System.currentTimeMillis()
                ))
            }
            Unit
        }.await()
    }

    // Subscribe to Shared Feed (Realtime)
    fun subscribeToFeed(groupId: String): Flow<List<SharedEntry>> = callbackFlow {
        val query = firestore.collection("groups").document(groupId)
            .collection("entries")
            .orderBy("date", Query.Direction.DESCENDING)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(100)

        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SharedEntry::class.java)?.copy(id = doc.id)
                }
                trySend(list)
            }
        }
        awaitClose { registration.remove() }
    }

    // Add reaction to a shared entry
    suspend fun addReaction(groupId: String, entryId: String, userId: String, emoji: String): Result<Unit> {
        return suspendCancellableCoroutine { continuation ->
            val docRef = firestore.collection("groups").document(groupId)
                .collection("entries").document(entryId)
            docRef.update("reactions.$userId", emoji)
                .addOnSuccessListener {
                    continuation.resume(Result.success(Unit))
                }
                .addOnFailureListener { e ->
                    continuation.resume(Result.failure(e))
                }
        }
    }

}
