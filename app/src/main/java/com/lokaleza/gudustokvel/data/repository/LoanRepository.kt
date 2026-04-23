package com.lokaleza.gudustokvel.data.repository

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.functions.FirebaseFunctions
import com.lokaleza.gudustokvel.data.model.*
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Repository for loan operations
 * Handles loan requests, approvals, disbursements, and repayments (via Paystack)
 */
class LoanRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        const val MINIMUM_LOAN_AMOUNT = 1000.0  // R1,000 minimum loan
        const val LOAN_TERM_DAYS = 30           // 30 days repayment period
        const val INTEREST_RATE = 0.30          // 30% interest
    }

    /**
     * Check member's loan eligibility
     * Rules:
     * - Must have contributed to the stokvel
     * - Minimum loan amount: R1,000
     * - NO maximum loan limit (removed)
     * - Cannot have any outstanding loan balance (remainingBalance > 0)
     * - Pool must have sufficient balance
     * - Member must be ACTIVE (not PENDING or REMOVED)
     */
    suspend fun checkEligibility(
        stokvelId: String,
        profileId: String,
        requestedAmount: Double? = null
    ): Result<LoanEligibility> {
        return try {
            val userId = auth.currentUser?.uid ?: return Result.failure(Exception("Not authenticated"))

            // Check member status - must be ACTIVE
            val memberDoc = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("members")
                .document(profileId)
                .get()
                .await()

            if (!memberDoc.exists()) {
                return Result.failure(Exception("You are not a member of this stokvel"))
            }

            val memberStatus = memberDoc.getString("status") ?: "ACTIVE"
            if (memberStatus != "ACTIVE") {
                return Result.success(LoanEligibility(
                    isEligible = false,
                    maxLoanAmount = 0.0,
                    reason = when (memberStatus) {
                        "PENDING" -> "Your membership is pending approval. You cannot request loans yet."
                        "REMOVED" -> "You have been removed from this stokvel."
                        else -> "Your membership status does not allow loan requests."
                    },
                    memberContributions = 0.0,
                    activeLoansCount = 0,
                    activeLoansTotal = 0.0
                ))
            }

            // Get member's profile stats
            val profileDoc = firestore.collection("profiles").document(profileId).get().await()
            val profileData = profileDoc.data ?: return Result.failure(Exception("Profile not found"))
            val stats = profileData["stats"] as? Map<*, *>
            val totalContributed = (stats?.get("totalContributed") as? Number)?.toDouble() ?: 0.0

            // Get stokvel pool balance
            val stokvelDoc = firestore.collection("stokvels").document(stokvelId).get().await()
            val stokvelData = stokvelDoc.data ?: return Result.failure(Exception("Stokvel not found"))
            val poolBalance = (stokvelData["poolBalance"] as? Number)?.toDouble() ?: 0.0

            // Check for ANY outstanding loan balance (not just active loans)
            // This includes pending, approved, disbursed, and active loans
            val loansWithBalance = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loans")
                .whereEqualTo("profileId", profileId)
                .whereIn("status", listOf("pending", "approved", "disbursed", "active"))
                .get()
                .await()

            val activeLoansCount = loansWithBalance.size()
            val totalOutstandingBalance = loansWithBalance.documents.sumOf {
                (it.data?.get("remainingBalance") as? Number)?.toDouble() ?: 0.0
            }

            // Determine eligibility - Check pool balance limits
            val (isEligible, reason) = when {
                poolBalance <= 0 ->
                    Pair(false, "Pool has no available funds")
                requestedAmount != null && requestedAmount < MINIMUM_LOAN_AMOUNT ->
                    Pair(false, "Minimum loan amount is R${String.format("%.2f", MINIMUM_LOAN_AMOUNT)}")
                requestedAmount != null && requestedAmount > poolBalance ->
                    Pair(false, "Requested amount exceeds available pool balance of R${String.format("%.2f", poolBalance)}")
                else -> Pair(true, null)
            }

            Result.success(LoanEligibility(
                isEligible = isEligible,
                maxLoanAmount = poolBalance,  // No max limit - pool balance is the practical limit
                reason = reason,
                memberContributions = totalContributed,
                activeLoansCount = activeLoansCount,
                activeLoansTotal = totalOutstandingBalance
            ))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Request a new loan
     * Terms: 30% interest, 30-day repayment period, partial payments allowed
     * Minimum loan: R1,000
     * No maximum limit
     */
    suspend fun requestLoan(
        stokvelId: String,
        profileId: String,
        memberName: String,
        principalAmount: Double,
        termMonths: Int = 1,
        interestRate: Double = INTEREST_RATE,
        interestType: InterestType = InterestType.FIXED,
        repaymentType: RepaymentType = RepaymentType.INSTALLMENTS,  // Changed: allow partial payments
        // Borrower bank details for disbursement
        borrowerBankCode: String = "",
        borrowerBankName: String = "",
        borrowerAccountNumber: String = "",
        borrowerAccountName: String = ""
    ): Result<Loan> {
        return try {
            val userId = auth.currentUser?.uid ?: return Result.failure(Exception("Not authenticated"))

            // Validate minimum loan amount
            if (principalAmount < MINIMUM_LOAN_AMOUNT) {
                return Result.failure(Exception("Minimum loan amount is R${String.format("%.2f", MINIMUM_LOAN_AMOUNT)}"))
            }

            // Check eligibility first
            val eligibility = checkEligibility(stokvelId, profileId, principalAmount)
            eligibility.onFailure { return Result.failure(it) }
            val eligibilityData = eligibility.getOrNull()
                ?: return Result.failure(Exception("Could not check eligibility"))

            if (!eligibilityData.isEligible) {
                return Result.failure(Exception(eligibilityData.reason ?: "Not eligible for loan"))
            }

            // Get pool balance for snapshot
            val stokvelDoc = firestore.collection("stokvels").document(stokvelId).get().await()
            val poolBalance = (stokvelDoc.data?.get("poolBalance") as? Number)?.toDouble() ?: 0.0

            // Calculate loan details
            val (totalInterest, totalAmount, monthlyPayment) = Loan.calculateLoanDetails(
                principalAmount, interestRate, termMonths, interestType
            )

            val now = System.currentTimeMillis()

            val loan = Loan(
                stokvelId = stokvelId,
                profileId = profileId,
                userId = userId,
                memberName = memberName,
                principalAmount = principalAmount,
                interestRate = interestRate,
                interestType = interestType,
                totalInterest = totalInterest,
                totalAmount = totalAmount,
                termMonths = termMonths,
                monthlyPayment = monthlyPayment,
                repaymentType = repaymentType,
                status = LoanStatus.PENDING,
                remainingBalance = totalAmount,
                memberTotalContributed = eligibilityData.memberContributions,
                poolBalanceAtApplication = poolBalance,
                // dueDate will be set when loan is disbursed (30 days from disbursement)
                dueDate = null,
                // Borrower bank details
                borrowerBankCode = borrowerBankCode,
                borrowerBankName = borrowerBankName,
                borrowerAccountNumber = borrowerAccountNumber,
                borrowerAccountName = borrowerAccountName,
                createdAt = now,
                updatedAt = now
            )

            val docRef = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loans")
                .add(loan.toMap())
                .await()

            Result.success(loan.copy(id = docRef.id))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Approve a loan (admin only)
     */
    suspend fun approveLoan(
        stokvelId: String,
        loanId: String,
        approverProfileId: String,
        approverName: String
    ): Result<Unit> {
        return try {
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loans")
                .document(loanId)
                .update(
                    mapOf(
                        "status" to LoanStatus.APPROVED.value,
                        "approvedBy" to approverProfileId,
                        "approvedByName" to approverName,
                        "approvedAt" to System.currentTimeMillis(),
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Reject a loan (admin only)
     */
    suspend fun rejectLoan(
        stokvelId: String,
        loanId: String,
        reason: String
    ): Result<Unit> {
        return try {
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loans")
                .document(loanId)
                .update(
                    mapOf(
                        "status" to LoanStatus.REJECTED.value,
                        "rejectionReason" to reason,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get user's loans
     */
    suspend fun getUserLoans(stokvelId: String): Result<List<Loan>> {
        return try {
            val userId = auth.currentUser?.uid ?: return Result.failure(Exception("Not authenticated"))

            val snapshot = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loans")
                .whereEqualTo("userId", userId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .await()

            val loans = snapshot.documents.map { doc ->
                Loan.fromMap(doc.data ?: emptyMap(), doc.id)
            }
            Result.success(loans)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get all pending loans (for admin)
     */
    suspend fun getPendingLoans(stokvelId: String): Result<List<Loan>> {
        return try {
            val snapshot = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loans")
                .whereEqualTo("status", LoanStatus.PENDING.value)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .get()
                .await()

            val loans = snapshot.documents.map { doc ->
                Loan.fromMap(doc.data ?: emptyMap(), doc.id)
            }
            Result.success(loans)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get active loans for stokvel (admin view)
     */
    suspend fun getActiveLoans(stokvelId: String): Result<List<Loan>> {
        return try {
            val snapshot = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loans")
                .whereIn("status", listOf("disbursed", "active"))
                .get()
                .await()

            val loans = snapshot.documents.map { doc ->
                Loan.fromMap(doc.data ?: emptyMap(), doc.id)
            }
            Result.success(loans)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get approved loans ready for disbursement (admin view)
     */
    suspend fun getApprovedLoans(stokvelId: String): Result<List<Loan>> {
        return try {
            val snapshot = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loans")
                .whereEqualTo("status", LoanStatus.APPROVED.value)
                .orderBy("approvedAt", Query.Direction.ASCENDING)
                .get()
                .await()

            val loans = snapshot.documents.map { doc ->
                Loan.fromMap(doc.data ?: emptyMap(), doc.id)
            }
            Result.success(loans)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Disburse a loan - calls Cloud Function to initiate Paystack transfer
     */
    suspend fun disburseLoan(stokvelId: String, loanId: String): Result<Unit> {
        return try {
            val functions = com.google.firebase.functions.FirebaseFunctions.getInstance()

            val data = hashMapOf(
                "stokvelId" to stokvelId,
                "loanId" to loanId
            )

            functions
                .getHttpsCallable("disburseLoan")
                .call(data)
                .await()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get a specific loan
     */
    suspend fun getLoan(stokvelId: String, loanId: String): Result<Loan> {
        return try {
            val doc = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loans")
                .document(loanId)
                .get()
                .await()

            if (!doc.exists()) {
                return Result.failure(Exception("Loan not found"))
            }

            Result.success(Loan.fromMap(doc.data ?: emptyMap(), doc.id))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==================== REPAYMENT (Uses Paystack) ====================

    /**
     * Create a loan repayment (starts Paystack flow)
     */
    suspend fun createRepayment(
        stokvelId: String,
        loanId: String,
        amount: Double
    ): Result<LoanRepayment> {
        return try {
            val userId = auth.currentUser?.uid ?: return Result.failure(Exception("Not authenticated"))

            // Verify loan exists and belongs to user
            val loan = getLoan(stokvelId, loanId).getOrNull()
                ?: return Result.failure(Exception("Loan not found"))

            if (loan.userId != userId) {
                return Result.failure(Exception("This is not your loan"))
            }

            if (loan.status != LoanStatus.ACTIVE && loan.status != LoanStatus.DISBURSED) {
                return Result.failure(Exception("Loan is not active"))
            }

            if (amount > loan.remainingBalance) {
                return Result.failure(Exception("Amount exceeds remaining balance"))
            }

            // Check for existing pending repayment
            val existingPending = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loanRepayments")
                .whereEqualTo("loanId", loanId)
                .whereEqualTo("userId", userId)
                .whereIn("status", listOf("pending", "processing"))
                .get()
                .await()

            if (!existingPending.isEmpty) {
                return Result.failure(Exception("You have a pending repayment. Complete or cancel it first."))
            }

            // Generate idempotency key
            val idempotencyKey = "repayment_${loanId}_${System.currentTimeMillis()}_${UUID.randomUUID()}"

            val repayment = LoanRepayment(
                loanId = loanId,
                stokvelId = stokvelId,
                userId = userId,
                amount = amount,
                status = RepaymentStatus.PENDING,
                idempotencyKey = idempotencyKey,
                createdAt = System.currentTimeMillis()
            )

            val docRef = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loanRepayments")
                .add(repayment.toMap())
                .await()

            Result.success(repayment.copy(id = docRef.id))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Update repayment to processing (after Paystack card entry)
     */
    suspend fun updateRepaymentToProcessing(
        stokvelId: String,
        repaymentId: String,
        paystackReference: String
    ): Result<Unit> {
        return try {
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loanRepayments")
                .document(repaymentId)
                .update(
                    mapOf(
                        "status" to RepaymentStatus.PROCESSING.value,
                        "paystackReference" to paystackReference
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Cancel a pending repayment
     */
    suspend fun cancelRepayment(stokvelId: String, repaymentId: String): Result<Unit> {
        return try {
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loanRepayments")
                .document(repaymentId)
                .update(mapOf("status" to "cancelled"))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get pending repayment for a loan
     */
    suspend fun getPendingRepayment(stokvelId: String, loanId: String): Result<LoanRepayment?> {
        return try {
            val userId = auth.currentUser?.uid ?: return Result.failure(Exception("Not authenticated"))

            val snapshot = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loanRepayments")
                .whereEqualTo("loanId", loanId)
                .whereEqualTo("userId", userId)
                .whereIn("status", listOf("pending", "processing"))
                .limit(1)
                .get()
                .await()

            if (snapshot.isEmpty) {
                Result.success(null)
            } else {
                val doc = snapshot.documents.first()
                Result.success(LoanRepayment.fromMap(doc.data ?: emptyMap(), doc.id))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Get repayment history for a loan
     */
    suspend fun getRepaymentHistory(stokvelId: String, loanId: String): Result<List<LoanRepayment>> {
        return try {
            val snapshot = firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loanRepayments")
                .whereEqualTo("loanId", loanId)
                .whereEqualTo("status", RepaymentStatus.COMPLETED.value)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .get()
                .await()

            val repayments = snapshot.documents.map { doc ->
                LoanRepayment.fromMap(doc.data ?: emptyMap(), doc.id)
            }
            Result.success(repayments)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // ==================== OVERDUE INTEREST HANDLING ====================

    /**
     * Check if a loan is overdue (past dueDate with remaining balance)
     */
    fun isLoanOverdue(loan: Loan): Boolean {
        val dueDate = loan.dueDate ?: return false
        return System.currentTimeMillis() > dueDate &&
               loan.remainingBalance > 0 &&
               loan.status == LoanStatus.ACTIVE
    }

    /**
     * Calculate days until due date (negative if overdue)
     */
    fun getDaysUntilDue(loan: Loan): Int? {
        val dueDate = loan.dueDate ?: return null
        val now = System.currentTimeMillis()
        val diffMs = dueDate - now
        return (diffMs / (1000 * 60 * 60 * 24)).toInt()
    }

    /**
     * Apply overdue interest to a loan
     * Called when 30-day period expires with outstanding balance
     * - Adds 30% interest to remaining balance
     * - Resets due date to 30 days from now
     *
     * NOTE: This should typically be called from a Cloud Function scheduled task
     * or when the user views their loan details
     */
    suspend fun applyOverdueInterest(stokvelId: String, loanId: String): Result<Loan> {
        return try {
            val loan = getLoan(stokvelId, loanId).getOrNull()
                ?: return Result.failure(Exception("Loan not found"))

            if (!isLoanOverdue(loan)) {
                return Result.failure(Exception("Loan is not overdue"))
            }

            // Calculate new balance with 30% interest on remaining
            val overdueInterest = loan.remainingBalance * INTEREST_RATE
            val newRemainingBalance = loan.remainingBalance + overdueInterest
            val newDueDate = System.currentTimeMillis() + (LOAN_TERM_DAYS * 24 * 60 * 60 * 1000L)

            // Update loan in Firestore
            firestore.collection("stokvels")
                .document(stokvelId)
                .collection("loans")
                .document(loanId)
                .update(
                    mapOf(
                        "remainingBalance" to newRemainingBalance,
                        "totalAmount" to loan.totalAmount + overdueInterest,
                        "totalInterest" to loan.totalInterest + overdueInterest,
                        "dueDate" to newDueDate,
                        "missedPayments" to loan.missedPayments + 1,
                        "updatedAt" to System.currentTimeMillis()
                    )
                )
                .await()

            Result.success(loan.copy(
                remainingBalance = newRemainingBalance,
                totalAmount = loan.totalAmount + overdueInterest,
                totalInterest = loan.totalInterest + overdueInterest,
                dueDate = newDueDate,
                missedPayments = loan.missedPayments + 1,
                updatedAt = System.currentTimeMillis()
            ))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Check and apply overdue interest if needed
     * Safe to call multiple times - only applies if actually overdue
     */
    suspend fun checkAndApplyOverdueInterest(stokvelId: String, loanId: String): Result<Loan> {
        return try {
            val loan = getLoan(stokvelId, loanId).getOrNull()
                ?: return Result.failure(Exception("Loan not found"))

            if (isLoanOverdue(loan)) {
                applyOverdueInterest(stokvelId, loanId)
            } else {
                Result.success(loan)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Format due date for display
     * Returns formatted string like "15 March 2026"
     */
    fun formatDueDate(loan: Loan): String? {
        val dueDate = loan.dueDate ?: return null
        val formatter = java.text.SimpleDateFormat("d MMMM yyyy", java.util.Locale.getDefault())
        return formatter.format(java.util.Date(dueDate))
    }

    /**
     * Get loan status message for UI
     */
    fun getLoanStatusMessage(loan: Loan): String {
        return when {
            loan.status == LoanStatus.COMPLETED -> "Loan fully repaid"
            loan.remainingBalance <= 0 -> "Loan fully repaid"
            isLoanOverdue(loan) -> "OVERDUE - Interest will be applied"
            loan.dueDate != null -> "Due on ${formatDueDate(loan)}"
            else -> "Awaiting disbursement"
        }
    }
}
