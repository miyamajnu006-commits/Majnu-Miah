package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VehicleType(
    val displayName: String,
    val category: String,
    val maxSpeed: Float,
    val acceleration: Float,
    val handling: Float,
    val grip: Float,
    val bodyLength: Float,
    val bodyWidth: Float,
    val bodyHeight: Float,
    val defaultHex: String,
) {
    FOOT(
        displayName = "On Foot",
        category = "Character",
        maxSpeed = 11.5f,
        acceleration = 38f,
        handling = 8f,
        grip = 16f,
        bodyLength = 1.0f,
        bodyWidth = 0.9f,
        bodyHeight = 1.9f,
        defaultHex = "#F5A623",
    ),
    BANSHEE(
        displayName = "Banshee GT",
        category = "Sports Coupe",
        maxSpeed = 62f,
        acceleration = 34f,
        handling = 2.9f,
        grip = 7.8f,
        bodyLength = 4.6f,
        bodyWidth = 2.1f,
        bodyHeight = 1.32f,
        defaultHex = "#FF4E50",
    ),
    INFERNUS(
        displayName = "Infernus Neo",
        category = "Hypercar",
        maxSpeed = 74f,
        acceleration = 42f,
        handling = 3.1f,
        grip = 8.8f,
        bodyLength = 4.7f,
        bodyWidth = 2.2f,
        bodyHeight = 1.18f,
        defaultHex = "#F5A623",
    ),
    BUFFALO(
        displayName = "Buffalo S",
        category = "Muscle Sedan",
        maxSpeed = 56f,
        acceleration = 31f,
        handling = 2.65f,
        grip = 7.2f,
        bodyLength = 4.9f,
        bodyWidth = 2.15f,
        bodyHeight = 1.44f,
        defaultHex = "#00E5FF",
    ),
    SANDKING(
        displayName = "Sandking XL",
        category = "Off-Road 4x4",
        maxSpeed = 49f,
        acceleration = 28f,
        handling = 2.35f,
        grip = 8.4f,
        bodyLength = 5.3f,
        bodyWidth = 2.4f,
        bodyHeight = 1.95f,
        defaultHex = "#2CE59B",
    ),
    LSPD(
        displayName = "LSPD Cruiser",
        category = "Interceptor",
        maxSpeed = 64f,
        acceleration = 36f,
        handling = 2.85f,
        grip = 8.0f,
        bodyLength = 4.9f,
        bodyWidth = 2.15f,
        bodyHeight = 1.48f,
        defaultHex = "#1E293B",
    );

    companion object {
        fun fromRaw(raw: String?): VehicleType =
            entries.firstOrNull { it.name == raw } ?: BANSHEE
    }
}

enum class TimeOfDay(val label: String) {
    GOLDEN_HOUR("Golden Hour"),
    NOON("High Noon"),
    NEON_NIGHT("Neon Night");

    companion object {
        fun fromRaw(raw: String?): TimeOfDay =
            entries.firstOrNull { it.name == raw } ?: GOLDEN_HOUR
    }
}

enum class SessionVisibility {
    PUBLIC,
    CREW;

    companion object {
        fun fromRaw(raw: String?): SessionVisibility =
            entries.firstOrNull { it.name == raw } ?: PUBLIC
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Driver",
    val avatarColor: String = "#F5A623",
    val cash: Long = 5000L,
    val stuntScore: Long = 0L,
    val preferredVehicle: String = VehicleType.BANSHEE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GameSession(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "Los Santosh Free Roam",
    val visibility: String = SessionVisibility.PUBLIC.name,
    val timeOfDay: String = TimeOfDay.GOLDEN_HOUR.name,
    val districtFocus: String = "Downtown Maze",
    val memberUids: List<String> = emptyList(),
    val maxPlayers: Long = 16L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PlayerState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val sessionVisibility: String = SessionVisibility.PUBLIC.name,
    val memberUids: List<String> = emptyList(),
    val displayName: String = "Driver",
    val avatarColor: String = "#F5A623",
    val x: Double = 0.0,
    val y: Double = 0.0,
    val z: Double = 0.0,
    val heading: Double = 0.0,
    val speed: Double = 0.0,
    val vx: Double = 0.0,
    val vz: Double = 0.0,
    val vehicleType: String = VehicleType.BANSHEE.name,
    val talking: Boolean = false,
    val wantedStars: Long = 0L,
    val cash: Long = 5000L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class VoiceStream(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val sessionVisibility: String = SessionVisibility.PUBLIC.name,
    val memberUids: List<String> = emptyList(),
    val speakerName: String = "Driver",
    val sequence: Long = 0L,
    val sampleRate: Long = 8000L,
    val codec: String = "MULAW_8K",
    val audioBase64: String = "",
    val active: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val sessionVisibility: String = SessionVisibility.PUBLIC.name,
    val memberUids: List<String> = emptyList(),
    val senderName: String = "Driver",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class InstaFilter(val label: String) {
    SUNSET("Golden Hour"),
    VICE("Vice Neon"),
    GOLD("Maze Gold"),
    NOIR("Vinewood Noir");

    companion object {
        fun fromRaw(raw: String?): InstaFilter =
            entries.firstOrNull { it.name == raw } ?: SUNSET
    }
}

@Keep
@IgnoreExtraProperties
data class InstaPost(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val sessionVisibility: String = SessionVisibility.PUBLIC.name,
    val memberUids: List<String> = emptyList(),
    val authorName: String = "Driver",
    val authorColor: String = "#F5A623",
    val district: String = "Downtown Maze",
    val vehicleType: String = VehicleType.BANSHEE.name,
    val caption: String = "",
    val filterStyle: String = InstaFilter.SUNSET.name,
    val likedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class CameraMode(val label: String) {
    CHASE("Chase"),
    CLOSE("Sport Low"),
    HOOD("Hood Cam"),
    CINEMATIC("Cinematic"),
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
