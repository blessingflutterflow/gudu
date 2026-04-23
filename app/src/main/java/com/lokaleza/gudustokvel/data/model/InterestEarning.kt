package com.lokaleza.gudustokvel.data.model

import com.google.firebase.Timestamp

/**
 * Tracks individual interest earnings for a profile.
 * Created when loan repayments trigger interest distribution.
 *
 * Interest Split Model:
 * - Principal goes ONLY to Contributions Pool (never inflated by interest)
 * - 50% of interest goes to BORROWER (borrower_credit)
 * - 50% of interest is split equally among ALL active profiles (member_distribution)
 *
 * Types:
 * - borrower_credit: The 50% bonus given to the borrower for repaying
 * - member_distribution: The 50% split among all members including borrower
 */
data class InterestEarning(
    val id: String = "",
    val profileId: String = "",           // Profile that received this earning
    val stokvelId: String = "",
    val loanId: String = "",              // Loan repayment that triggered this distribution
    val repaymentId: String = "",         // Specific repayment that generated this
    val amount: Double = 0.0,             // Amount earned by this profile
    val type: String = "member_distribution", // "borrower_credit" or "member_distribution"
    val totalDistributed: Double = 0.0,   // Total amount distributed to all profiles (for member_distribution)
    val totalActiveProfiles: Int = 0,     // Number of active profiles at distribution time
    val borrowerName: String = "",        // Name of member who repaid (for display)
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "profileId" to profileId,
        "stokvelId" to stokvelId,
        "loanId" to loanId,
        "repaymentId" to repaymentId,
        "amount" to amount,
        "type" to type,
        "totalDistributed" to totalDistributed,
        "totalActiveProfiles" to totalActiveProfiles,
        "borrowerName" to borrowerName,
        "createdAt" to createdAt
    )

    companion object {
        fun fromMap(map: Map<String, Any?>, id: String = ""): InterestEarning {
            // Handle createdAt which can be Firestore Timestamp or Number
            val createdAt = when (val raw = map["createdAt"]) {
                is Timestamp -> raw.toDate().time
                is Number -> raw.toLong()
                else -> System.currentTimeMillis()
            }

            return InterestEarning(
                id = id,
                profileId = map["profileId"] as? String ?: "",
                stokvelId = map["stokvelId"] as? String ?: "",
                loanId = map["loanId"] as? String ?: "",
                repaymentId = map["repaymentId"] as? String ?: "",
                amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
                type = map["type"] as? String ?: "member_distribution",
                totalDistributed = (map["totalDistributed"] as? Number)?.toDouble() ?: 0.0,
                totalActiveProfiles = (map["totalActiveProfiles"] as? Number)?.toInt() ?: 0,
                borrowerName = map["borrowerName"] as? String ?: "",
                createdAt = createdAt
            )
        }
    }
}

/**
 * Tracks each interest distribution event at the stokvel level.
 * One distribution event creates multiple InterestEarning records (one per active profile).
 *
 * Distribution Model:
 * - Principal → Contributions Pool (not inflated by interest)
 * - 50% of interest → Borrower's interestEarned (borrower_credit)
 * - 50% of interest → Split equally among ALL active profiles (member_distribution)
 */
data class InterestDistribution(
    val id: String = "",
    val stokvelId: String = "",
    val loanId: String = "",
    val repaymentId: String = "",
    val repaymentAmount: Double = 0.0,        // Total repayment amount
    val interestPortion: Double = 0.0,        // Interest portion of the repayment
    val borrowerInterestCredit: Double = 0.0, // 50% of interest - goes to borrower
    val distributedAmount: Double = 0.0,      // 50% of interest - split among all members
    val amountPerProfile: Double = 0.0,       // distributedAmount / activeProfileCount
    val activeProfileCount: Int = 0,          // Number of active profiles at distribution time
    val recipientProfileIds: List<String> = emptyList(), // Profiles that received distribution
    val borrowerProfileId: String = "",
    val borrowerName: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "stokvelId" to stokvelId,
        "loanId" to loanId,
        "repaymentId" to repaymentId,
        "repaymentAmount" to repaymentAmount,
        "interestPortion" to interestPortion,
        "borrowerInterestCredit" to borrowerInterestCredit,
        "distributedAmount" to distributedAmount,
        "amountPerProfile" to amountPerProfile,
        "activeProfileCount" to activeProfileCount,
        "recipientProfileIds" to recipientProfileIds,
        "borrowerProfileId" to borrowerProfileId,
        "borrowerName" to borrowerName,
        "createdAt" to createdAt
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(map: Map<String, Any?>, id: String = ""): InterestDistribution {
            val createdAt = when (val raw = map["createdAt"]) {
                is Timestamp -> raw.toDate().time
                is Number -> raw.toLong()
                else -> System.currentTimeMillis()
            }

            return InterestDistribution(
                id = id,
                stokvelId = map["stokvelId"] as? String ?: "",
                loanId = map["loanId"] as? String ?: "",
                repaymentId = map["repaymentId"] as? String ?: "",
                repaymentAmount = (map["repaymentAmount"] as? Number)?.toDouble() ?: 0.0,
                interestPortion = (map["interestPortion"] as? Number)?.toDouble() ?: 0.0,
                borrowerInterestCredit = (map["borrowerInterestCredit"] as? Number)?.toDouble() ?: 0.0,
                distributedAmount = (map["distributedAmount"] as? Number)?.toDouble() ?: 0.0,
                amountPerProfile = (map["amountPerProfile"] as? Number)?.toDouble() ?: 0.0,
                activeProfileCount = (map["activeProfileCount"] as? Number)?.toInt() ?: 0,
                recipientProfileIds = (map["recipientProfileIds"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                borrowerProfileId = map["borrowerProfileId"] as? String ?: "",
                borrowerName = map["borrowerName"] as? String ?: "",
                createdAt = createdAt
            )
        }
    }
}
