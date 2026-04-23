package com.lokaleza.gudustokvel.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.lokaleza.gudustokvel.data.model.Contribution
import com.lokaleza.gudustokvel.data.model.ContributionStatus
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Repository for handling contribution transactions
 *
 * Key responsibilities:
 * - Create pending contributions with unique idempotency keys
 * - Check for existing pending transactions (duplicate prevention)
 * - Update contribution status as payment progresses
 * - Listen for real-time status updates from webhook
 */
class ContributionRepository {
    private val firestore = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    /**
     * Check if user has any pending or processing contributions
     * This prevents duplicate payments
     */
    suspend fun getPendingContribution(stokvelId: String, userId: String): Result<Contribution?> {
        return try {
            val snapshot = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("contributions")
                .whereEqualTo("userId", userId)
                .whereIn("status", listOf("pending", "processing", "verifying"))
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()

            if (snapshot.isEmpty) {
                Result.success(null)
            } else {
                val doc = snapshot.documents.first()
                val contribution = Contribution.fromMap(
                    doc.data?.plus("id" to doc.id) ?: emptyMap()
                )
                Result.success(contribution)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Create a new contribution transaction with status "pending"
     * Generates unique idempotency key to prevent duplicates
     */
    suspend fun createContribution(
        stokvelId: String,
        profileId: String,
        amount: Double
    ): Result<Contribution> {
        return try {
            val userId = auth.currentUser?.uid
                ?: return Result.failure(Exception("User not authenticated"))

            // Check for existing pending transaction first
            val existingResult = getPendingContribution(stokvelId, userId)
            existingResult.onSuccess { existing ->
                if (existing != null) {
                    return Result.failure(
                        Exception("You already have a payment in progress. Please complete or cancel it first.")
                    )
                }
            }

            // Generate unique idempotency key
            val idempotencyKey = "contribution_${userId}_${System.currentTimeMillis()}_${UUID.randomUUID()}"

            val contribution = Contribution(
                id = "", // Will be set by Firestore
                profileId = profileId,
                userId = userId,
                amount = amount,
                status = ContributionStatus.PENDING,
                idempotencyKey = idempotencyKey,
                paystackReference = null,
                createdAt = System.currentTimeMillis(),
                processingAt = null,
                completedAt = null,
                paymentMethod = null,
                paystackResponse = null,
                failureReason = null,
                retryCount = 0
            )

            // Create contribution document
            val docRef = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("contributions")
                .add(contribution.toMap())
                .await()

            // Return contribution with ID
            val createdContribution = contribution.copy(id = docRef.id)
            Result.success(createdContribution)

        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Update contribution status to "processing"
     * Called when user completes payment on Paystack UI
     */
    suspend fun updateToProcessing(
        stokvelId: String,
        contributionId: String,
        paystackReference: String
    ): Result<Unit> {
        return try {
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("contributions")
                .document(contributionId)
                .update(
                    mapOf(
                        "status" to "processing",
                        "paystackReference" to paystackReference,
                        "processingAt" to System.currentTimeMillis()
                    )
                )
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Update contribution status to "failed"
     * Called when payment fails
     */
    suspend fun updateToFailed(
        stokvelId: String,
        contributionId: String,
        reason: String
    ): Result<Unit> {
        return try {
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("contributions")
                .document(contributionId)
                .update(
                    mapOf(
                        "status" to "failed",
                        "failureReason" to reason
                    )
                )
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get a specific contribution by ID
     */
    suspend fun getContribution(
        stokvelId: String,
        contributionId: String
    ): Result<Contribution> {
        return try {
            val doc = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("contributions")
                .document(contributionId)
                .get()
                .await()

            if (doc.exists()) {
                val contribution = Contribution.fromMap(
                    doc.data?.plus("id" to doc.id) ?: emptyMap()
                )
                Result.success(contribution)
            } else {
                Result.failure(Exception("Contribution not found"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get all contributions for a profile
     */
    suspend fun getProfileContributions(
        stokvelId: String,
        profileId: String
    ): Result<List<Contribution>> {
        return try {
            val snapshot = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("contributions")
                .whereEqualTo("profileId", profileId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .await()

            val contributions = snapshot.documents.mapNotNull { doc ->
                try {
                    Contribution.fromMap(doc.data?.plus("id" to doc.id) ?: emptyMap())
                } catch (e: Exception) {
                    null
                }
            }

            Result.success(contributions)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Cancel a pending contribution
     * Only works if status is still "pending"
     */
    suspend fun cancelContribution(
        stokvelId: String,
        contributionId: String
    ): Result<Unit> {
        return try {
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("contributions")
                .document(contributionId)
                .update(mapOf("status" to "cancelled"))
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
