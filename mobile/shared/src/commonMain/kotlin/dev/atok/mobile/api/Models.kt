package dev.atok.mobile.api

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequest(val username: String, val password: String, val deviceId: String, val platform: String, val deviceModel: String)

@Serializable
data class LoginChallenge(val challengeId: String, val maskedPhone: String = "", val expiresAt: String = "", val devOtp: String? = null)

@Serializable
data class OtpRequest(val challengeId: String, val code: String)

@Serializable
data class UserView(
    val id: String,
    val username: String,
    val displayName: String,
    val callSign: String? = null,
    val category: String = "",
    val institutionId: String? = null,
    val teamId: String? = null,
    val roles: List<String> = emptyList(),
    val licenseExpiresAt: String? = null,
)

@Serializable
data class LoginResult(val accessToken: String, val expiresAt: String = "", val user: UserView)

@Serializable
data class AppConfig(
    val locationIntervalSeconds: Int = 60,
    val onlineThresholdSeconds: Int = 180,
    val sessionTimeoutMinutes: Int = 480,
    val operator: Boolean = false,
)

/** One GNSS fix. recordedAt is ISO-8601 so fixes buffered offline keep their real time. */
@Serializable
data class LocationPoint(
    val lat: Double,
    val lon: Double,
    val accuracyM: Double? = null,
    val altitudeM: Double? = null,
    val speedMps: Double? = null,
    val headingDeg: Double? = null,
    val batteryPct: Int? = null,
    val recordedAt: String,
    val source: String = "GNSS",
)

@Serializable
data class LocationBatch(val points: List<LocationPoint>)

@Serializable
data class Position(
    val id: String,
    val name: String,
    val callSign: String? = null,
    val teamName: String? = null,
    val institutionName: String? = null,
    val lat: Double,
    val lon: Double,
    val recordedAt: String,
    val online: Boolean,
    val distanceM: Double? = null,
)

@Serializable
data class Task(
    val id: String,
    val taskType: String,
    val title: String,
    val description: String? = null,
    val status: String,
    val incidentId: String? = null,
    val lat: Double? = null,
    val lon: Double? = null,
    val masterSystem: String = "ATOK",
    val version: Long = 0,
)

@Serializable
data class Conversation(
    val id: String,
    val type: String,
    val status: String,
    val title: String,
    val peerId: String? = null,
    val members: List<String> = emptyList(),
    val lastMessageAt: String = "",
)

@Serializable
data class Message(
    val id: String,
    val conversationId: String,
    val senderId: String,
    val senderName: String = "",
    val clientMessageId: String,
    val kind: String = "TEXT",
    val body: String? = null,
    val createdAt: String = "",
    val status: String = "SENT",
)

@Serializable
data class SendMessageRequest(val clientMessageId: String, val kind: String, val body: String?, val lat: Double? = null, val lon: Double? = null)

@Serializable
data class DirectRequest(val userId: String)

@Serializable
data class StatusRequest(val status: String)

@Serializable
data class ReceiptRequest(val messageIds: List<String>, val status: String)

@Serializable
data class SosRequest(val lat: Double, val lon: Double, val note: String? = null)

@Serializable
data class Problem(val code: String? = null, val detail: String? = null, val status: Int? = null)
