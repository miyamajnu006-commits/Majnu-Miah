package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.VoiceChatEngine
import com.example.audio.VoiceMode
import com.example.data.LosSantoshRepository
import com.example.engine.CityRenderer
import com.example.engine.InputControls
import com.example.engine.PhysicsEngine
import com.example.engine.PhysicsSnapshot
import com.example.engine.ProjectedNameTag
import com.example.model.CameraMode
import com.example.model.ChatMessage
import com.example.model.GameSession
import com.example.model.InstaFilter
import com.example.model.InstaPost
import com.example.model.PlayerState
import com.example.model.SessionVisibility
import com.example.model.TimeOfDay
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.VehicleType
import com.example.model.VoiceStream
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ActiveHudState(
    val speedKmh: Int = 0,
    val health: Float = 1f,
    val armor: Float = 1f,
    val nitroCharge: Float = 1f,
    val isNitroActive: Boolean = false,
    val isDrifting: Boolean = false,
    val isAirborne: Boolean = false,
    val vehicleType: VehicleType = VehicleType.BANSHEE,
    val vehicleColorHex: String = "#F5A623",
    val cash: Long = 5000L,
    val stuntScore: Long = 0L,
    val wantedStars: Int = 0,
    val districtName: String = "Downtown Los Santosh",
    val nearbyVehicleName: String? = null,
    val stuntBanner: String? = null,
    val playerX: Float = -65f,
    val playerZ: Float = 15f,
    val playerHeadingDeg: Float = 0f,
    val nameTags: List<ProjectedNameTag> = emptyList(),
)

data class VoiceHudState(
    val mode: VoiceMode = VoiceMode.MUTED,
    val hasMicPermission: Boolean = false,
    val micLevel: Float = 0f,
    val isTransmitting: Boolean = false,
    val speakerMuted: Boolean = false,
    val activeSpeakerNames: List<String> = emptyList(),
)

