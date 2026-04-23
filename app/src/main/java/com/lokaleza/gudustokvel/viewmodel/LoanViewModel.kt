package com.lokaleza.gudustokvel.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.lokaleza.gudustokvel.data.model.*
import com.lokaleza.gudustokvel.data.repository.LoanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class LoanState(
    val isLoading: Boolean = false,
    val eligibility: LoanEligibility? = null,
    val userLoans: List<Loan> = emptyList(),
    val pendingLoans: List<Loan> = emptyList(),  // For admin
    val approvedLoans: List<Loan> = emptyList(), // For admin - ready to disburse
    val activeLoans: List<Loan> = emptyList(),   // For admin
    val currentLoan: Loan? = null,
    val currentRepayment: LoanRepayment? = null,
    val repaymentHistory: List<LoanRepayment> = emptyList(),
    val successMessage: String? = null,
    val error: String? = null,
    val isDisbursing: Boolean = false,
    // Overdue tracking
    val isCheckingOverdue: Boolean = false,
    val overdueLoans: List<Loan> = emptyList()
)

class LoanViewModel(
    private val repository: LoanRepository = LoanRepository()
) : ViewModel() {

    private val _loanState = MutableStateFlow(LoanState())
    val loanState: StateFlow<LoanState> = _loanState.asStateFlow()

    private val firestore = FirebaseFirestore.getInstance()
    private var loanListener: ListenerRegistration? = null
    private var repaymentListener: ListenerRegistration? = null

    /**
     * Check loan eligibility
     */
    fun checkEligibility(stokvelId: String, profileId: String, requestedAmount: Double? = null) {
        viewModelScope.launch {
            _loanState.value = _loanState.value.copy(isLoading = true, error = null)

            val result = repository.checkEligibility(stokvelId, profileId, requestedAmount)
            result.onSuccess { eligibility ->
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    eligibility = eligibility
                )
            }.onFailure { exception ->
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    error = exception.message
                )
            }
        }
    }

    /**
     * Request a new loan
     * Fixed terms: 30% interest, 1 month term, lump sum repayment
     */
    fun requestLoan(
        stokvelId: String,
        profileId: String,
        memberName: String,
        principalAmount: Double,
        termMonths: Int = 1,
        interestRate: Double = 0.30,
        interestType: InterestType = InterestType.FIXED,
        repaymentType: RepaymentType = RepaymentType.LUMP_SUM,
        // Borrower bank details for disbursement
        borrowerBankCode: String = "",
        borrowerBankName: String = "",
        borrowerAccountNumber: String = "",
        borrowerAccountName: String = ""
    ) {
        viewModelScope.launch {
            _loanState.value = _loanState.value.copy(isLoading = true, error = null)

            val result = repository.requestLoan(
                stokvelId, profileId, memberName,
                principalAmount, termMonths, interestRate,
                interestType, repaymentType,
                borrowerBankCode, borrowerBankName,
                borrowerAccountNumber, borrowerAccountName
            )

            result.onSuccess { loan ->
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    currentLoan = loan,
                    successMessage = "Loan request submitted for approval"
                )
                loadUserLoans(stokvelId)
            }.onFailure { exception ->
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    error = exception.message
                )
            }
        }
    }

    /**
     * Load user's loans
     */
    fun loadUserLoans(stokvelId: String) {
        viewModelScope.launch {
            _loanState.value = _loanState.value.copy(isLoading = true)

            val result = repository.getUserLoans(stokvelId)
            result.onSuccess { loans ->
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    userLoans = loans
                )
            }.onFailure { exception ->
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    error = exception.message
                )
            }
        }
    }

    /**
     * Load pending loans (admin)
     */
    fun loadPendingLoans(stokvelId: String) {
        viewModelScope.launch {
            val result = repository.getPendingLoans(stokvelId)
            result.onSuccess { loans ->
                _loanState.value = _loanState.value.copy(pendingLoans = loans)
            }
        }
    }

    /**
     * Load active loans (admin)
     */
    fun loadActiveLoans(stokvelId: String) {
        viewModelScope.launch {
            val result = repository.getActiveLoans(stokvelId)
            result.onSuccess { loans ->
                _loanState.value = _loanState.value.copy(activeLoans = loans)
            }
        }
    }

    /**
     * Load approved loans ready for disbursement (admin)
     */
    fun loadApprovedLoans(stokvelId: String) {
        viewModelScope.launch {
            val result = repository.getApprovedLoans(stokvelId)
            result.onSuccess { loans ->
                _loanState.value = _loanState.value.copy(approvedLoans = loans)
            }
        }
    }

    /**
     * Disburse an approved loan (admin) - calls Cloud Function
     */
    fun disburseLoan(stokvelId: String, loanId: String) {
        viewModelScope.launch {
            _loanState.value = _loanState.value.copy(isDisbursing = true, error = null)

            val result = repository.disburseLoan(stokvelId, loanId)
            result.onSuccess {
                _loanState.value = _loanState.value.copy(
                    isDisbursing = false,
                    successMessage = "Disbursement initiated successfully"
                )
                loadApprovedLoans(stokvelId)
                loadActiveLoans(stokvelId)
            }.onFailure { exception ->
                _loanState.value = _loanState.value.copy(
                    isDisbursing = false,
                    error = exception.message ?: "Disbursement failed"
                )
            }
        }
    }

    /**
     * Approve loan (admin)
     */
    fun approveLoan(
        stokvelId: String,
        loanId: String,
        approverProfileId: String,
        approverName: String
    ) {
        viewModelScope.launch {
            _loanState.value = _loanState.value.copy(isLoading = true)

            val result = repository.approveLoan(stokvelId, loanId, approverProfileId, approverName)
            result.onSuccess {
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    successMessage = "Loan approved successfully"
                )
                loadPendingLoans(stokvelId)
            }.onFailure { exception ->
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    error = exception.message
                )
            }
        }
    }

    /**
     * Reject loan (admin)
     */
    fun rejectLoan(stokvelId: String, loanId: String, reason: String) {
        viewModelScope.launch {
            _loanState.value = _loanState.value.copy(isLoading = true)

            val result = repository.rejectLoan(stokvelId, loanId, reason)
            result.onSuccess {
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    successMessage = "Loan rejected"
                )
                loadPendingLoans(stokvelId)
            }.onFailure { exception ->
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    error = exception.message
                )
            }
        }
    }

    /**
     * Load specific loan with real-time updates
     */
    fun loadLoan(stokvelId: String, loanId: String) {
        loanListener?.remove()

        loanListener = firestore.collection("stokvels")
            .document(stokvelId)
            .collection("loans")
            .document(loanId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _loanState.value = _loanState.value.copy(error = error.message)
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    val loan = Loan.fromMap(snapshot.data ?: emptyMap(), snapshot.id)
                    _loanState.value = _loanState.value.copy(currentLoan = loan)
                }
            }
    }

    // ==================== REPAYMENT (Paystack) ====================

    /**
     * Create repayment (starts Paystack flow)
     */
    fun createRepayment(stokvelId: String, loanId: String, amount: Double) {
        viewModelScope.launch {
            _loanState.value = _loanState.value.copy(isLoading = true, error = null)

            val result = repository.createRepayment(stokvelId, loanId, amount)
            result.onSuccess { repayment ->
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    currentRepayment = repayment
                )
                // Listen for repayment updates (webhook will complete it)
                listenToRepayment(stokvelId, repayment.id)
            }.onFailure { exception ->
                _loanState.value = _loanState.value.copy(
                    isLoading = false,
                    error = exception.message
                )
            }
        }
    }

    /**
     * Mark repayment as processing (after Paystack card entry)
     */
    fun markRepaymentProcessing(stokvelId: String, repaymentId: String, paystackReference: String) {
        viewModelScope.launch {
            repository.updateRepaymentToProcessing(stokvelId, repaymentId, paystackReference)
        }
    }

    /**
     * Cancel repayment
     */
    fun cancelRepayment(stokvelId: String, repaymentId: String) {
        viewModelScope.launch {
            val result = repository.cancelRepayment(stokvelId, repaymentId)
            result.onSuccess {
                _loanState.value = _loanState.value.copy(
                    currentRepayment = null,
                    successMessage = "Repayment cancelled"
                )
            }
        }
    }

    /**
     * Check for pending repayment
     */
    fun checkPendingRepayment(stokvelId: String, loanId: String) {
        viewModelScope.launch {
            val result = repository.getPendingRepayment(stokvelId, loanId)
            result.onSuccess { repayment ->
                _loanState.value = _loanState.value.copy(currentRepayment = repayment)
                if (repayment != null) {
                    listenToRepayment(stokvelId, repayment.id)
                }
            }
        }
    }

    /**
     * Load repayment history
     */
    fun loadRepaymentHistory(stokvelId: String, loanId: String) {
        viewModelScope.launch {
            val result = repository.getRepaymentHistory(stokvelId, loanId)
            result.onSuccess { history ->
                _loanState.value = _loanState.value.copy(repaymentHistory = history)
            }
        }
    }

    /**
     * Listen for repayment status updates (webhook will mark as completed)
     */
    private fun listenToRepayment(stokvelId: String, repaymentId: String) {
        repaymentListener?.remove()

        repaymentListener = firestore.collection("stokvels")
            .document(stokvelId)
            .collection("loanRepayments")
            .document(repaymentId)
            .addSnapshotListener { snapshot, error ->
                if (snapshot != null && snapshot.exists()) {
                    val repayment = LoanRepayment.fromMap(snapshot.data ?: emptyMap(), snapshot.id)

                    when (repayment.status) {
                        RepaymentStatus.COMPLETED -> {
                            _loanState.value = _loanState.value.copy(
                                currentRepayment = null,
                                successMessage = "Repayment of R${String.format("%.2f", repayment.amount)} successful!"
                            )
                            repaymentListener?.remove()
                        }
                        RepaymentStatus.FAILED -> {
                            _loanState.value = _loanState.value.copy(
                                currentRepayment = null,
                                error = "Repayment failed"
                            )
                            repaymentListener?.remove()
                        }
                        else -> {
                            _loanState.value = _loanState.value.copy(currentRepayment = repayment)
                        }
                    }
                }
            }
    }

    fun clearMessages() {
        _loanState.value = _loanState.value.copy(successMessage = null, error = null)
    }

    // ==================== OVERDUE INTEREST HANDLING ====================

    /**
     * Check if a loan is overdue
     */
    fun isLoanOverdue(loan: Loan): Boolean = repository.isLoanOverdue(loan)

    /**
     * Get days until due date (negative if overdue)
     */
    fun getDaysUntilDue(loan: Loan): Int? = repository.getDaysUntilDue(loan)

    /**
     * Format due date for display
     */
    fun formatDueDate(loan: Loan): String? = repository.formatDueDate(loan)

    /**
     * Get loan status message for UI
     */
    fun getLoanStatusMessage(loan: Loan): String = repository.getLoanStatusMessage(loan)

    /**
     * Check and apply overdue interest if needed
     */
    fun checkAndApplyOverdueInterest(stokvelId: String, loanId: String) {
        viewModelScope.launch {
            _loanState.value = _loanState.value.copy(isCheckingOverdue = true)

            val result = repository.checkAndApplyOverdueInterest(stokvelId, loanId)
            result.onSuccess { loan ->
                _loanState.value = _loanState.value.copy(
                    isCheckingOverdue = false,
                    currentLoan = loan
                )
                // Notify if interest was applied
                if (loan.missedPayments > (_loanState.value.currentLoan?.missedPayments ?: 0)) {
                    _loanState.value = _loanState.value.copy(
                        error = "Overdue interest of 30% has been applied to your remaining balance"
                    )
                }
            }.onFailure { exception ->
                _loanState.value = _loanState.value.copy(
                    isCheckingOverdue = false,
                    error = exception.message
                )
            }
        }
    }

    /**
     * Find overdue loans in user's loans
     */
    fun getOverdueLoans(): List<Loan> {
        return _loanState.value.userLoans.filter { repository.isLoanOverdue(it) }
    }

    /**
     * Get minimum loan amount
     */
    fun getMinimumLoanAmount(): Double = LoanRepository.MINIMUM_LOAN_AMOUNT

    /**
     * Get loan term in days
     */
    fun getLoanTermDays(): Int = LoanRepository.LOAN_TERM_DAYS

    /**
     * Get interest rate
     */
    fun getInterestRate(): Double = LoanRepository.INTEREST_RATE

    override fun onCleared() {
        super.onCleared()
        loanListener?.remove()
        repaymentListener?.remove()
    }
}
