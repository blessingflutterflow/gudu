package com.lokaleza.gudustokvel.viewmodel

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.lokaleza.gudustokvel.data.model.Profile
import com.lokaleza.gudustokvel.data.model.ProfileRole
import com.lokaleza.gudustokvel.data.model.Stokvel
import com.lokaleza.gudustokvel.data.model.User
import com.lokaleza.gudustokvel.data.repository.AuthRepository
import com.lokaleza.gudustokvel.data.repository.StokvelRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AuthState(
    val isInitializing: Boolean = true, // True until initial auth check completes
    val isLoading: Boolean = false,
    val isAuthenticated: Boolean = false,
    val user: User? = null,
    val currentProfile: Profile? = null,
    val allProfiles: List<Profile> = emptyList(),
    val userStokvels: List<Stokvel> = emptyList(),
    val hasCheckedStokvels: Boolean = false,
    val phoneNumber: String = "",
    val verificationId: String? = null,
    val error: String? = null,
    val authStep: AuthStep = AuthStep.PHONE_INPUT,
    val profileAddedSuccessfully: Boolean = false
)

enum class AuthStep {
    PHONE_INPUT,
    OTP_VERIFICATION,
    PROFILE_SETUP,
    COMPLETED
}

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository(),
    private val stokvelRepository: StokvelRepository = StokvelRepository()
) : ViewModel() {

    private val _authState = MutableStateFlow(AuthState())
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private var profileListener: ListenerRegistration? = null
    private val firestore = FirebaseFirestore.getInstance()

    init {
        checkAuthStatus()
    }

    override fun onCleared() {
        super.onCleared()
        profileListener?.remove()
    }

    /**
     * Start listening for profile changes (stokvelId, role, interestEarned)
     * Detects: admin approval, role promotion/demotion, interest updates
     */
    private fun startProfileListener(profileId: String) {
        profileListener?.remove() // Remove any existing listener

        profileListener = firestore.collection("profiles")
            .document(profileId)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener

                val currentProfile = _authState.value.currentProfile ?: return@addSnapshotListener

                val newStokvelId = snapshot.getString("stokvelId")
                val newRoleName = snapshot.getString("role")
                val newInterestEarned = (snapshot.data?.get("interestEarned") as? Number)?.toDouble()

                var profileChanged = false
                var updatedProfile = currentProfile

                // Detect stokvelId change (admin approval)
                if (currentProfile.stokvelId.isNullOrEmpty() && !newStokvelId.isNullOrEmpty()) {
                    updatedProfile = updatedProfile.copy(stokvelId = newStokvelId)
                    profileChanged = true
                    refreshStokvels()
                }

                // Detect role change (promote/demote)
                if (newRoleName != null) {
                    try {
                        val newRole = ProfileRole.valueOf(newRoleName)
                        if (newRole != currentProfile.role) {
                            updatedProfile = updatedProfile.copy(role = newRole)
                            profileChanged = true
                        }
                    } catch (_: IllegalArgumentException) { }
                }

                // Detect interestEarned change
                if (newInterestEarned != null && newInterestEarned != currentProfile.interestEarned) {
                    updatedProfile = updatedProfile.copy(interestEarned = newInterestEarned)
                    profileChanged = true
                }

                if (profileChanged) {
                    _authState.value = _authState.value.copy(currentProfile = updatedProfile)
                }
            }
    }

    /**
     * Refresh the user's stokvels list
     * Call this after admin approves a member or after joining a stokvel
     */
    fun refreshStokvels() {
        val user = _authState.value.user ?: return
        val profile = _authState.value.currentProfile ?: return

        viewModelScope.launch {
            val stokvelsResult = stokvelRepository.getUserStokvels(user.profileIds)
            stokvelsResult.onSuccess { stokvels ->
                _authState.value = _authState.value.copy(
                    userStokvels = stokvels,
                    hasCheckedStokvels = true
                )
            }
        }
    }

    private fun checkAuthStatus() {
        viewModelScope.launch {
            if (repository.isUserLoggedIn()) {
                _authState.value = _authState.value.copy(isLoading = true)

                val userResult = repository.getUserProfile()
                userResult.onSuccess { user ->
                    if (user != null && user.currentProfileId != null) {
                        // User has completed setup
                        val profileResult = repository.getCurrentProfile(user.currentProfileId)
                        profileResult.onSuccess { profile ->
                            // Check for stokvels
                            if (profile != null) {
                                checkUserStokvels(user, profile)
                            } else {
                                _authState.value = _authState.value.copy(
                                    isInitializing = false,
                                    isLoading = false,
                                    error = "Profile not found"
                                )
                            }
                        }.onFailure {
                            _authState.value = _authState.value.copy(
                                isInitializing = false,
                                isLoading = false,
                                error = it.message
                            )
                        }
                    } else {
                        // User exists but hasn't completed profile setup
                        _authState.value = _authState.value.copy(
                            isInitializing = false,
                            isLoading = false,
                            isAuthenticated = false,
                            authStep = AuthStep.PROFILE_SETUP
                        )
                    }
                }.onFailure {
                    _authState.value = _authState.value.copy(
                        isInitializing = false,
                        isLoading = false,
                        error = it.message
                    )
                }
            } else {
                // User is not logged in
                _authState.value = _authState.value.copy(
                    isInitializing = false,
                    isLoading = false
                )
            }
        }
    }

    fun sendVerificationCode(phoneNumber: String, activity: Activity, isResend: Boolean = false) {
        viewModelScope.launch {
            android.util.Log.d("AuthViewModel", "sendVerificationCode: phone=$phoneNumber, isResend=$isResend")
            _authState.value = _authState.value.copy(
                isLoading = true,
                error = null,
                phoneNumber = phoneNumber
            )

            repository.sendVerificationCode(
                phoneNumber = phoneNumber,
                activity = activity,
                isResend = isResend,
                onCodeSent = { verificationId ->
                    android.util.Log.d("AuthViewModel", "onCodeSent: verificationId=$verificationId")
                    _authState.value = _authState.value.copy(
                        isLoading = false,
                        verificationId = verificationId,
                        authStep = AuthStep.OTP_VERIFICATION
                    )
                },
                onVerificationCompleted = { credential ->
                    android.util.Log.d("AuthViewModel", "onVerificationCompleted: Instant verification")
                    signInWithCredential(credential)
                },
                onVerificationFailed = { exception ->
                    android.util.Log.e("AuthViewModel", "onVerificationFailed: ${exception.message}")
                    _authState.value = _authState.value.copy(
                        isLoading = false,
                        error = exception.message ?: "Verification failed"
                    )
                }
            )
        }
    }

    fun verifyOtp(code: String) {
        viewModelScope.launch {
            android.util.Log.d("AuthViewModel", "verifyOtp: code=$code")
            _authState.value = _authState.value.copy(isLoading = true, error = null)

            val result = repository.verifyCode(code)
            result.onSuccess {
                android.util.Log.d("AuthViewModel", "verifyOtp: Success")
                // Check if user profile exists
                val userResult = repository.getUserProfile()
                userResult.onSuccess { user ->
                    if (user == null || user.currentProfileId == null) {
                        android.util.Log.d("AuthViewModel", "verifyOtp: New user, profile setup needed")
                        _authState.value = _authState.value.copy(
                            isLoading = false,
                            authStep = AuthStep.PROFILE_SETUP
                        )
                    } else {
                        android.util.Log.d("AuthViewModel", "verifyOtp: Existing user, loading profile")
                        val profileResult = repository.getCurrentProfile(user.currentProfileId)
                        profileResult.onSuccess { profile ->
                            if (profile != null) {
                                checkUserStokvels(user, profile)
                            } else {
                                _authState.value = _authState.value.copy(
                                    isLoading = false,
                                    error = "Profile not found"
                                )
                            }
                        }
                    }
                }
            }.onFailure { exception ->
                android.util.Log.e("AuthViewModel", "verifyOtp: Failed: ${exception.message}")
                _authState.value = _authState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Invalid verification code"
                )
            }
        }
    }

    private fun signInWithCredential(credential: PhoneAuthCredential) {
        viewModelScope.launch {
            _authState.value = _authState.value.copy(isLoading = true, error = null)

            val result = repository.signInWithCredential(credential)
            result.onSuccess {
                // Check if user profile exists
                val userResult = repository.getUserProfile()
                userResult.onSuccess { user ->
                    if (user == null || user.currentProfileId == null) {
                        _authState.value = _authState.value.copy(
                            isLoading = false,
                            authStep = AuthStep.PROFILE_SETUP
                        )
                    } else {
                        val profileResult = repository.getCurrentProfile(user.currentProfileId)
                        profileResult.onSuccess { profile ->
                            // Check for stokvels
                            if (profile != null) {
                                checkUserStokvels(user, profile)
                            } else {
                                _authState.value = _authState.value.copy(
                                    isLoading = false,
                                    error = "Profile not found"
                                )
                            }
                        }
                    }
                }
            }.onFailure { exception ->
                _authState.value = _authState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Sign in failed"
                )
            }
        }
    }

    fun createProfile(displayName: String, surname: String, email: String) {
        viewModelScope.launch {
            _authState.value = _authState.value.copy(isLoading = true, error = null)

            val result = repository.createUserProfile(displayName, surname, email)
            result.onSuccess { profile ->
                val userResult = repository.getUserProfile()
                userResult.onSuccess { user ->
                    // Check for stokvels (new user will have none, but keeps flow consistent)
                    if (user != null) {
                        checkUserStokvels(user, profile)
                    }
                }
            }.onFailure { exception ->
                _authState.value = _authState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to create profile"
                )
            }
        }
    }

    fun signInWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _authState.value = _authState.value.copy(isLoading = true, error = null)
            val result = repository.signInWithEmail(email, password)
            result.onSuccess {
                val userResult = repository.getUserProfile()
                userResult.onSuccess { user ->
                    if (user == null || user.currentProfileId == null) {
                        _authState.value = _authState.value.copy(isLoading = false, authStep = AuthStep.PROFILE_SETUP)
                    } else {
                        val profileResult = repository.getCurrentProfile(user.currentProfileId)
                        profileResult.onSuccess { profile ->
                            if (profile != null) checkUserStokvels(user, profile)
                            else _authState.value = _authState.value.copy(isLoading = false, error = "Profile not found")
                        }
                    }
                }
            }.onFailure { exception ->
                _authState.value = _authState.value.copy(isLoading = false, error = exception.message ?: "Sign in failed")
            }
        }
    }

    fun signUpWithEmail(email: String, password: String) {
        viewModelScope.launch {
            _authState.value = _authState.value.copy(isLoading = true, error = null)
            val result = repository.signUpWithEmail(email, password)
            result.onSuccess {
                _authState.value = _authState.value.copy(isLoading = false, authStep = AuthStep.PROFILE_SETUP)
            }.onFailure { exception ->
                _authState.value = _authState.value.copy(isLoading = false, error = exception.message ?: "Sign up failed")
            }
        }
    }

    fun resendCode(activity: Activity) {
        val phoneNumber = _authState.value.phoneNumber
        if (phoneNumber.isNotEmpty()) {
            android.util.Log.d("AuthViewModel", "resendCode: triggered for $phoneNumber")
            sendVerificationCode(phoneNumber, activity, isResend = true)
        }
    }

    fun goBackToPhoneInput() {
        _authState.value = _authState.value.copy(
            authStep = AuthStep.PHONE_INPUT,
            error = null
        )
    }

    fun clearError() {
        _authState.value = _authState.value.copy(error = null)
    }

    fun switchProfile(profile: Profile) {
        _authState.value = _authState.value.copy(currentProfile = profile)
    }

    fun addProfile(displayName: String, surname: String) {
        viewModelScope.launch {
            _authState.value = _authState.value.copy(isLoading = true, error = null)

            val result = repository.addAdditionalProfile(displayName, surname)
            result.onSuccess { newProfile ->
                // Reload user to get updated profileIds
                val userResult = repository.getUserProfile()
                userResult.onSuccess { user ->
                    if (user != null) {
                        // Reload all profiles
                        val allProfiles = mutableListOf<Profile>()
                        for (profileId in user.profileIds) {
                            val profileResult = repository.getCurrentProfile(profileId)
                            profileResult.onSuccess { fetchedProfile ->
                                if (fetchedProfile != null) {
                                    allProfiles.add(fetchedProfile)
                                }
                            }
                        }

                        _authState.value = _authState.value.copy(
                            isLoading = false,
                            user = user,
                            allProfiles = allProfiles,
                            error = null,
                            profileAddedSuccessfully = true
                        )
                    }
                }
            }.onFailure { exception ->
                _authState.value = _authState.value.copy(
                    isLoading = false,
                    error = exception.message ?: "Failed to add profile"
                )
            }
        }
    }

    fun resetProfileAddedFlag() {
        _authState.value = _authState.value.copy(profileAddedSuccessfully = false)
    }

    fun signOut() {
        repository.signOut()
        _authState.value = AuthState(isInitializing = false)
    }

    /**
     * Refresh user stokvels - call this after joining/creating a stokvel
     */
    fun refreshUserStokvels() {
        viewModelScope.launch {
            val user = _authState.value.user ?: return@launch
            val profile = _authState.value.currentProfile ?: return@launch

            val stokvelsResult = stokvelRepository.getUserStokvels(user.profileIds)
            stokvelsResult.onSuccess { stokvels ->
                _authState.value = _authState.value.copy(
                    userStokvels = stokvels,
                    hasCheckedStokvels = true
                )
            }
        }
    }

    /**
     * Add a stokvel to the user's list immediately (optimistic update)
     */
    fun addStokvelToState(stokvel: Stokvel) {
        val currentStokvels = _authState.value.userStokvels.toMutableList()
        if (currentStokvels.none { it.id == stokvel.id }) {
            currentStokvels.add(stokvel)
            _authState.value = _authState.value.copy(
                userStokvels = currentStokvels,
                hasCheckedStokvels = true
            )
        }
    }

    private fun checkUserStokvels(user: User, profile: Profile) {
        viewModelScope.launch {
            // Load all user profiles
            val allProfiles = mutableListOf<Profile>()
            for (profileId in user.profileIds) {
                val profileResult = repository.getCurrentProfile(profileId)
                profileResult.onSuccess { fetchedProfile ->
                    if (fetchedProfile != null) {
                        allProfiles.add(fetchedProfile)
                    }
                }
            }

            // Get all stokvels for all user profiles
            val stokvelsResult = stokvelRepository.getUserStokvels(user.profileIds)
            stokvelsResult.onSuccess { stokvels ->
                _authState.value = _authState.value.copy(
                    isInitializing = false,
                    isLoading = false,
                    isAuthenticated = true,
                    user = user,
                    currentProfile = profile,
                    allProfiles = allProfiles,
                    userStokvels = stokvels,
                    hasCheckedStokvels = true,
                    authStep = AuthStep.COMPLETED
                )

                // Always listen for profile changes (role updates, interest, approval)
                startProfileListener(profile.id)
            }.onFailure { exception ->
                // Even if stokvel check fails, user is authenticated
                _authState.value = _authState.value.copy(
                    isInitializing = false,
                    isLoading = false,
                    isAuthenticated = true,
                    user = user,
                    currentProfile = profile,
                    allProfiles = allProfiles,
                    userStokvels = emptyList(),
                    hasCheckedStokvels = true,
                    authStep = AuthStep.COMPLETED,
                    error = "Failed to load stokvels: ${exception.message}"
                )

                // Start listener even on failure in case they're pending approval
                startProfileListener(profile.id)
            }
        }
    }
}
