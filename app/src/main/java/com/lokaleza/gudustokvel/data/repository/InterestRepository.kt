package com.lokaleza.gudustokvel.data.repository

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.lokaleza.gudustokvel.data.model.InterestDistribution
import com.lokaleza.gudustokvel.data.model.InterestEarning
import com.lokaleza.gudustokvel.data.model.MemberStatus
import kotlinx.coroutines.tasks.await

/**
 * Repository for interest distribution and earnings tracking
 *
 * Interest Split Model:
 * - Principal → Contributions Pool ONLY (never inflated by interest)
 * - 50% of interest → Borrower's interestEarned (borrower_credit)
 * - 50% of interest → Split equally among ALL active profiles (member_distribution)
 *
 * Interest is distributed PER PROFILE, not per user.
 * A user with 3 profiles earns 3x the distribution.
 * Borrower benefits twice: 50% credit + their share of the 50% split
 */
class InterestRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    companion object {
        const val BORROWER_CREDIT_RATE = 0.50     // 50% of interest goes to borrower
        const val MEMBER_DISTRIBUTION_RATE = 0.50 // 50% of interest distributed to all members
        private const val TAG = "InterestRepository"
    }

    /**
     * Distribute interest from a loan repayment
     * Called when a loan repayment is completed (typically from Cloud Function webhook)
     *
     * @param stokvelId The stokvel ID
     * @param loanId The loan being repaid
     * @param repaymentId The repayment transaction ID
     * @param repaymentAmount Total repayment amount
     * @param principalPortion Principal portion of the repayment
     * @param interestPortion Interest portion of the repayment
     * @param borrowerProfileId Profile ID of the borrower
     * @param borrowerName Name of the borrower for display
     */
    suspend fun distributeInterest(
        stokvelId: String,
        loanId: String,
        repaymentId: String,
        repaymentAmount: Double,
        principalPortion: Double,
        interestPortion: Double,
        borrowerProfileId: String,
        borrowerName: String
    ): Result<InterestDistribution> {
        return try {
            Log.d(TAG, "Distributing interest for repayment $repaymentId, amount: $repaymentAmount")

            // Get all ACTIVE members in the stokvel
            val activeMembers = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .whereEqualTo("status", MemberStatus.ACTIVE.name)
                .get()
                .await()

            val activeProfileIds = activeMembers.documents.mapNotNull { doc ->
                doc.getString("profileId")
            }

            if (activeProfileIds.isEmpty()) {
                return Result.failure(Exception("No active members to distribute interest to"))
            }

            val activeProfileCount = activeProfileIds.size

            // Calculate interest split:
            // - 50% of interest → Borrower credit
            // - 50% of interest → Split among ALL members (including borrower)
            val borrowerInterestCredit = interestPortion * BORROWER_CREDIT_RATE
            val distributedAmount = interestPortion * MEMBER_DISTRIBUTION_RATE
            val amountPerProfile = distributedAmount / activeProfileCount

            Log.d(TAG, "Borrower credit: $borrowerInterestCredit, Distributed: $distributedAmount, Per profile: $amountPerProfile to $activeProfileCount profiles")

            // Create distribution record
            val distribution = InterestDistribution(
                stokvelId = stokvelId,
                loanId = loanId,
                repaymentId = repaymentId,
                repaymentAmount = repaymentAmount,
                interestPortion = interestPortion,
                borrowerInterestCredit = borrowerInterestCredit,
                distributedAmount = distributedAmount,
                amountPerProfile = amountPerProfile,
                activeProfileCount = activeProfileCount,
                recipientProfileIds = activeProfileIds,
                borrowerProfileId = borrowerProfileId,
                borrowerName = borrowerName,
                createdAt = System.currentTimeMillis()
            )

            // Save distribution record
            val distributionRef = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("interestDistributions")
                .add(distribution.toMap())
                .await()

            val distributionId = distributionRef.id

            // Note: Pool balance is updated separately (principal only - no interest)
            // This is handled by the Cloud Function

            // Step 1: Credit borrower with their 50% bonus
            if (borrowerProfileId.isNotEmpty() && borrowerInterestCredit > 0) {
                try {
                    // Create borrower credit earning record
                    val borrowerEarning = InterestEarning(
                        profileId = borrowerProfileId,
                        stokvelId = stokvelId,
                        loanId = loanId,
                        repaymentId = repaymentId,
                        amount = borrowerInterestCredit,
                        type = "borrower_credit",
                        totalActiveProfiles = activeProfileCount,
                        borrowerName = borrowerName,
                        createdAt = System.currentTimeMillis()
                    )

                    firestore.collection("profiles")
                        .document(borrowerProfileId)
                        .collection("interestEarnings")
                        .add(borrowerEarning.toMap())
                        .await()

                    // Update borrower's total interestEarned
                    val borrowerDoc = firestore.collection("profiles")
                        .document(borrowerProfileId)
                        .get()
                        .await()

                    val currentBorrowerInterest = (borrowerDoc.data?.get("interestEarned") as? Number)?.toDouble() ?: 0.0
                    firestore.collection("profiles")
                        .document(borrowerProfileId)
                        .update("interestEarned", currentBorrowerInterest + borrowerInterestCredit)
                        .await()

                    Log.d(TAG, "Borrower credit $borrowerInterestCredit to profile $borrowerProfileId")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to credit borrower $borrowerProfileId: ${e.message}")
                }
            }

            // Step 2: Distribute 50% to ALL active profiles (including borrower)
            for (profileId in activeProfileIds) {
                try {
                    // Create member distribution earning record
                    val earning = InterestEarning(
                        profileId = profileId,
                        stokvelId = stokvelId,
                        loanId = loanId,
                        repaymentId = repaymentId,
                        amount = amountPerProfile,
                        type = "member_distribution",
                        totalDistributed = distributedAmount,
                        totalActiveProfiles = activeProfileCount,
                        borrowerName = borrowerName,
                        createdAt = System.currentTimeMillis()
                    )

                    // Save earning record in profile's subcollection
                    firestore.collection("profiles")
                        .document(profileId)
                        .collection("interestEarnings")
                        .add(earning.toMap())
                        .await()

                    // Update profile's total interestEarned
                    val profileDoc = firestore.collection("profiles")
                        .document(profileId)
                        .get()
                        .await()

                    val currentInterestEarned = (profileDoc.data?.get("interestEarned") as? Number)?.toDouble() ?: 0.0
                    firestore.collection("profiles")
                        .document(profileId)
                        .update("interestEarned", currentInterestEarned + amountPerProfile)
                        .await()

                    Log.d(TAG, "Member distribution $amountPerProfile to profile $profileId")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to distribute to profile $profileId: ${e.message}")
                    // Continue with other profiles even if one fails
                }
            }

            // Log total borrower earnings if borrower is active member
            if (activeProfileIds.contains(borrowerProfileId)) {
                val totalBorrowerEarning = borrowerInterestCredit + amountPerProfile
                Log.d(TAG, "Borrower total earning: $totalBorrowerEarning (credit: $borrowerInterestCredit + share: $amountPerProfile)")
            }

            Log.d(TAG, "Interest distribution complete: $distributionId")
            Result.success(distribution.copy(id = distributionId))
        } catch (e: Exception) {
            Log.e(TAG, "Interest distribution failed: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Get interest earnings history for a profile
     */
    suspend fun getProfileEarnings(profileId: String): Result<List<InterestEarning>> {
        return try {
            val snapshot = firestore.collection("profiles")
                .document(profileId)
                .collection("interestEarnings")
                .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()

            val earnings = snapshot.documents.map { doc ->
                InterestEarning.fromMap(doc.data ?: emptyMap(), doc.id)
            }
            Result.success(earnings)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get total interest earned by a profile
     */
    suspend fun getTotalInterestEarned(profileId: String): Result<Double> {
        return try {
            val profileDoc = firestore.collection("profiles")
                .document(profileId)
                .get()
                .await()

            val interestEarned = (profileDoc.data?.get("interestEarned") as? Number)?.toDouble() ?: 0.0
            Result.success(interestEarned)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get all interest distributions for a stokvel (admin view)
     */
    suspend fun getStokvelDistributions(stokvelId: String): Result<List<InterestDistribution>> {
        return try {
            val snapshot = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("interestDistributions")
                .orderBy("createdAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .get()
                .await()

            val distributions = snapshot.documents.map { doc ->
                InterestDistribution.fromMap(doc.data ?: emptyMap(), doc.id)
            }
            Result.success(distributions)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get earnings summary for all profiles in a stokvel (admin view)
     */
    suspend fun getStokvelEarningsSummary(stokvelId: String): Result<List<ProfileEarningsSummary>> {
        return try {
            // Get all active members
            val members = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .whereEqualTo("status", MemberStatus.ACTIVE.name)
                .get()
                .await()

            val summaries = mutableListOf<ProfileEarningsSummary>()

            for (memberDoc in members.documents) {
                val profileId = memberDoc.getString("profileId") ?: continue

                // Get profile details
                val profileDoc = firestore.collection("profiles")
                    .document(profileId)
                    .get()
                    .await()

                val displayName = profileDoc.getString("displayName") ?: "Unknown"
                val surname = profileDoc.getString("surname") ?: ""
                val interestEarned = (profileDoc.data?.get("interestEarned") as? Number)?.toDouble() ?: 0.0

                // Count earnings
                val earningsCount = firestore.collection("profiles")
                    .document(profileId)
                    .collection("interestEarnings")
                    .get()
                    .await()
                    .size()

                summaries.add(
                    ProfileEarningsSummary(
                        profileId = profileId,
                        displayName = displayName,
                        surname = surname,
                        totalEarned = interestEarned,
                        earningsCount = earningsCount
                    )
                )
            }

            // Sort by total earned descending
            Result.success(summaries.sortedByDescending { it.totalEarned })
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Calculate interest split preview (for UI display before repayment)
     */
    fun calculateInterestSplitPreview(
        repaymentAmount: Double,
        principalPortion: Double,
        interestPortion: Double,
        activeProfileCount: Int
    ): InterestSplitPreview {
        val borrowerCredit = interestPortion * BORROWER_CREDIT_RATE
        val distributedAmount = interestPortion * MEMBER_DISTRIBUTION_RATE
        val amountPerProfile = if (activeProfileCount > 0) distributedAmount / activeProfileCount else 0.0

        return InterestSplitPreview(
            totalInterest = interestPortion,
            borrowerCredit = borrowerCredit,
            distributedAmount = distributedAmount,
            amountPerProfile = amountPerProfile,
            activeProfileCount = activeProfileCount
        )
    }
}

/**
 * Summary of a profile's earnings (for admin view)
 */
data class ProfileEarningsSummary(
    val profileId: String,
    val displayName: String,
    val surname: String,
    val totalEarned: Double,
    val earningsCount: Int
) {
    val fullName: String get() = "$displayName $surname".trim()
}

/**
 * Preview of interest split (for UI)
 * - borrowerCredit: 50% of interest goes to borrower
 * - distributedAmount: 50% of interest split among all members (including borrower)
 */
data class InterestSplitPreview(
    val totalInterest: Double,
    val borrowerCredit: Double,       // 50% to borrower
    val distributedAmount: Double,    // 50% split among all members
    val amountPerProfile: Double,
    val activeProfileCount: Int
)
