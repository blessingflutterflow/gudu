package com.lokaleza.gudustokvel.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.lokaleza.gudustokvel.data.model.Contribution
import com.lokaleza.gudustokvel.data.model.ContributionStatus
import com.lokaleza.gudustokvel.data.repository.ContributionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ContributionState(
    val isLoading: Boolean = false,
    val currentContribution: Contribution? = null,
    val hasPendingTransaction: Boolean = false,
    val paymentInProgress: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null
)

class ContributionViewModel(
    private val repository: ContributionRepository = ContributionRepository()
) : ViewModel() {

    private val _contributionState = MutableStateFlow(ContributionState())
    val contributionState: StateFlow<ContributionState> = _contributionState.asStateFlow()

    private val firestore = FirebaseFirestore.getInstance()
    private var contributionListener: ListenerRegistration? = null

    /**
     * Check if user has any pending contributions
     * This prevents duplicate payments
     */
    fun checkForPendingContributions(stokvelId: String, userId: String) {
        viewModelScope.launch {
            _contributionState.value = _contributionState.value.copy(isLoading = true)

            val result = repository.getPendingContribution(stokvelId, userId)
            result.onSuccess { pendingContribution ->
                _contributionState.value = _contributionState.value.copy(
                    isLoading = false,
                    currentContribution = pendingContribution,
                    hasPendingTransaction = pendingContribution != null,
                    error = null
                )

                // If there's a pending contribution, listen for updates
                if (pendingContribution != null) {
                    listenToContribution(stokvelId, pendingContribution.id)
                }
            }.onFailure { exception ->
                _contributionState.value = _contributionState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to check for pending contributions"
                )
            }
        }
    }

    /**
     * Create a new contribution transaction
     * Returns the contribution with idempotency key for Paystack
     */
    fun createContribution(
        stokvelId: String,
        profileId: String,
        amount: Double
    ) {
        viewModelScope.launch {
            _contributionState.value = _contributionState.value.copy(isLoading = true, error = null)

            val result = repository.createContribution(stokvelId, profileId, amount)
            result.onSuccess { contribution ->
                _contributionState.value = _contributionState.value.copy(
                    isLoading = false,
                    currentContribution = contribution,
                    hasPendingTransaction = true,
                    error = null
                )

                // Listen for real-time updates on this contribution
                listenToContribution(stokvelId, contribution.id)
            }.onFailure { exception ->
                _contributionState.value = _contributionState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to create contribution"
                )
            }
        }
    }

    /**
     * Update contribution to "processing" status
     * Called after user completes payment on Paystack
     */
    fun markAsProcessing(
        stokvelId: String,
        contributionId: String,
        paystackReference: String
    ) {
        viewModelScope.launch {
            _contributionState.value = _contributionState.value.copy(paymentInProgress = true)

            val result = repository.updateToProcessing(stokvelId, contributionId, paystackReference)
            result.onFailure { exception ->
                _contributionState.value = _contributionState.value.copy(
                    paymentInProgress = false,
                    error = exception.message ?: "Failed to update contribution status"
                )
            }
        }
    }

    /**
     * Mark contribution as failed
     */
    fun markAsFailed(
        stokvelId: String,
        contributionId: String,
        reason: String
    ) {
        viewModelScope.launch {
            _contributionState.value = _contributionState.value.copy(paymentInProgress = false)

            val result = repository.updateToFailed(stokvelId, contributionId, reason)
            result.onSuccess {
                _contributionState.value = _contributionState.value.copy(
                    error = "Payment failed: $reason",
                    hasPendingTransaction = false,
                    currentContribution = null
                )
            }
        }
    }

    /**
     * Listen for real-time updates on a contribution
     * This will catch when the webhook updates the status to "completed"
     */
    private fun listenToContribution(stokvelId: String, contributionId: String) {
        // Cancel any existing listener
        contributionListener?.remove()

        contributionListener = firestore.collection("stokvels")
            .document(stokvelId)
            .collection("contributions")
            .document(contributionId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    _contributionState.value = _contributionState.value.copy(
                        error = "Failed to listen for updates: ${error.message}"
                    )
                    return@addSnapshotListener
                }

                if (snapshot != null && snapshot.exists()) {
                    val contribution = Contribution.fromMap(
                        snapshot.data?.plus("id" to snapshot.id) ?: emptyMap()
                    )

                    _contributionState.value = _contributionState.value.copy(
                        currentContribution = contribution,
                        paymentInProgress = contribution.isInProgress()
                    )

                    // Handle status changes
                    when (contribution.status) {
                        ContributionStatus.COMPLETED -> {
                            _contributionState.value = _contributionState.value.copy(
                                successMessage = "Payment successful! R${String.format("%.2f", contribution.amount)} added to pool",
                                hasPendingTransaction = false,
                                paymentInProgress = false,
                                error = null
                            )
                            // Stop listening
                            contributionListener?.remove()
                        }
                        ContributionStatus.FAILED -> {
                            _contributionState.value = _contributionState.value.copy(
                                error = contribution.failureReason ?: "Payment failed",
                                hasPendingTransaction = false,
                                paymentInProgress = false
                            )
                            // Stop listening
                            contributionListener?.remove()
                        }
                        else -> {
                            // Still in progress
                        }
                    }
                }
            }
    }

    /**
     * Cancel a pending contribution
     */
    fun cancelContribution(stokvelId: String, contributionId: String) {
        viewModelScope.launch {
            _contributionState.value = _contributionState.value.copy(isLoading = true)

            val result = repository.cancelContribution(stokvelId, contributionId)
            result.onSuccess {
                _contributionState.value = _contributionState.value.copy(
                    isLoading = false,
                    currentContribution = null,
                    hasPendingTransaction = false,
                    error = null
                )
                contributionListener?.remove()
            }.onFailure { exception ->
                _contributionState.value = _contributionState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to cancel contribution"
                )
            }
        }
    }

    /**
     * Clear error message
     */
    fun clearError() {
        _contributionState.value = _contributionState.value.copy(error = null)
    }

    /**
     * Clear success message
     */
    fun clearSuccess() {
        _contributionState.value = _contributionState.value.copy(successMessage = null)
    }

    /**
     * Reset state
     */
    fun reset() {
        contributionListener?.remove()
        _contributionState.value = ContributionState()
    }

    override fun onCleared() {
        super.onCleared()
        contributionListener?.remove()
    }
}
