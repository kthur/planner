package com.planner.tracker.data

import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.UUID
import kotlin.coroutines.resume

object CloudService {
    val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    val firestore: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    val storage: FirebaseStorage by lazy { FirebaseStorage.getInstance() }

    data class UserProfile(
        val uid: String = "",
        val email: String = "",
        val displayName: String = "",
        val groupId: String? = null
    )

    data class GroupInfo(
        val groupId: String = "",
        val name: String = "",
        val createdBy: String = "",
        val createdAt: Long = 0,
        val members: List<String> = emptyList()
    )

    data class SharedEntry(
        val id: String = "",
        val category: String = "",
        val minutes: Int = 0,
        val durationSeconds: Int = 0,
        val entryType: String = "DURATION",
        val count: Int = 0,
        val note: String = "",
        val photoUrl: String? = null,
        val userId: String = "",
        val userName: String = "",
        val date: Long = 0,
        val createdAt: Long = 0,
        val updatedAt: Long = 0,
        val locationName: String? = null,
        val goalProgressSnapshot: Map<String, Any>? = null,
        val reactions: Map<String, String> = emptyMap()
    )

    data class SharedGoal(
        val id: String = "",
        val userId: String = "",
        val userName: String = "",
        val title: String = "",
        val category: String = "",
        val periodType: String = "WEEKLY",
        val periodKey: String = "",
        val startDate: Long = 0L,
        val endDate: Long = 0L,
        val targetType: String = "DURATION",
        val targetMinutes: Int = 0,
        val targetCount: Int = 0,
        val currentMinutes: Int = 0,
        val currentCount: Int = 0,
        val progressRatio: Double = 0.0,
        val status: String = "ACTIVE",
        val createdAt: Long = 0L,
        val updatedAt: Long = 0L
    )