class LosSantoshViewModel(
    private val repository: LosSantoshRepository,
    val currentUserId: String,
    initialDisplayName: String,
) : ViewModel() {

    companion object {
        private const val TAG = "LosSantoshVM"
        private const val STOP_TIMEOUT_MS = 5000L
    }

    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Profile observe error", root)
            emit(UiState.Error(root.message ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val publicSessionsState: StateFlow<UiState<List<GameSession>>> = repository.observePublicSessions()
        .map<List<GameSession>, UiState<List<GameSession>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Public sessions observe error", root)
            emit(UiState.Error(root.message ?: "Failed to load sessions"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val crewSessionsState: StateFlow<UiState<List<GameSession>>> = repository.observeCrewSessions()
        .map<List<GameSession>, UiState<List<GameSession>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            val root = fsErr ?: error
            Log.w(TAG, "Crew sessions observe error", root)
            emit(UiState.Error(root.message ?: "Failed to load crew sessions"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    private val _activeSession = MutableStateFlow<GameSession?>(null)
    val activeSession: StateFlow<GameSession?> = _activeSession.asStateFlow()

    private val _remotePlayers = MutableStateFlow<List<PlayerState>>(emptyList())
    val remotePlayers: StateFlow<List<PlayerState>> = _remotePlayers.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _instaPosts = MutableStateFlow<List<InstaPost>>(emptyList())
    val instaPosts: StateFlow<List<InstaPost>> = _instaPosts.asStateFlow()

    private val _hudState = MutableStateFlow(ActiveHudState())
    val hudState: StateFlow<ActiveHudState> = _hudState.asStateFlow()

    private val _voiceState = MutableStateFlow(VoiceHudState())
    val voiceState: StateFlow<VoiceHudState> = _voiceState.asStateFlow()

    private val _timeOfDay = MutableStateFlow(TimeOfDay.GOLDEN_HOUR)
    val timeOfDay: StateFlow<TimeOfDay> = _timeOfDay.asStateFlow()

    private val _cameraMode = MutableStateFlow(CameraMode.CHASE)
    val cameraMode: StateFlow<CameraMode> = _cameraMode.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val physicsEngine = PhysicsEngine()

    val cityRenderer: CityRenderer = CityRenderer(physicsEngine) { snap, tags ->
        onPhysicsHudTick(snap, tags)
    }

    private var hasCreatedPlayerDoc = false
    private var hasCreatedVoiceDoc = false
    private var sessionJobs: Job? = null
    private var syncLoopJob: Job? = null
    private var profileSeeded = false
    private var lastSyncedProfileCash = 5000L

    private val voiceEngine = VoiceChatEngine(
        scope = viewModelScope,
        onEncodedFrame = { seq, b64, active ->
            val session = _activeSession.value ?: return@VoiceChatEngine
            val name = currentDisplayName()
            val isFirst = !hasCreatedVoiceDoc
            val res = repository.publishVoiceFrame(
                session = session,
                speakerName = name,
                sequence = seq,
                audioBase64 = b64,
                active = active,
                isInitialCreate = isFirst,
            )
            if (res.isSuccess) hasCreatedVoiceDoc = true
        },
        onMicLevelChanged = { level, transmitting ->
            _voiceState.update {
                it.copy(micLevel = level, isTransmitting = transmitting)
            }
        },
    )

    init {
        viewModelScope.launch {
            val res = repository.ensureUserProfile(initialDisplayName)
            res.onSuccess { profile ->
                if (!profileSeeded) {
                    profileSeeded = true
                    physicsEngine.cash = profile.cash
                    physicsEngine.stuntScore = profile.stuntScore
                    physicsEngine.vehicleType = VehicleType.fromRaw(profile.preferredVehicle)
                    physicsEngine.vehicleColorHex = profile.avatarColor
                    lastSyncedProfileCash = profile.cash
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to initialize profile"
            }
        }
    }

    private fun currentDisplayName(): String {
        val state = userProfileState.value
        return if (state is UiState.Success && state.data != null) {
            state.data.displayName
        } else {
            "Driver"
        }
    }

    private fun currentColorHex(): String {
        val state = userProfileState.value
        return if (state is UiState.Success && state.data != null) {
            state.data.avatarColor
        } else {
            "#F5A623"
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun updateProfile(displayName: String, avatarColor: String, preferredVehicle: VehicleType) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateProfilePreferences(displayName, avatarColor, preferredVehicle)
            res.onSuccess {
                physicsEngine.vehicleColorHex = avatarColor
                if (physicsEngine.vehicleType != VehicleType.FOOT) {
                    physicsEngine.spawnGarageVehicle(preferredVehicle, avatarColor)
                }
                _statusBanner.value = "Garage & callsign saved!"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to update profile"
            }
            _isBusy.value = false
        }
    }

    fun quickPlayMainSession() {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.ensureAndJoinMainSession()
            res.onSuccess { enterSession(it) }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not join Los Santosh" }
            _isBusy.value = false
        }
    }

    fun createAndEnterSession(
        name: String,
        visibility: SessionVisibility,
        timeOfDay: TimeOfDay,
        districtFocus: String,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createSession(name, visibility, timeOfDay, districtFocus)
            res.onSuccess { enterSession(it) }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not create session" }
            _isBusy.value = false
        }
    }

    fun joinAndEnterSession(sessionId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.joinSession(sessionId)
            res.onSuccess { enterSession(it) }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not join session" }
            _isBusy.value = false
        }
    }

    private fun enterSession(session: GameSession) {
        leaveSessionSyncOnly()
        _activeSession.value = session
        hasCreatedPlayerDoc = false
        hasCreatedVoiceDoc = false

        val tod = TimeOfDay.fromRaw(session.timeOfDay)
        _timeOfDay.value = tod
        cityRenderer.timeOfDay = tod

        // Spawn at session's district focus
        when (session.districtFocus) {
            "Vespucci Beach" -> {
                physicsEngine.x = -205f
                physicsEngine.z = -55f
                physicsEngine.headingDeg = 180f
            }
            "Vinewood Hills" -> {
                physicsEngine.x = 5f
                physicsEngine.z = -245f
                physicsEngine.headingDeg = 180f
            }
            "LSIA Stunt Park" -> {
                physicsEngine.x = -65f
                physicsEngine.z = 325f
                physicsEngine.headingDeg = 0f
            }
            else -> {
                physicsEngine.x = -65f
                physicsEngine.z = 15f
                physicsEngine.headingDeg = 0f
            }
        }
        physicsEngine.vx = 0f
        physicsEngine.vz = 0f
        physicsEngine.vy = 0f
        physicsEngine.y = 0.4f

        val vis = SessionVisibility.fromRaw(session.visibility)

        sessionJobs = viewModelScope.launch {
            // Create initial player presence
            val initRes = repository.createInitialPlayerState(
                session = session,
                displayName = currentDisplayName(),
                avatarColor = physicsEngine.vehicleColorHex,
                x = physicsEngine.x.toDouble(),
                y = physicsEngine.y.toDouble(),
                z = physicsEngine.z.toDouble(),
                heading = physicsEngine.headingDeg.toDouble(),
                vehicleType = physicsEngine.vehicleType,
                cash = physicsEngine.cash,
            )
            if (initRes.isSuccess) hasCreatedPlayerDoc = true

            launch {
                repository.observeSessionPlayers(session.id, vis)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                        Log.w(TAG, "Player stream error", err)
                    }
                    .collect { list ->
                        _remotePlayers.value = list
                        cityRenderer.updateRemotePlayers(list, currentUserId)
                    }
            }

            launch {
                repository.observeVoiceStreams(session.id, vis)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                        Log.w(TAG, "Voice stream error", err)
                    }
                    .collect { streams ->
                        val activeSpeakers = streams
                            .filter { it.active && it.userId != currentUserId && !voiceEngine.isPeerMuted(it.userId) }
                            .map { it.speakerName }
                        _voiceState.update { it.copy(activeSpeakerNames = activeSpeakers) }
                        voiceEngine.playIncomingStreams(streams, currentUserId)
                    }
            }

            launch {
                repository.observeChatMessages(session.id, vis)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                        Log.w(TAG, "Chat stream error", err)
                    }
                    .collect { msgs ->
                        _chatMessages.value = msgs
                    }
            }

            launch {
                repository.observeInstaPosts(session.id, vis)
                    .catch { err ->
                        if (err is CancellationException && err.cause == null) throw err
                        Log.w(TAG, "Insta stream error", err)
                    }
                    .collect { posts ->
                        _instaPosts.value = posts
                    }
            }
        }

        // Real-time multiplayer transform sync loop (~180ms) + career persistence every 10s
        syncLoopJob = viewModelScope.launch {
            var ticks = 0
            while (isActive) {
                delay(180L)
                ticks++
                val s = _activeSession.value ?: break
                if (!hasCreatedPlayerDoc) {
                    val created = repository.createInitialPlayerState(
                        session = s,
                        displayName = currentDisplayName(),
                        avatarColor = physicsEngine.vehicleColorHex,
                        x = physicsEngine.x.toDouble(),
                        y = physicsEngine.y.toDouble(),
                        z = physicsEngine.z.toDouble(),
                        heading = physicsEngine.headingDeg.toDouble(),
                        vehicleType = physicsEngine.vehicleType,
                        cash = physicsEngine.cash,
                    )
                    if (created.isSuccess) hasCreatedPlayerDoc = true
                } else {
                    val res = repository.updatePlayerTransform(
                        sessionId = s.id,
                        displayName = currentDisplayName(),
                        avatarColor = physicsEngine.vehicleColorHex,
                        x = physicsEngine.x.toDouble(),
                        y = physicsEngine.y.toDouble(),
                        z = physicsEngine.z.toDouble(),
                        heading = physicsEngine.headingDeg.toDouble(),
                        speed = kotlin.math.sqrt(physicsEngine.vx * physicsEngine.vx + physicsEngine.vz * physicsEngine.vz).toDouble(),
                        vx = physicsEngine.vx.toDouble(),
                        vz = physicsEngine.vz.toDouble(),
                        vehicleType = physicsEngine.vehicleType,
                        talking = _voiceState.value.isTransmitting,
                        wantedStars = physicsEngine.wantedStars,
                        cash = physicsEngine.cash,
                    )
                    if (res.isFailure) {
                        val err = res.exceptionOrNull()
                        if (err is FirebaseFirestoreException && err.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                            hasCreatedPlayerDoc = false
                        }
                    }
                }

                if (ticks % 55 == 0 || physicsEngine.cash != lastSyncedProfileCash) {
                    lastSyncedProfileCash = physicsEngine.cash
                    repository.saveCareerProgress(
                        cash = physicsEngine.cash,
                        stuntScore = physicsEngine.stuntScore,
                        preferredVehicle = if (physicsEngine.vehicleType == VehicleType.FOOT) VehicleType.BANSHEE else physicsEngine.vehicleType,
                    )
                }
            }
        }
    }

    fun leaveSession() {
        val session = _activeSession.value ?: return
        viewModelScope.launch {
            withContext(NonCancellable) {
                repository.saveCareerProgress(
                    cash = physicsEngine.cash,
                    stuntScore = physicsEngine.stuntScore,
                    preferredVehicle = if (physicsEngine.vehicleType == VehicleType.FOOT) VehicleType.BANSHEE else physicsEngine.vehicleType,
                )
                repository.removePlayerFromSession(session.id)
            }
            leaveSessionSyncOnly()
        }
    }

    private fun leaveSessionSyncOnly() {
        syncLoopJob?.cancel()
        syncLoopJob = null
        sessionJobs?.cancel()
        sessionJobs = null
        voiceEngine.stopCapture()
        _voiceState.update { it.copy(mode = VoiceMode.MUTED, isTransmitting = false, micLevel = 0f, activeSpeakerNames = emptyList()) }
        _activeSession.value = null
        _remotePlayers.value = emptyList()
        _chatMessages.value = emptyList()
        _instaPosts.value = emptyList()
        hasCreatedPlayerDoc = false
        hasCreatedVoiceDoc = false
    }

    // --- CONTROLS & GAMEPLAY ACTIONS ---

    fun updateControls(newControls: InputControls) {
        cityRenderer.controls = newControls
    }

    fun resetCameraOrbit() {
        cityRenderer.cameraYawOffsetDeg = 0f
        cityRenderer.cameraPitchDeg = 17f
        _cameraMode.value = CameraMode.CHASE
        cityRenderer.cameraMode = CameraMode.CHASE
    }

    fun cycleCameraMode() {
        val entries = CameraMode.entries
        val next = entries[(_cameraMode.value.ordinal + 1) % entries.size]
        selectCameraMode(next)
    }

    fun selectCameraMode(mode: CameraMode) {
        _cameraMode.value = mode
        cityRenderer.cameraMode = mode
    }

    fun toggleEnterExitVehicle() {
        physicsEngine.toggleEnterExitVehicle()
    }

    fun switchGarageVehicle(type: VehicleType, colorHex: String = currentColorHex()) {
        physicsEngine.spawnGarageVehicle(type, colorHex)
        viewModelScope.launch {
            repository.saveCareerProgress(physicsEngine.cash, physicsEngine.stuntScore, type)
        }
    }

    fun cycleTimeOfDay() {
        val next = when (_timeOfDay.value) {
            TimeOfDay.GOLDEN_HOUR -> TimeOfDay.NOON
            TimeOfDay.NOON -> TimeOfDay.NEON_NIGHT
            TimeOfDay.NEON_NIGHT -> TimeOfDay.GOLDEN_HOUR
        }
        _timeOfDay.value = next
        cityRenderer.timeOfDay = next
        val session = _activeSession.value
        if (session != null && session.ownerId == currentUserId) {
            viewModelScope.launch {
                repository.updateSessionTimeOfDay(session.id, next)
            }
        }
    }

    fun sendRadioChat(text: String) {
        val session = _activeSession.value ?: return
        viewModelScope.launch {
            repository.sendChatMessage(session, currentDisplayName(), text)
        }
    }

    fun postToInsta(caption: String, filter: InstaFilter) {
        val session = _activeSession.value ?: return
        viewModelScope.launch {
            val res = repository.createInstaPost(
                session = session,
                authorName = currentDisplayName(),
                authorColor = physicsEngine.vehicleColorHex,
                district = _hudState.value.districtName,
                vehicleType = physicsEngine.vehicleType,
                caption = caption,
                filter = filter,
            )
            res.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to post Snap"
            }
        }
    }

    fun toggleInstaLike(post: InstaPost) {
        val session = _activeSession.value ?: return
        if (post.id.isBlank()) return
        viewModelScope.launch {
            repository.toggleInstaLike(session.id, post.id, post.likedBy)
        }
    }

    fun bribeLspd(): Boolean {
        val ok = physicsEngine.bribeLspd()
        if (!ok) {
            _statusBanner.value = if (physicsEngine.wantedStars == 0) {
                "No active LSPD Wanted stars"
            } else {
                "Need $1,000 in Maze Bank to clear Wanted stars"
            }
        }
        return ok
    }

    fun buyArmorAndRepair(): Boolean {
        val ok = physicsEngine.buyArmorAndRepair()
        if (!ok) {
            _statusBanner.value = "Need $400 for full Armor & Nitro refill"
        }
        return ok
    }

    // --- VOICE CHAT CONTROLS ---

    fun onMicPermissionResult(granted: Boolean) {
        _voiceState.update { it.copy(hasMicPermission = granted) }
        if (granted) {
            voiceEngine.startCaptureIfPermitted()
        } else {
            voiceEngine.mode = VoiceMode.MUTED
            _voiceState.update { it.copy(mode = VoiceMode.MUTED) }
            _statusBanner.value = "Microphone permission is required to talk in voice chat."
        }
    }

    fun setVoiceMode(mode: VoiceMode, hasMicPermission: Boolean) {
        _voiceState.update { it.copy(hasMicPermission = hasMicPermission, mode = mode) }
        voiceEngine.mode = mode
        if (mode == VoiceMode.MUTED) {
            voiceEngine.pttPressed = false
            voiceEngine.stopCapture()
        } else if (hasMicPermission) {
            voiceEngine.startCaptureIfPermitted()
        }
    }

    fun setPushToTalkPressed(pressed: Boolean) {
        voiceEngine.pttPressed = pressed
    }

    fun toggleSpeakerMute() {
        val next = !voiceEngine.speakerMuted
        voiceEngine.speakerMuted = next
        _voiceState.update { it.copy(speakerMuted = next) }
    }

    fun togglePeerMute(uid: String) {
        voiceEngine.togglePeerMute(uid)
    }

    fun isPeerMuted(uid: String): Boolean = voiceEngine.isPeerMuted(uid)

    private fun onPhysicsHudTick(snap: PhysicsSnapshot, tags: List<ProjectedNameTag>) {
        _hudState.value = ActiveHudState(
            speedKmh = (snap.speedMs * 3.6f).toInt(),
            health = snap.health,
            armor = snap.armor,
            nitroCharge = snap.nitroCharge,
            isNitroActive = snap.isNitroActive,
            isDrifting = snap.isDrifting,
            isAirborne = snap.isAirborne,
            vehicleType = snap.vehicleType,
            vehicleColorHex = snap.vehicleColorHex,
            cash = snap.cash,
            stuntScore = snap.stuntScore,
            wantedStars = snap.wantedStars,
            districtName = snap.districtName,
            nearbyVehicleName = snap.nearbyVehicle?.type?.displayName,
            stuntBanner = snap.stuntBanner,
            playerX = snap.x,
            playerZ = snap.z,
            playerHeadingDeg = snap.headingDeg,
            nameTags = tags,
        )
    }

    override fun onCleared() {
        super.onCleared()
        syncLoopJob?.cancel()
        sessionJobs?.cancel()
        voiceEngine.releaseAll()
    }
}
