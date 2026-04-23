package com.lokaleza.gudustokvel.data.model

data class User(
    val uid: String = "",
    val phoneNumber: String = "",
    val email: String = "",
    val currentProfileId: String? = null,
    val profileIds: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "uid" to uid,
            "phoneNumber" to phoneNumber,
            "email" to email,
            "currentProfileId" to currentProfileId,
            "profileIds" to profileIds,
            "createdAt" to createdAt
        )
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): User {
            return User(
                uid = map["uid"] as? String ?: "",
                phoneNumber = map["phoneNumber"] as? String ?: "",
                email = map["email"] as? String ?: "",
                currentProfileId = map["currentProfileId"] as? String,
                profileIds = map["profileIds"] as? List<String> ?: emptyList(),
                createdAt = map["createdAt"] as? Long ?: System.currentTimeMillis()
            )
        }
    }
}
