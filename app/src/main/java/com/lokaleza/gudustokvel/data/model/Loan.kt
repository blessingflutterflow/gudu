package com.lokaleza.gudustokvel.data.model

/**
 * Loan data model for stokvel lending system
 * Repayments use Paystack (same as contributions)
 */
data class Loan(
    val id: String = "",
    val stokvelId: String = "",
    val profileId: String = "",
    val userId: String = "",
    val memberName: String = "",

    // Loan Details
    val principalAmount: Double = 0.0,
    val interestRate: Double = 0.30,          // 30% fixed interest
    val interestType: InterestType = InterestType.FIXED,
    val totalInterest: Double = 0.0,
    val totalAmount: Double = 0.0,           // Principal + Interest

    // Repayment Terms
    val termMonths: Int = 1,
    val monthlyPayment: Double = 0.0,
    val repaymentType: RepaymentType = RepaymentType.INSTALLMENTS,

    // Status & Workflow
    val status: LoanStatus = LoanStatus.PENDING,
    val approvedBy: String? = null,
    val approvedByName: String? = null,
    val rejectionReason: String? = null,

    // Tracking
    val amountDisbursed: Double = 0.0,
    val amountRepaid: Double = 0.0,
    val remainingBalance: Double = 0.0,
    val nextPaymentDue: Long? = null,
    val missedPayments: Int = 0,

    // Timestamps
    val createdAt: Long = System.currentTimeMillis(),
    val approvedAt: Long? = null,
    val disbursedAt: Long? = null,
    val completedAt: Long? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val dueDate: Long? = null,  // Exact due date (30 days from approval/disbursement)

    // Eligibility snapshot
    val memberTotalContributed: Double = 0.0,
    val poolBalanceAtApplication: Double = 0.0,
    val eligibilityMultiplier: Double = 2.0,

    // Borrower Bank Details (for disbursement)
    val borrowerBankCode: String = "",
    val borrowerBankName: String = "",
    val borrowerAccountNumber: String = "",
    val borrowerAccountName: String = "",  // Verified name from Paystack

    // Paystack Transfer Details (set during disbursement)
    val recipientCode: String? = null,     // Paystack transfer recipient code
    val transferReference: String? = null,  // Paystack transfer reference
    val transferStatus: String? = null      // pending, success, failed, reversed
) {
    fun calculateRemainingBalance(): Double = (totalAmount - amountRepaid).coerceAtLeast(0.0)

    fun repaymentProgress(): Float {
        return if (totalAmount > 0) ((amountRepaid / totalAmount) * 100).toFloat().coerceIn(0f, 100f) else 0f
    }

    fun isFullyRepaid(): Boolean = amountRepaid >= totalAmount

    fun isOverdue(): Boolean = nextPaymentDue != null && System.currentTimeMillis() > nextPaymentDue && status == LoanStatus.ACTIVE

    fun toMap(): Map<String, Any?> = mapOf(
        "stokvelId" to stokvelId, "profileId" to profileId, "userId" to userId,
        "memberName" to memberName, "principalAmount" to principalAmount,
        "interestRate" to interestRate, "interestType" to interestType.value,
        "totalInterest" to totalInterest, "totalAmount" to totalAmount,
        "termMonths" to termMonths, "monthlyPayment" to monthlyPayment,
        "repaymentType" to repaymentType.value, "status" to status.value,
        "approvedBy" to approvedBy, "approvedByName" to approvedByName,
        "rejectionReason" to rejectionReason, "amountDisbursed" to amountDisbursed,
        "amountRepaid" to amountRepaid, "remainingBalance" to remainingBalance,
        "nextPaymentDue" to nextPaymentDue, "missedPayments" to missedPayments,
        "createdAt" to createdAt, "approvedAt" to approvedAt,
        "disbursedAt" to disbursedAt, "completedAt" to completedAt,
        "updatedAt" to updatedAt, "dueDate" to dueDate,
        "memberTotalContributed" to memberTotalContributed,
        "poolBalanceAtApplication" to poolBalanceAtApplication,
        "eligibilityMultiplier" to eligibilityMultiplier,
        // Borrower bank details
        "borrowerBankCode" to borrowerBankCode,
        "borrowerBankName" to borrowerBankName,
        "borrowerAccountNumber" to borrowerAccountNumber,
        "borrowerAccountName" to borrowerAccountName,
        // Transfer details
        "recipientCode" to recipientCode,
        "transferReference" to transferReference,
        "transferStatus" to transferStatus
    )

    companion object {
        // Helper to parse timestamps (handles both Number and Firestore Timestamp)
        private fun parseTimestamp(value: Any?): Long? {
            return when (value) {
                is Number -> value.toLong()
                is com.google.firebase.Timestamp -> value.toDate().time
                else -> null
            }
        }

        fun fromMap(map: Map<String, Any?>, id: String = ""): Loan = Loan(
            id = id,
            stokvelId = map["stokvelId"] as? String ?: "",
            profileId = map["profileId"] as? String ?: "",
            userId = map["userId"] as? String ?: "",
            memberName = map["memberName"] as? String ?: "",
            principalAmount = (map["principalAmount"] as? Number)?.toDouble() ?: 0.0,
            interestRate = (map["interestRate"] as? Number)?.toDouble() ?: 0.0,
            interestType = InterestType.fromValue(map["interestType"] as? String ?: "fixed"),
            totalInterest = (map["totalInterest"] as? Number)?.toDouble() ?: 0.0,
            totalAmount = (map["totalAmount"] as? Number)?.toDouble() ?: 0.0,
            termMonths = (map["termMonths"] as? Number)?.toInt() ?: 1,
            monthlyPayment = (map["monthlyPayment"] as? Number)?.toDouble() ?: 0.0,
            repaymentType = RepaymentType.fromValue(map["repaymentType"] as? String ?: "installments"),
            status = LoanStatus.fromValue(map["status"] as? String ?: "pending"),
            approvedBy = map["approvedBy"] as? String,
            approvedByName = map["approvedByName"] as? String,
            rejectionReason = map["rejectionReason"] as? String,
            amountDisbursed = (map["amountDisbursed"] as? Number)?.toDouble() ?: 0.0,
            amountRepaid = (map["amountRepaid"] as? Number)?.toDouble() ?: 0.0,
            remainingBalance = (map["remainingBalance"] as? Number)?.toDouble() ?: 0.0,
            nextPaymentDue = parseTimestamp(map["nextPaymentDue"]),
            missedPayments = (map["missedPayments"] as? Number)?.toInt() ?: 0,
            createdAt = parseTimestamp(map["createdAt"]) ?: System.currentTimeMillis(),
            approvedAt = parseTimestamp(map["approvedAt"]),
            disbursedAt = parseTimestamp(map["disbursedAt"]),
            completedAt = parseTimestamp(map["completedAt"]),
            updatedAt = parseTimestamp(map["updatedAt"]) ?: System.currentTimeMillis(),
            dueDate = parseTimestamp(map["dueDate"]),
            memberTotalContributed = (map["memberTotalContributed"] as? Number)?.toDouble() ?: 0.0,
            poolBalanceAtApplication = (map["poolBalanceAtApplication"] as? Number)?.toDouble() ?: 0.0,
            eligibilityMultiplier = (map["eligibilityMultiplier"] as? Number)?.toDouble() ?: 2.0,
            // Borrower bank details
            borrowerBankCode = map["borrowerBankCode"] as? String ?: "",
            borrowerBankName = map["borrowerBankName"] as? String ?: "",
            borrowerAccountNumber = map["borrowerAccountNumber"] as? String ?: "",
            borrowerAccountName = map["borrowerAccountName"] as? String ?: "",
            // Transfer details
            recipientCode = map["recipientCode"] as? String,
            transferReference = map["transferReference"] as? String,
            transferStatus = map["transferStatus"] as? String
        )

        fun calculateLoanDetails(
            principal: Double, interestRate: Double, termMonths: Int, interestType: InterestType
        ): Triple<Double, Double, Double> {
            val totalInterest = when (interestType) {
                InterestType.FIXED -> principal * interestRate
                InterestType.REDUCING_BALANCE -> {
                    val monthlyRate = interestRate / 12
                    val factor = Math.pow(1 + monthlyRate, termMonths.toDouble())
                    val payment = principal * (monthlyRate * factor) / (factor - 1)
                    (payment * termMonths) - principal
                }
            }
            val totalAmount = principal + totalInterest
            val monthlyPayment = totalAmount / termMonths
            return Triple(totalInterest, totalAmount, monthlyPayment)
        }
    }
}

