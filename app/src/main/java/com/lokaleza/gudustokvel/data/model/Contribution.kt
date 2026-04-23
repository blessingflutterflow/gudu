package com.lokaleza.gudustokvel.data.model

/**
 * Contribution represents a monetary contribution to the stokvel pool
 *
 * Status flow:
 * - pending: Transaction created, waiting for payment initiation
 * - processing: Payment sent to Paystack, waiting for confirmation
 * - verifying: Webhook received, verifying payment details
 * - completed: Payment confirmed, pool balance updated
 * - failed: Payment rejected or timed out
 * - cancelled: User cancelled before payment
 */
data class Contribution(
    val id: String = "",
    val profileId: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val status: ContributionStatus = ContributionStatus.PENDING,

    // Idempotency - prevents duplicate payments
    val idempotencyKey: String = "",
    val paystackReference: String? = null,

    // Timestamps
    val createdAt: Long = System.currentTimeMillis(),
    val processingAt: Long? = null,
    val completedAt: Long? = null,

    // Payment details
    val paymentMethod: String? = null, // "card", "bank_transfer", etc.
    val paystackResponse: Map<String, Any>? = null,

    // Error handling
    val failureReason: String? = null,
    val retryCount: Int = 0
) {
    companion object {
        fun fromMap(map: Map<String, Any?>): Contribution {
            return Contribution(
                id = map["id"] as? String ?: "",
                profileId = map["profileId"] as? String ?: "",
                userId = map["userId"] as? String ?: "",
                amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
                status = ContributionStatus.fromString(map["status"] as? String ?: "pending"),
                idempotencyKey = map["idempotencyKey"] as? String ?: "",
                paystackReference = map["paystackReference"] as? String,
                createdAt = (map["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                processingAt = (map["processingAt"] as? Number)?.toLong(),
                completedAt = (map["completedAt"] as? Number)?.toLong(),
                paymentMethod = map["paymentMethod"] as? String,
                paystackResponse = map["paystackResponse"] as? Map<String, Any>,
                failureReason = map["failureReason"] as? String,
                retryCount = (map["retryCount"] as? Number)?.toInt() ?: 0
            )
        }
    }

    fun toMap(): Map<String, Any?> {
        return mapOf(
            "id" to id,
            "profileId" to profileId,
            "userId" to userId,
            "amount" to amount,
            "status" to status.value,
            "idempotencyKey" to idempotencyKey,
            "paystackReference" to paystackReference,
            "createdAt" to createdAt,
            "processingAt" to processingAt,
            "completedAt" to completedAt,
            "paymentMethod" to paymentMethod,
            "paystackResponse" to paystackResponse,
            "failureReason" to failureReason,
            "retryCount" to retryCount
        )
    }

    /**
     * Check if this contribution can be retried
     */
    fun canRetry(): Boolean {
        return status == ContributionStatus.FAILED && retryCount < 3
    }

    /**
     * Check if this contribution is in progress
     */
    fun isInProgress(): Boolean {
        return status == ContributionStatus.PENDING ||
                status == ContributionStatus.PROCESSING ||
                status == ContributionStatus.VERIFYING
    }
}

enum class ContributionStatus(val value: String) {
    PENDING("pending"),
    PROCESSING("processing"),
    VERIFYING("verifying"),
    COMPLETED("completed"),
    FAILED("failed"),
    CANCELLED("cancelled");

    companion object {
        fun fromString(value: String): ContributionStatus {
            return values().find { it.value == value.lowercase() } ?: PENDING
        }
    }
}
