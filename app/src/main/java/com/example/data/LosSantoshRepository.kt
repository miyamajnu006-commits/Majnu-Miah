package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ChatMessage
import com.example.model.GameSession
import com.example.model.InstaFilter
import com.example.model.InstaPost
import com.example.model.PlayerState
import com.example.model.SessionVisibility
import com.example.model.TimeOfDay
import com.example.model.UserProfile
import com.example.model.VehicleType
import com.example.model.VoiceStream
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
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
import java.util.UUID

class LosSantoshRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // --- USER PROFILE ---

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        require(uid == userId) { "Refusing cross-user profile observation." }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(defaultName: String): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                val parsed = existing.toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                if (parsed != null) return Result.success(parsed)
            }
            val safeName = defaultName.trim().ifBlank { "Driver_${uid.take(4)}" }.take(40)
            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "avatarColor" to "#F5A623",
                "cash" to 5000L,
                "stuntScore" to 0L,
                "preferredVehicle" to VehicleType.BANSHEE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            val created = docRef.get().await().toObject(UserProfile::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: UserProfile(id = uid, userId = uid, displayName = safeName)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        displayName: String,
        avatarColor: String,
        preferredVehicle: VehicleType,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().ifBlank { "Driver" }.take(40)
            val cleanColor = if (Regex("^#[0-9A-Fa-f]{6}$").matches(avatarColor)) avatarColor else "#F5A623"
            db.collection("users").document(uid).update(
                mapOf(
                    "displayName" to cleanName,
                    "avatarColor" to cleanColor,
                    "preferredVehicle" to preferredVehicle.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun saveCareerProgress(
        cash: Long,
        stuntScore: Long,
        preferredVehicle: VehicleType,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "cash" to cash.coerceIn(0L, 999_999_999L),
                    "stuntScore" to stuntScore.coerceIn(0L, 999_999_999L),
                    "preferredVehicle" to preferredVehicle.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    // --- MULTIPLAYER SESSIONS ---

    fun observePublicSessions(): Flow<List<GameSession>> = flow {
        val uid = requireUserId()
        val path = "sessions"
        emitAll(
            db.collection("sessions")
                .whereEqualTo("visibility", SessionVisibility.PUBLIC.name)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameSession::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.memberUids.size }
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeCrewSessions(): Flow<List<GameSession>> = flow {
        val uid = requireUserId()
        val path = "sessions"
        emitAll(
            db.collection("sessions")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GameSession::class.java, ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureAndJoinMainSession(): Result<GameSession> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sessionId = "los_santosh_main"
        val path = "sessions/$sessionId"
        return try {
            val docRef = db.collection("sessions").document(sessionId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "ownerId" to uid,
                    "name" to "Los Santosh Free Roam",
                    "visibility" to SessionVisibility.PUBLIC.name,
                    "timeOfDay" to TimeOfDay.GOLDEN_HOUR.name,
                    "districtFocus" to "Downtown Maze",
                    "memberUids" to listOf(uid),
                    "maxPlayers" to 16L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val current = snap.toObject(GameSession::class.java, ServerTimestampBehavior.ESTIMATE)
                if (current != null && !current.memberUids.contains(uid) && current.memberUids.size < current.maxPlayers) {
                    docRef.update(
                        mapOf(
                            "memberUids" to (current.memberUids + uid),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            val finalSession = docRef.get().await().toObject(GameSession::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: GameSession(id = sessionId, ownerId = uid, memberUids = listOf(uid))
            Result.success(finalSession)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createSession(
        name: String,
        visibility: SessionVisibility,
        timeOfDay: TimeOfDay,
        districtFocus: String,
    ): Result<GameSession> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val sessionId = "ls_${UUID.randomUUID().toString().replace("-", "").take(10)}"
        val path = "sessions/$sessionId"
        return try {
            val cleanName = name.trim().ifBlank { "Los Santosh Crew" }.take(40)
            val cleanDistrict = districtFocus.trim().ifBlank { "Downtown Maze" }.take(40)
            val payload = mapOf(
                "ownerId" to uid,
                "name" to cleanName,
                "visibility" to visibility.name,
                "timeOfDay" to timeOfDay.name,
                "districtFocus" to cleanDistrict,
                "memberUids" to listOf(uid),
                "maxPlayers" to 16L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("sessions").document(sessionId).set(payload).await()
            val created = db.collection("sessions").document(sessionId).get().await()
                .toObject(GameSession::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: GameSession(
                    id = sessionId,
                    ownerId = uid,
                    name = cleanName,
                    visibility = visibility.name,
                    timeOfDay = timeOfDay.name,
                    districtFocus = cleanDistrict,
                    memberUids = listOf(uid),
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinSession(sessionId: String): Result<GameSession> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "sessions/$sessionId"
        return try {
            val docRef = db.collection("sessions").document(sessionId)
            val snap = docRef.get().await()
            val session = snap.toObject(GameSession::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Session not found"))
            if (!session.memberUids.contains(uid)) {
                if (session.memberUids.size >= session.maxPlayers) {
                    return Result.failure(IllegalStateException("Session is full"))
                }
                docRef.update(
                    mapOf(
                        "memberUids" to (session.memberUids + uid),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            val updated = docRef.get().await().toObject(GameSession::class.java, ServerTimestampBehavior.ESTIMATE)
                ?: session
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateSessionTimeOfDay(sessionId: String, timeOfDay: TimeOfDay): Result<Unit> {
        val path = "sessions/$sessionId"
        return try {
            requireUserId()
            db.collection("sessions").document(sessionId).update(
                mapOf(
                    "timeOfDay" to timeOfDay.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    // --- REAL-TIME PLAYER STATES ---

    fun observeSessionPlayers(
        sessionId: String,
        visibility: SessionVisibility,
    ): Flow<List<PlayerState>> = flow {
        val uid = requireUserId()
        val path = "sessions/$sessionId/players"
        val baseQuery = db.collection("sessions").document(sessionId).collection("players")
        val alignedQuery = if (visibility == SessionVisibility.PUBLIC) {
            baseQuery.whereEqualTo("sessionVisibility", SessionVisibility.PUBLIC.name)
        } else {
            baseQuery.whereArrayContains("memberUids", uid)
        }
        emitAll(
            alignedQuery
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PlayerState::class.java, ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createInitialPlayerState(
        session: GameSession,
        displayName: String,
        avatarColor: String,
        x: Double,
        y: Double,
        z: Double,
        heading: Double,
        vehicleType: VehicleType,
        cash: Long,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "sessions/${session.id}/players/$uid"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "sessionId" to session.id,
                "sessionVisibility" to session.visibility,
                "memberUids" to session.memberUids.take(24),
                "displayName" to displayName.trim().ifBlank { "Driver" }.take(40),
                "avatarColor" to avatarColor,
                "x" to x.coerceIn(-1999.0, 1999.0),
                "y" to y.coerceIn(-49.0, 499.0),
                "z" to z.coerceIn(-1999.0, 1999.0),
                "heading" to heading.coerceIn(-719.0, 719.0),
                "speed" to 0.0,
                "vx" to 0.0,
                "vz" to 0.0,
                "vehicleType" to vehicleType.name,
                "talking" to false,
                "wantedStars" to 0L,
                "cash" to cash.coerceIn(0L, 999_999_999L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            db.collection("sessions").document(session.id)
                .collection("players").document(uid)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePlayerTransform(
        sessionId: String,
        displayName: String,
        avatarColor: String,
        x: Double,
        y: Double,
        z: Double,
        heading: Double,
        speed: Double,
        vx: Double,
        vz: Double,
        vehicleType: VehicleType,
        talking: Boolean,
        wantedStars: Int,
        cash: Long,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "sessions/$sessionId/players/$uid"
        return try {
            db.collection("sessions").document(sessionId)
                .collection("players").document(uid)
                .update(
                    mapOf(
                        "displayName" to displayName.trim().ifBlank { "Driver" }.take(40),
                        "avatarColor" to avatarColor,
                        "x" to x.coerceIn(-1999.0, 1999.0),
                        "y" to y.coerceIn(-49.0, 499.0),
                        "z" to z.coerceIn(-1999.0, 1999.0),
                        "heading" to heading.coerceIn(-719.0, 719.0),
                        "speed" to speed.coerceIn(-149.0, 249.0),
                        "vx" to vx.coerceIn(-249.0, 249.0),
                        "vz" to vz.coerceIn(-249.0, 249.0),
                        "vehicleType" to vehicleType.name,
                        "talking" to talking,
                        "wantedStars" to wantedStars.coerceIn(0, 5).toLong(),
                        "cash" to cash.coerceIn(0L, 999_999_999L),
                        "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun removePlayerFromSession(sessionId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "sessions/$sessionId/players/$uid"
        return try {
            db.collection("sessions").document(sessionId)
                .collection("players").document(uid)
                .delete().await()
            db.collection("sessions").document(sessionId)
                .collection("voiceStreams").document(uid)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- REAL-TIME VOICE CHAT STREAMS ---

    fun observeVoiceStreams(
        sessionId: String,
        visibility: SessionVisibility,
    ): Flow<List<VoiceStream>> = flow {
        val uid = requireUserId()
        val path = "sessions/$sessionId/voiceStreams"
        val baseQuery = db.collection("sessions").document(sessionId).collection("voiceStreams")
        val alignedQuery = if (visibility == SessionVisibility.PUBLIC) {
            baseQuery.whereEqualTo("sessionVisibility", SessionVisibility.PUBLIC.name)
        } else {
            baseQuery.whereArrayContains("memberUids", uid)
        }
        emitAll(
            alignedQuery
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(VoiceStream::class.java, ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun publishVoiceFrame(
        session: GameSession,
        speakerName: String,
        sequence: Long,
        audioBase64: String,
        active: Boolean,
        isInitialCreate: Boolean,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "sessions/${session.id}/voiceStreams/$uid"
        val docRef = db.collection("sessions").document(session.id)
            .collection("voiceStreams").document(uid)
        val cleanName = speakerName.trim().ifBlank { "Driver" }.take(40)
        val safeB64 = audioBase64.take(15900)
        return try {
            if (isInitialCreate) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "sessionId" to session.id,
                        "sessionVisibility" to session.visibility,
                        "memberUids" to session.memberUids.take(24),
                        "speakerName" to cleanName,
                        "sequence" to sequence.coerceAtLeast(0L),
                        "sampleRate" to 8000L,
                        "codec" to "MULAW_8K",
                        "audioBase64" to safeB64,
                        "active" to active,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "speakerName" to cleanName,
                        "sequence" to sequence.coerceAtLeast(0L),
                        "audioBase64" to safeB64,
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isInitialCreate && e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                return publishVoiceFrame(session, speakerName, sequence, audioBase64, active, isInitialCreate = true)
            }
            handleFirestoreError(e, if (isInitialCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- SESSION RADIO CHAT ---

    fun observeChatMessages(
        sessionId: String,
        visibility: SessionVisibility,
    ): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        val path = "sessions/$sessionId/chatMessages"
        val baseQuery = db.collection("sessions").document(sessionId).collection("chatMessages")
        val alignedQuery = if (visibility == SessionVisibility.PUBLIC) {
            baseQuery.whereEqualTo("sessionVisibility", SessionVisibility.PUBLIC.name)
        } else {
            baseQuery.whereArrayContains("memberUids", uid)
        }
        emitAll(
            alignedQuery
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ChatMessage::class.java, ServerTimestampBehavior.ESTIMATE)
                        .reversed()
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun sendChatMessage(
        session: GameSession,
        senderName: String,
        text: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanText = text.trim()
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message cannot be empty"))
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "sessions/${session.id}/chatMessages/$msgId"
        return try {
            db.collection("sessions").document(session.id)
                .collection("chatMessages").document(msgId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "sessionId" to session.id,
                        "sessionVisibility" to session.visibility,
                        "memberUids" to session.memberUids.take(24),
                        "senderName" to senderName.trim().ifBlank { "Driver" }.take(40),
                        "text" to cleanText.take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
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

    // --- SNAPGRAM (IN-GAME INSTA FEED) ---

    fun observeInstaPosts(
        sessionId: String,
        visibility: SessionVisibility,
    ): Flow<List<InstaPost>> = flow {
        val uid = requireUserId()
        val path = "sessions/$sessionId/instaPosts"
        val baseQuery = db.collection("sessions").document(sessionId).collection("instaPosts")
        val alignedQuery = if (visibility == SessionVisibility.PUBLIC) {
            baseQuery.whereEqualTo("sessionVisibility", SessionVisibility.PUBLIC.name)
        } else {
            baseQuery.whereArrayContains("memberUids", uid)
        }
        emitAll(
            alignedQuery
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(30)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(InstaPost::class.java, ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamErrorIfAuthenticated(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createInstaPost(
        session: GameSession,
        authorName: String,
        authorColor: String,
        district: String,
        vehicleType: VehicleType,
        caption: String,
        filter: InstaFilter,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanCaption = caption.trim()
        if (cleanCaption.isEmpty()) return Result.failure(IllegalArgumentException("Caption cannot be empty"))
        val postId = "snap_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val path = "sessions/${session.id}/instaPosts/$postId"
        val cleanColor = if (Regex("^#[0-9A-Fa-f]{6}$").matches(authorColor)) authorColor else "#F5A623"
        val cleanDistrict = district.trim().ifBlank { "Downtown Maze" }.take(40)
        return try {
            db.collection("sessions").document(session.id)
                .collection("instaPosts").document(postId)
                .set(
                    mapOf(
                        "userId" to uid,
                        "sessionId" to session.id,
                        "sessionVisibility" to session.visibility,
                        "memberUids" to session.memberUids.take(24),
                        "authorName" to authorName.trim().ifBlank { "Driver" }.take(40),
                        "authorColor" to cleanColor,
                        "district" to cleanDistrict,
                        "vehicleType" to vehicleType.name,
                        "caption" to cleanCaption.take(220),
                        "filterStyle" to filter.name,
                        "likedBy" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun toggleInstaLike(
        sessionId: String,
        postId: String,
        currentLikedBy: List<String>,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "sessions/$sessionId/instaPosts/$postId"
        val nextLikedBy = if (currentLikedBy.contains(uid)) {
            currentLikedBy.filter { it != uid }
        } else {
            (currentLikedBy + uid).distinct().take(24)
        }
        return try {
            db.collection("sessions").document(sessionId)
                .collection("instaPosts").document(postId)
                .update(
                    mapOf(
                        "likedBy" to nextLikedBy,
                        "updatedAt" to FieldValue.serverTimestamp(),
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

    private fun logStreamErrorIfAuthenticated(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(toLog, operationType, path)
        }
    }
}
