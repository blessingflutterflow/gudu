package com.lokaleza.gudustokvel.data.model

import com.google.firebase.Timestamp

enum class NotificationType(val value: String) {
    CONTRIBUTION("contribution"),
    LOAN_REQUEST("loan_request"),
    LOAN_APPROVED("loan_approved"),
    LOAN_DISBURSED("loan_disbursed"),
    LOAN_REPAYMENT("loan_repayment"),
    MEMBER_JOINED("member_joined"),
    GENERAL("general");

    companion object {
        fun fromValue(value: String): NotificationType {
            return entries.find { it.value == value } ?: GENERAL
        }
    }
}

data class Notification(
    val id: String = "",
    val stokvelId: String = "",
    val type: NotificationType = NotificationType.GENERAL,
    val title: String = "",
    val message: String = "",
    val data: Map<String, Any> = emptyMap(),
    val isRead: Boolean = false,
    val createdAt: Timestamp? = null,
    // For targeting specific users (null = all admins)
    val targetUserId: String? = null,
    val targetProfileId: String? = null
) {
    companion object {
        fun fromMap(map: Map<String, Any>, id: String): Notification {
            return Notification(
                id = id,
                stokvelId = map["stokvelId"] as? String ?: "",
                type = NotificationType.fromValue(map["type"] as? String ?: "general"),
                title = map["title"] as? String ?: "",
                message = map["message"] as? String ?: "",
                data = (map["data"] as? Map<String, Any>) ?: emptyMap(),
                isRead = map["isRead"] as? Boolean ?: false,
                createdAt = map["createdAt"] as? Timestamp,
                targetUserId = map["targetUserId"] as? String,
                targetProfileId = map["targetProfileId"] as? String
            )
        }
    }

    fun toMap(): Map<String, Any?> {
        return mapOf(
            "stokvelId" to stokvelId,
            "type" to type.value,
            "title" to title,
            "message" to message,
            "data" to data,
            "isRead" to isRead,
            "createdAt" to createdAt,
            "targetUserId" to targetUserId,
            "targetProfileId" to targetProfileId
        )
    }
}
