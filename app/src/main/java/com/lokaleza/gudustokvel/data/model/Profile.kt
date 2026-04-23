package com.lokaleza.gudustokvel.data.model

data class Profile(
    val id: String = "",
    val userId: String = "",
    val stokvelId: String? = null,
    val displayName: String = "",
    val surname: String = "",
    val role: ProfileRole = ProfileRole.MEMBER,
    val photoUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val stats: ProfileStats = ProfileStats(),
    // Interest earnings tracking
    val interestEarned: Double = 0.0  // Cumulative interest earned by this profile
) {
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "id" to id,
            "userId" to userId,
            "stokvelId" to stokvelId,
            "displayName" to displayName,
            "surname" to surname,
            "role" to role.name,
            "photoUrl" to photoUrl,
            "createdAt" to createdAt,
            "stats" to stats.toMap(),
            "interestEarned" to interestEarned
        )
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): Profile {
            return Profile(
                id = map["id"] as? String ?: "",
                userId = map["userId"] as? String ?: "",
                stokvelId = map["stokvelId"] as? String,
                displayName = map["displayName"] as? String ?: "",
                surname = map["surname"] as? String ?: "",
                role = ProfileRole.valueOf(map["role"] as? String ?: "MEMBER"),
                photoUrl = map["photoUrl"] as? String,
                createdAt = map["createdAt"] as? Long ?: System.currentTimeMillis(),
                stats = (map["stats"] as? Map<*, *>)?.let { statsMap ->
                    ProfileStats.fromMap(statsMap as Map<String, Any?>)
                } ?: ProfileStats(),
                interestEarned = (map["interestEarned"] as? Number)?.toDouble() ?: 0.0
            )
        }
    }
}

enum class ProfileRole {
    CREATOR,  // Super admin who created the stokvel
    ADMIN,    // Can approve/manage but can't delete stokvel
    MEMBER    // Regular member
}

data class ProfileStats(
    val totalContributed: Double = 0.0,
    val totalBorrowed: Double = 0.0,
    val outstandingDebt: Double = 0.0
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "totalContributed" to totalContributed,
            "totalBorrowed" to totalBorrowed,
            "outstandingDebt" to outstandingDebt
        )
    }

    companion object {
        fun fromMap(map: Map<String, Any?>): ProfileStats {
            return ProfileStats(
                totalContributed = (map["totalContributed"] as? Number)?.toDouble() ?: 0.0,
                totalBorrowed = (map["totalBorrowed"] as? Number)?.toDouble() ?: 0.0,
                outstandingDebt = (map["outstandingDebt"] as? Number)?.toDouble() ?: 0.0
            )
        }
    }
}
