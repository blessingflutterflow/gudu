package com.lokaleza.gudustokvel.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lokaleza.gudustokvel.data.model.Profile
import com.lokaleza.gudustokvel.data.model.Stokvel
import com.lokaleza.gudustokvel.data.model.StokvelMember
import com.lokaleza.gudustokvel.data.repository.StokvelRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class StokvelState(
    val isLoading: Boolean = false,
    val error: String? = null,
    val successMessage: String? = null,
    val generatedInviteCode: String? = null,
    val validatedStokvel: Stokvel? = null,
    val currentStokvel: Stokvel? = null,
    // Member management
    val pendingMembers: List<StokvelMember> = emptyList(),
    val activeMembers: List<StokvelMember> = emptyList(),
    val allMembers: List<StokvelMember> = emptyList(),
    val isApprovingMember: Boolean = false
)

class StokvelViewModel(
    private val repository: StokvelRepository = StokvelRepository()
) : ViewModel() {

    private val _stokvelState = MutableStateFlow(StokvelState())
    val stokvelState: StateFlow<StokvelState> = _stokvelState.asStateFlow()

    fun createStokvel(
        name: String,
        description: String,
        requiresApproval: Boolean,
        creatorProfile: Profile,
        bankCode: String = "",
        bankName: String = "",
        accountNumber: String = "",
        accountName: String = ""
    ) {
        viewModelScope.launch {
            _stokvelState.value = _stokvelState.value.copy(
                isLoading = true,
                error = null,
                successMessage = null,
                generatedInviteCode = null
            )

            val result = repository.createStokvel(
                name = name,
                description = description,
                requiresApproval = requiresApproval,
                creatorProfile = creatorProfile,
                bankCode = bankCode,
                bankName = bankName,
                accountNumber = accountNumber,
                accountName = accountName
            )

            result.onSuccess { stokvel ->
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    currentStokvel = stokvel,
                    generatedInviteCode = stokvel.inviteCode,
                    successMessage = "Stokvel created successfully!"
                )
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to create stokvel"
                )
            }
        }
    }

    fun validateInviteCode(inviteCode: String) {
        viewModelScope.launch {
            _stokvelState.value = _stokvelState.value.copy(
                isLoading = true,
                error = null,
                validatedStokvel = null
            )

            val result = repository.validateInviteCode(inviteCode)
            result.onSuccess { stokvel ->
                if (stokvel == null) {
                    _stokvelState.value = _stokvelState.value.copy(
                        isLoading = false,
                        error = "Invalid invite code"
                    )
                } else {
                    _stokvelState.value = _stokvelState.value.copy(
                        isLoading = false,
                        validatedStokvel = stokvel
                    )
                }
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to validate code"
                )
            }
        }
    }

    fun joinStokvel(inviteCode: String, profile: Profile) {
        viewModelScope.launch {
            _stokvelState.value = _stokvelState.value.copy(
                isLoading = true,
                error = null,
                successMessage = null
            )

            val result = repository.joinStokvel(inviteCode, profile)
            result.onSuccess { stokvel ->
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    currentStokvel = stokvel,
                    successMessage = "Successfully joined ${stokvel.name}!"
                )
            }.onFailure { exception ->
                val errorMsg = exception.message ?: "Failed to join stokvel"

                // Check if this is a pending approval (not a real error)
                if (errorMsg.startsWith("PENDING_APPROVAL:")) {
                    val pendingMessage = errorMsg.removePrefix("PENDING_APPROVAL:")
                    _stokvelState.value = _stokvelState.value.copy(
                        isLoading = false,
                        successMessage = pendingMessage,
                        error = null
                    )
                } else {
                    _stokvelState.value = _stokvelState.value.copy(
                        isLoading = false,
                        error = errorMsg
                    )
                }
            }
        }
    }

    fun getStokvel(stokvelId: String) {
        viewModelScope.launch {
            _stokvelState.value = _stokvelState.value.copy(isLoading = true, error = null)

            val result = repository.getStokvel(stokvelId)
            result.onSuccess { stokvel ->
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    currentStokvel = stokvel
                )
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to load stokvel"
                )
            }
        }
    }

    fun clearError() {
        _stokvelState.value = _stokvelState.value.copy(error = null)
    }

    fun clearSuccess() {
        _stokvelState.value = _stokvelState.value.copy(successMessage = null)
    }

    fun clearState() {
        _stokvelState.value = StokvelState()
    }

    fun updateAdminBankDetails(
        stokvelId: String,
        bankCode: String,
        bankName: String,
        accountNumber: String,
        accountName: String
    ) {
        viewModelScope.launch {
            _stokvelState.value = _stokvelState.value.copy(
                isLoading = true,
                error = null,
                successMessage = null
            )

            val result = repository.updateAdminBankDetails(
                stokvelId = stokvelId,
                bankCode = bankCode,
                bankName = bankName,
                accountNumber = accountNumber,
                accountName = accountName
            )

            result.onSuccess {
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    successMessage = "Bank details updated successfully!"
                )
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to update bank details"
                )
            }
        }
    }

    // ==================== MEMBER MANAGEMENT ====================

    /**
     * Load pending members awaiting approval
     */
    fun loadPendingMembers(stokvelId: String) {
        viewModelScope.launch {
            val result = repository.getPendingMembers(stokvelId)
            result.onSuccess { members ->
                _stokvelState.value = _stokvelState.value.copy(pendingMembers = members)
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    error = exception.message ?: "Failed to load pending members"
                )
            }
        }
    }

    /**
     * Load active members
     */
    fun loadActiveMembers(stokvelId: String) {
        viewModelScope.launch {
            val result = repository.getActiveMembers(stokvelId)
            result.onSuccess { members ->
                _stokvelState.value = _stokvelState.value.copy(activeMembers = members)
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    error = exception.message ?: "Failed to load active members"
                )
            }
        }
    }

    /**
     * Load all members (all statuses)
     */
    fun loadAllMembers(stokvelId: String) {
        viewModelScope.launch {
            val result = repository.getStokvelMembers(stokvelId)
            result.onSuccess { members ->
                _stokvelState.value = _stokvelState.value.copy(allMembers = members)
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    error = exception.message ?: "Failed to load members"
                )
            }
        }
    }

    /**
     * Approve a pending member
     */
    fun approveMember(stokvelId: String, profileId: String) {
        viewModelScope.launch {
            _stokvelState.value = _stokvelState.value.copy(isApprovingMember = true, error = null)

            val result = repository.approveMember(stokvelId, profileId)
            result.onSuccess {
                _stokvelState.value = _stokvelState.value.copy(
                    isApprovingMember = false,
                    successMessage = "Member approved successfully!"
                )
                // Refresh lists
                loadPendingMembers(stokvelId)
                loadActiveMembers(stokvelId)
                getStokvel(stokvelId) // Refresh member count
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    isApprovingMember = false,
                    error = exception.message ?: "Failed to approve member"
                )
            }
        }
    }

    /**
     * Reject a pending member
     */
    fun rejectMember(stokvelId: String, profileId: String) {
        viewModelScope.launch {
            _stokvelState.value = _stokvelState.value.copy(isApprovingMember = true, error = null)

            val result = repository.rejectMember(stokvelId, profileId)
            result.onSuccess {
                _stokvelState.value = _stokvelState.value.copy(
                    isApprovingMember = false,
                    successMessage = "Member rejected"
                )
                loadPendingMembers(stokvelId)
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    isApprovingMember = false,
                    error = exception.message ?: "Failed to reject member"
                )
            }
        }
    }

    /**
     * Remove an active member
     */
    fun removeMember(stokvelId: String, profileId: String) {
        viewModelScope.launch {
            _stokvelState.value = _stokvelState.value.copy(isLoading = true, error = null)

            val result = repository.removeMember(stokvelId, profileId)
            result.onSuccess {
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    successMessage = "Member removed"
                )
                loadActiveMembers(stokvelId)
                getStokvel(stokvelId)
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to remove member"
                )
            }
        }
    }

    /**
     * Promote member to admin
     */
    fun promoteToAdmin(stokvelId: String, profileId: String) {
        viewModelScope.launch {
            _stokvelState.value = _stokvelState.value.copy(isLoading = true, error = null)

            val result = repository.promoteToAdmin(stokvelId, profileId)
            result.onSuccess {
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    successMessage = "Member promoted to admin!"
                )
                loadActiveMembers(stokvelId)
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to promote member"
                )
            }
        }
    }

    /**
     * Demote admin to regular member
     */
    fun demoteToMember(stokvelId: String, profileId: String) {
        viewModelScope.launch {
            _stokvelState.value = _stokvelState.value.copy(isLoading = true, error = null)

            val result = repository.demoteToMember(stokvelId, profileId)
            result.onSuccess {
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    successMessage = "Admin demoted to member"
                )
                loadActiveMembers(stokvelId)
            }.onFailure { exception ->
                _stokvelState.value = _stokvelState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to demote admin"
                )
            }
        }
    }

    /**
     * Get pending members count (for badge display)
     */
    fun getPendingCount(): Int = _stokvelState.value.pendingMembers.size
}