    fun getAuthStateFlow(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    fun getUserProfileFlow(uid: String): Flow<UserProfile?> = callbackFlow {
        val docRef = firestore.collection("users").document(uid)
        val registration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null && snapshot.exists()) {
                trySend(snapshot.toObject(UserProfile::class.java))
            } else {
                trySend(null)
            }
        }
        awaitClose { registration.remove() }
    }

    suspend fun getUserProfileOnce(uid: String): UserProfile? {
        return try {
            val snapshot = firestore.collection("users").document(uid).get().await()
            if (snapshot.exists()) snapshot.toObject(UserProfile::class.java) else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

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
                suspendCancellableCoroutine<Result<FirebaseUser>> { continuation ->
                    val profile = UserProfile(
                        uid = user.uid,
                        email = email.trim().take(254),
                        displayName = displayName.trim().take(100)
                    )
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
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun loginUser(email: String, password: String): Result<FirebaseUser> {
        return suspendCancellableCoroutine { continuation ->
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

    fun logout() {
        auth.signOut()
    }

    private fun tokenDocId(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(64)
    }

    suspend fun saveFcmToken(uid: String, token: String): Result<Unit> = try {
        val cleanToken = token.trim()
        if (cleanToken.isNotEmpty() && cleanToken.length <= 512) {
            firestore.collection("users").document(uid)
                .collection("fcmTokens").document(tokenDocId(cleanToken))
                .set(mapOf("token" to cleanToken, "updatedAt" to System.currentTimeMillis()))
                .await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteFcmToken(uid: String, token: String): Result<Unit> = try {
        val cleanToken = token.trim()
        if (cleanToken.isNotEmpty() && cleanToken.length <= 512) {
            firestore.collection("users").document(uid)
                .collection("fcmTokens").document(tokenDocId(cleanToken))
                .delete()
                .await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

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

    suspend fun writeEntry(
        groupId: String,
        uid: String,
        name: String,
        entry: Entry,
        delete: Boolean = false,
        shareLocation: Boolean = true,
        goalProgressSnapshot: Map<String, Any>? = null
    ) {
        val entries = firestore.collection("groups").document(groupId).collection("entries")
        val now = System.currentTimeMillis()
        val locName = if (shareLocation) entry.locationName?.takeIf { it.isNotBlank() }?.take(200) else null
        val durationSec = entry.effectiveDurationSeconds.coerceIn(0, 60_000_000)
        val entryTypeSafe = if (entry.entryType in setOf("DURATION", "COUNT", "EVENT")) entry.entryType else "DURATION"
        val updatedAtSafe = if (entry.updatedAt > 0L) entry.updatedAt else now
        firestore.runTransaction { tx ->
            val legacy = entry.legacyId?.let { tx.get(entries.document(it.toString())) }
            val syncDoc = tx.get(entries.document(entry.syncId))
            val current = legacy?.takeIf { it.getString("userId") == uid } ?: syncDoc
            if (delete) {
                if (legacy != null && legacy.exists() && legacy.getString("userId") == uid) {
                    tx.delete(legacy.reference)
                }
                if (syncDoc.exists() && syncDoc.getString("userId") == uid) {
                    tx.delete(syncDoc.reference)
                }
            } else if (current.exists()) {
                val remoteUpdatedAt = current.getLong("updatedAt") ?: 0L
                if (updatedAtSafe < remoteUpdatedAt) {
                    // Remote copy is newer; skip overwriting (Last-Write-Wins)
                    return@runTransaction Unit
                }
                val updates = mutableMapOf<String, Any?>(
                    "category" to entry.category.take(100),
                    "minutes" to entry.minutes.coerceIn(0, 1_000_000),
                    "durationSeconds" to durationSec,
                    "entryType" to entryTypeSafe,
                    "count" to entry.count.coerceIn(0, 1_000_000),
                    "note" to entry.note.take(2000),
                    "photoUrl" to entry.photoUrl,
                    "locationName" to locName,
                    "userName" to name.take(100),
                    "date" to entry.date.coerceAtLeast(0L),
                    "updatedAt" to updatedAtSafe
                )
                if (goalProgressSnapshot != null) {
                    updates["goalProgressSnapshot"] = goalProgressSnapshot
                }
                tx.update(current.reference, updates)
            } else {
                tx.set(
                    current.reference,
                    SharedEntry(
                        id = current.id,
                        category = entry.category.take(100),
                        minutes = entry.minutes.coerceIn(0, 1_000_000),
                        durationSeconds = durationSec,
                        entryType = entryTypeSafe,
                        count = entry.count.coerceIn(0, 1_000_000),
                        note = entry.note.take(2000),
                        photoUrl = entry.photoUrl,
                        userId = uid,
                        userName = name.take(100),
                        date = entry.date.coerceAtLeast(0L),
                        createdAt = now,
                        updatedAt = updatedAtSafe,
                        locationName = locName,
                        goalProgressSnapshot = goalProgressSnapshot
                    )
                )
            }
            Unit
        }.await()
    }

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

    fun subscribeToGroupGoals(groupId: String): Flow<List<SharedGoal>> = callbackFlow {
        val query = firestore.collection("groups").document(groupId)
            .collection("goals")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(50)

        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val list = snapshot.documents.mapNotNull { doc ->
                    doc.toObject(SharedGoal::class.java)?.copy(id = doc.id)
                }
                trySend(list)
            }
        }
        awaitClose { registration.remove() }
    }

    suspend fun publishGroupGoal(
        groupId: String,
        goal: SharedGoal
    ): Result<Unit> = try {
        val now = System.currentTimeMillis()
        val safePeriod = if (goal.periodType in setOf("DAILY", "WEEKLY", "MONTHLY", "CUSTOM")) goal.periodType else "WEEKLY"
        val safeTargetType = if (goal.targetType in setOf("DURATION", "COUNT", "BOTH")) goal.targetType else "DURATION"
        val safeStatus = if (goal.status in setOf("ACTIVE", "COMPLETED", "ARCHIVED")) goal.status else "ACTIVE"
        val safeStart = goal.startDate.coerceAtLeast(0L)
        val safeEnd = if (goal.endDate == 0L) 0L else maxOf(safeStart, goal.endDate)
        val sanitized = goal.copy(
            userName = goal.userName.take(100),
            title = goal.title.take(120),
            category = goal.category.take(100),
            periodType = safePeriod,
            periodKey = goal.periodKey.take(32),
            startDate = safeStart,
            endDate = safeEnd,
            targetType = safeTargetType,
            targetMinutes = goal.targetMinutes.coerceIn(0, 1_000_000),
            targetCount = goal.targetCount.coerceIn(0, 1_000_000),
            currentMinutes = goal.currentMinutes.coerceIn(0, 10_000_000),
            currentCount = goal.currentCount.coerceIn(0, 10_000_000),
            progressRatio = goal.progressRatio.coerceIn(0.0, 1000.0),
            status = safeStatus,
            createdAt = if (goal.createdAt > 0L) goal.createdAt else now,
            updatedAt = if (goal.updatedAt > 0L) goal.updatedAt else now
        )
        val ref = firestore.collection("groups").document(groupId)
            .collection("goals").document(sanitized.id)
        firestore.runTransaction { tx ->
            val snap = tx.get(ref)
            if (snap.exists()) {
                val remoteUpdated = snap.getLong("updatedAt") ?: 0L
                if (sanitized.updatedAt < remoteUpdated) return@runTransaction Unit
                tx.update(
                    ref,
                    mapOf(
                        "title" to sanitized.title,
                        "category" to sanitized.category,
                        "periodType" to sanitized.periodType,
                        "targetType" to sanitized.targetType,
                        "targetMinutes" to sanitized.targetMinutes,
                        "targetCount" to sanitized.targetCount,
                        "currentMinutes" to sanitized.currentMinutes,
                        "currentCount" to sanitized.currentCount,
                        "progressRatio" to sanitized.progressRatio,
                        "status" to sanitized.status,
                        "userName" to sanitized.userName,
                        "updatedAt" to sanitized.updatedAt
                    )
                )
            } else {
                tx.set(ref, sanitized)
            }
            Unit
        }.await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun deleteGroupGoal(groupId: String, goalId: String): Result<Unit> = try {
        firestore.collection("groups").document(groupId)
            .collection("goals").document(goalId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun addReaction(groupId: String, entryId: String, userId: String, emoji: String): Result<Unit> {
        return suspendCancellableCoroutine { continuation ->
            val docRef = firestore.collection("groups").document(groupId)
                .collection("entries").document(entryId)
            docRef.update(FieldPath.of("reactions", userId), emoji.take(32))
                .addOnSuccessListener {
                    continuation.resume(Result.success(Unit))
                }
                .addOnFailureListener { e ->
                    continuation.resume(Result.failure(e))
                }
        }
    }
}
