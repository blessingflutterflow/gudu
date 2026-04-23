package com.lokaleza.gudustokvel.data.model

data class Stokvel(
    val id: String = "",
    val name: String = "",
    val description: String = "",
    val inviteCode: String = "",
    val creatorId: String = "", // Creator's profile ID
    val creatorUserId: String = "", // Creator's user account ID
    val poolBalance: Double = 0.0,
    val canCreateNew: Boolean = false, // Toggle to disable/enable stokvel creation
    val requiresApproval: Boolean = true, // Require admin approval for new members
    val allowMemberInvites: Boolean = false, // Allow members to invite others
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    // Aggregate fields (updated via Cloud Functions or app logic)
    val memberCount: Int = 1, // Starts with creator
    val totalContributions: Double = 0.0,
    val activeLoansCount: Int = 0,
    // Admin bank details for loan interest split
    val adminBankDetails: AdminBankDetails? = null
) {
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "id" to id,
            "name" to name,
            "description" to description,
            "inviteCode" to inviteCode,
            "creatorId" to creatorId,
            "creatorUserId" to creatorUserId,
            "poolBalance" to poolBalance,
            "canCreateNew" to canCreateNew,
            "requiresApproval" to requiresApproval,
            "allowMemberInvites" to allowMemberInvites,
            "createdAt" to createdAt,
            "updatedAt" to updatedAt,
            "memberCount" to memberCount,
            "totalContributions" to totalContributions,
            "activeLoansCount" to activeLoansCount,
            "adminBankDetails" to adminBankDetails?.toMap()
        )
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): Stokvel {
            val adminBankDetailsMap = map["adminBankDetails"] as? Map<String, Any?>
            return Stokvel(
                id = map["id"] as? String ?: "",
                name = map["name"] as? String ?: "",
                description = map["description"] as? String ?: "",
                inviteCode = map["inviteCode"] as? String ?: "",
                creatorId = map["creatorId"] as? String ?: "",
                creatorUserId = map["creatorUserId"] as? String ?: "",
                poolBalance = (map["poolBalance"] as? Number)?.toDouble() ?: 0.0,
                canCreateNew = map["canCreateNew"] as? Boolean ?: false,
                requiresApproval = map["requiresApproval"] as? Boolean ?: true,
                allowMemberInvites = map["allowMemberInvites"] as? Boolean ?: false,
                createdAt = (map["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                updatedAt = (map["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                memberCount = (map["memberCount"] as? Number)?.toInt() ?: 1,
                totalContributions = (map["totalContributions"] as? Number)?.toDouble() ?: 0.0,
                activeLoansCount = (map["activeLoansCount"] as? Number)?.toInt() ?: 0,
                adminBankDetails = adminBankDetailsMap?.let { AdminBankDetails.fromMap(it) }
            )
        }

        // Generate a unique 6-character invite code
        fun generateInviteCode(): String {
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // Removed confusing chars like 0, O, 1, I
            return (1..6)
                .map { chars.random() }
                .joinToString("")
        }
    }
}

data class StokvelMember(
    val profileId: String = "",
    val userId: String = "",
    val role: ProfileRole = ProfileRole.MEMBER,
    val joinedAt: Long = System.currentTimeMillis(),
    val status: MemberStatus = MemberStatus.ACTIVE,
    val approvedAt: Long? = null,   // When admin approved (if requiresApproval was true)
    val removedAt: Long? = null     // When member was removed (for audit trail)
) {
    fun toMap(): Map<String, Any?> {
        return mapOf(
            "profileId" to profileId,
            "userId" to userId,
            "role" to role.name,
            "joinedAt" to joinedAt,
            "status" to status.name,
            "approvedAt" to approvedAt,
            "removedAt" to removedAt
        )
    }

    companion object {
        fun fromMap(map: Map<String, Any?>): StokvelMember {
            return StokvelMember(
                profileId = map["profileId"] as? String ?: "",
                userId = map["userId"] as? String ?: "",
                role = ProfileRole.valueOf(map["role"] as? String ?: "MEMBER"),
                joinedAt = (map["joinedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                status = MemberStatus.valueOf(map["status"] as? String ?: "ACTIVE"),
                approvedAt = (map["approvedAt"] as? Number)?.toLong(),
                removedAt = (map["removedAt"] as? Number)?.toLong()
            )
        }
    }
}

enum class MemberStatus {
    PENDING,  // Waiting for admin approval
    ACTIVE,   // Active member
    REMOVED   // Removed from stokvel
}

// Admin bank details for Paystack subaccount (loan interest split)
data class AdminBankDetails(
    val bankCode: String = "",
    val bankName: String = "",
    val accountNumber: String = "",
    val accountName: String = "", // Verified name from Paystack
    val subaccountCode: String = "", // Paystack subaccount code
    val subaccountId: String = "", // Paystack subaccount ID
    val verified: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any> {
        return mapOf(
            "bankCode" to bankCode,
            "bankName" to bankName,
            "accountNumber" to accountNumber,
            "accountName" to accountName,
            "subaccountCode" to subaccountCode,
            "subaccountId" to subaccountId,
            "verified" to verified,
            "createdAt" to createdAt,
            "updatedAt" to updatedAt
        )
    }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>): AdminBankDetails {
            return AdminBankDetails(
                bankCode = map["bankCode"] as? String ?: "",
                bankName = map["bankName"] as? String ?: "",
                accountNumber = map["accountNumber"] as? String ?: "",
                accountName = map["accountName"] as? String ?: "",
                subaccountCode = map["subaccountCode"] as? String ?: "",
                subaccountId = map["subaccountId"] as? String ?: "",
                verified = map["verified"] as? Boolean ?: false,
                createdAt = (map["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                updatedAt = (map["updatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        }
    }
}