enum class LoanStatus(val value: String) {
    PENDING("pending"), APPROVED("approved"), REJECTED("rejected"),
    DISBURSED("disbursed"), ACTIVE("active"), COMPLETED("completed"), DEFAULTED("defaulted");
    companion object { fun fromValue(value: String) = entries.find { it.value == value } ?: PENDING }
}

enum class InterestType(val value: String) {
    FIXED("fixed"), REDUCING_BALANCE("reducing_balance");
    companion object { fun fromValue(value: String) = entries.find { it.value == value } ?: FIXED }
}

enum class RepaymentType(val value: String) {
    LUMP_SUM("lump_sum"), INSTALLMENTS("installments");
    companion object { fun fromValue(value: String) = entries.find { it.value == value } ?: INSTALLMENTS }
}

/**
 * Loan repayment - uses Paystack like contributions
 */
data class LoanRepayment(
    val id: String = "",
    val loanId: String = "",
    val stokvelId: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val status: RepaymentStatus = RepaymentStatus.PENDING,
    val idempotencyKey: String = "",
    val paystackReference: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val completedAt: Long? = null
) {
    fun toMap(): Map<String, Any?> = mapOf(
        "loanId" to loanId, "stokvelId" to stokvelId, "userId" to userId,
        "amount" to amount, "status" to status.value,
        "idempotencyKey" to idempotencyKey, "paystackReference" to paystackReference,
        "createdAt" to createdAt, "completedAt" to completedAt
    )

    companion object {
        fun fromMap(map: Map<String, Any?>, id: String = "") = LoanRepayment(
            id = id,
            loanId = map["loanId"] as? String ?: "",
            stokvelId = map["stokvelId"] as? String ?: "",
            userId = map["userId"] as? String ?: "",
            amount = (map["amount"] as? Number)?.toDouble() ?: 0.0,
            status = RepaymentStatus.fromValue(map["status"] as? String ?: "pending"),
            idempotencyKey = map["idempotencyKey"] as? String ?: "",
            paystackReference = map["paystackReference"] as? String,
            createdAt = (map["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
            completedAt = (map["completedAt"] as? Number)?.toLong()
        )
    }
}

enum class RepaymentStatus(val value: String) {
    PENDING("pending"), PROCESSING("processing"), COMPLETED("completed"), FAILED("failed");
    companion object { fun fromValue(value: String) = entries.find { it.value == value } ?: PENDING }
}

data class LoanEligibility(
    val isEligible: Boolean,
    val maxLoanAmount: Double,
    val reason: String?,
    val memberContributions: Double,
    val activeLoansCount: Int,
    val activeLoansTotal: Double
)
