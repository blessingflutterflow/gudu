package com.lokaleza.gudustokvel.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lokaleza.gudustokvel.data.model.InterestDistribution
import com.lokaleza.gudustokvel.data.model.InterestEarning
import com.lokaleza.gudustokvel.data.repository.InterestRepository
import com.lokaleza.gudustokvel.data.repository.InterestSplitPreview
import com.lokaleza.gudustokvel.data.repository.ProfileEarningsSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class InterestState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    // Profile earnings
    val profileEarnings: List<InterestEarning> = emptyList(),
    val totalInterestEarned: Double = 0.0,
    // Admin view
    val stokvelDistributions: List<InterestDistribution> = emptyList(),
    val earningsSummary: List<ProfileEarningsSummary> = emptyList(),
    // Preview
    val splitPreview: InterestSplitPreview? = null
)

class InterestViewModel(
    private val repository: InterestRepository = InterestRepository()
) : ViewModel() {

    private val _interestState = MutableStateFlow(InterestState())
    val interestState: StateFlow<InterestState> = _interestState.asStateFlow()

    /**
     * Load interest earnings for a profile
     */
    fun loadProfileEarnings(profileId: String) {
        viewModelScope.launch {
            _interestState.value = _interestState.value.copy(isLoading = true, error = null)

            val result = repository.getProfileEarnings(profileId)
            result.onSuccess { earnings ->
                _interestState.value = _interestState.value.copy(
                    isLoading = false,
                    profileEarnings = earnings
                )
            }.onFailure { exception ->
                _interestState.value = _interestState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to load earnings"
                )
            }
        }
    }

    /**
     * Load total interest earned by a profile
     */
    fun loadTotalInterestEarned(profileId: String) {
        viewModelScope.launch {
            val result = repository.getTotalInterestEarned(profileId)
            result.onSuccess { total ->
                _interestState.value = _interestState.value.copy(totalInterestEarned = total)
            }
        }
    }

    /**
     * Load all interest distributions for a stokvel (admin view)
     */
    fun loadStokvelDistributions(stokvelId: String) {
        viewModelScope.launch {
            _interestState.value = _interestState.value.copy(isLoading = true, error = null)

            val result = repository.getStokvelDistributions(stokvelId)
            result.onSuccess { distributions ->
                _interestState.value = _interestState.value.copy(
                    isLoading = false,
                    stokvelDistributions = distributions
                )
            }.onFailure { exception ->
                _interestState.value = _interestState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to load distributions"
                )
            }
        }
    }

    /**
     * Load earnings summary for all members (admin view)
     */
    fun loadEarningsSummary(stokvelId: String) {
        viewModelScope.launch {
            _interestState.value = _interestState.value.copy(isLoading = true, error = null)

            val result = repository.getStokvelEarningsSummary(stokvelId)
            result.onSuccess { summary ->
                _interestState.value = _interestState.value.copy(
                    isLoading = false,
                    earningsSummary = summary
                )
            }.onFailure { exception ->
                _interestState.value = _interestState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to load earnings summary"
                )
            }
        }
    }

    /**
     * Calculate interest split preview (for UI display)
     */
    fun calculateSplitPreview(
        repaymentAmount: Double,
        principalPortion: Double,
        interestPortion: Double,
        activeProfileCount: Int
    ) {
        val preview = repository.calculateInterestSplitPreview(
            repaymentAmount = repaymentAmount,
            principalPortion = principalPortion,
            interestPortion = interestPortion,
            activeProfileCount = activeProfileCount
        )
        _interestState.value = _interestState.value.copy(splitPreview = preview)
    }

    /**
     * Format currency for display
     */
    fun formatCurrency(amount: Double): String {
        return "R${String.format("%.2f", amount)}"
    }

    /**
     * Get borrower credit rate (50% of interest goes to borrower)
     */
    fun getBorrowerCreditRate(): Double = InterestRepository.BORROWER_CREDIT_RATE

    /**
     * Get member distribution rate (50% of interest split among all members)
     */
    fun getMemberDistributionRate(): Double = InterestRepository.MEMBER_DISTRIBUTION_RATE

    fun clearError() {
        _interestState.value = _interestState.value.copy(error = null)
    }

    fun clearSuccess() {
        _interestState.value = _interestState.value.copy(successMessage = null)
    }
}
