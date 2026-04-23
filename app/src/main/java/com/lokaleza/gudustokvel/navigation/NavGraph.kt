package com.lokaleza.gudustokvel.navigation

import android.app.Activity
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.lokaleza.gudustokvel.data.model.ProfileRole
import com.lokaleza.gudustokvel.data.model.Stokvel
import com.lokaleza.gudustokvel.ui.auth.AuthScreen
import com.lokaleza.gudustokvel.ui.auth.OtpVerificationScreen
import com.lokaleza.gudustokvel.ui.auth.ProfileSetupScreen
import com.lokaleza.gudustokvel.ui.contribution.ContributionScreen
import com.lokaleza.gudustokvel.ui.earnings.EarningsScreen
import com.lokaleza.gudustokvel.ui.loan.LoanRequestScreen
import com.lokaleza.gudustokvel.ui.main.MainScreen
import com.lokaleza.gudustokvel.ui.members.ManageMembersScreen
import com.lokaleza.gudustokvel.ui.members.MemberApprovalScreen
import com.lokaleza.gudustokvel.ui.onboarding.OnboardingScreen
import com.lokaleza.gudustokvel.ui.profile.AddProfileScreen
import com.lokaleza.gudustokvel.ui.profile.BankDetailsScreen
import com.lokaleza.gudustokvel.ui.stokvel.CreateStokvelScreen
import com.lokaleza.gudustokvel.ui.stokvel.EmptyStateScreen
import com.lokaleza.gudustokvel.ui.stokvel.JoinStokvelScreen
import com.lokaleza.gudustokvel.ui.theme.BackgroundDark
import com.lokaleza.gudustokvel.ui.theme.PlusJakartaSans
import com.lokaleza.gudustokvel.ui.theme.Primary
import com.lokaleza.gudustokvel.ui.theme.TextWhite
import com.lokaleza.gudustokvel.viewmodel.AuthStep
import com.lokaleza.gudustokvel.viewmodel.AuthViewModel
import com.lokaleza.gudustokvel.viewmodel.ContributionViewModel
import com.lokaleza.gudustokvel.viewmodel.StokvelViewModel

@Composable
fun NavGraph(
    navController: NavHostController,
    modifier: Modifier = Modifier,
    authViewModel: AuthViewModel = viewModel(),
    stokvelViewModel: StokvelViewModel = viewModel()
) {
    val authState by authViewModel.authState.collectAsState()
    val stokvelState by stokvelViewModel.stokvelState.collectAsState()
    val context = LocalContext.current

    // Show loading screen while checking auth status
    if (authState.isInitializing) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundDark),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(color = Primary)
                Text(
                    text = "Loading...",
                    fontFamily = PlusJakartaSans,
                    color = TextWhite
                )
            }
        }
        return
    }

    // Determine start destination based on auth state
    val startDestination = when {
        authState.isAuthenticated -> Screen.Dashboard.route
        else -> Screen.Onboarding.route
    }

    // Handle navigation based on auth step changes
    LaunchedEffect(authState.authStep) {
        when (authState.authStep) {
            AuthStep.PHONE_INPUT -> {
                if (navController.currentDestination?.route != Screen.PhoneAuth.route) {
                    navController.navigate(Screen.PhoneAuth.route) {
                        popUpTo(navController.graph.startDestinationId) { inclusive = true }
                    }
                }
            }
            AuthStep.OTP_VERIFICATION -> {
                navController.navigate(Screen.OtpVerification.route) {
                    popUpTo(Screen.PhoneAuth.route) { inclusive = false }
                }
            }
            AuthStep.PROFILE_SETUP -> {
                navController.navigate(Screen.ProfileSetup.route) {
                    popUpTo(Screen.PhoneAuth.route) { inclusive = true }
                }
            }
            AuthStep.COMPLETED -> {
                // Check if user has stokvels
                if (authState.hasCheckedStokvels) {
                    val destination = if (authState.userStokvels.isEmpty()) {
                        Screen.EmptyState.route
                    } else {
                        Screen.Dashboard.route
                    }

                    if (navController.currentDestination?.route != destination) {
                        navController.navigate(destination) {
                            popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        }
                    }
                }
            }
        }
    }

    // Watch for stokvel changes when on EmptyState - navigate to Dashboard when stokvels become available
    // This handles the case when admin approves a pending member
    LaunchedEffect(authState.userStokvels) {
        if (authState.authStep == AuthStep.COMPLETED &&
            authState.userStokvels.isNotEmpty() &&
            navController.currentDestination?.route == Screen.EmptyState.route) {
            navController.navigate(Screen.Dashboard.route) {
                popUpTo(Screen.EmptyState.route) { inclusive = true }
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier
    ) {
        composable(route = Screen.Onboarding.route) {
            OnboardingScreen(
                onGetStarted = {
                    navController.navigate(Screen.PhoneAuth.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                    }
                },
                onSkip = {
                    navController.navigate(Screen.PhoneAuth.route) {
                        popUpTo(Screen.Onboarding.route) { inclusive = true }
                    }
                }
            )
        }

        composable(route = Screen.PhoneAuth.route) {
            AuthScreen(
                onContinue = {},
                onSendCode = { phoneNumber ->
                    authViewModel.sendVerificationCode(phoneNumber, context as Activity)
                },
                onSignInWithEmail = { email, password ->
                    authViewModel.signInWithEmail(email, password)
                },
                onSignUpWithEmail = { email, password ->
                    authViewModel.signUpWithEmail(email, password)
                },
                onJoinStokvel = {
                    // TODO: Navigate to join stokvel flow
                },
                onStartStokvel = {
                    // TODO: Navigate to create stokvel flow
                },
                isLoading = authState.isLoading,
                errorMessage = authState.error
            )
        }

        composable(route = Screen.OtpVerification.route) {
            OtpVerificationScreen(
                phoneNumber = authState.phoneNumber,
                onVerify = { code ->
                    authViewModel.verifyOtp(code)
                },
                onResendCode = {
                    authViewModel.resendCode(context as Activity)
                },
                onBack = {
                    authViewModel.goBackToPhoneInput()
                },
                isLoading = authState.isLoading,
                errorMessage = authState.error
            )
        }

        composable(route = Screen.ProfileSetup.route) {
            ProfileSetupScreen(
                onCreateProfile = { displayName, surname, email ->
                    authViewModel.createProfile(displayName, surname, email)
                },
                isLoading = authState.isLoading,
                errorMessage = authState.error
            )
        }

        composable(route = Screen.EmptyState.route) {
            EmptyStateScreen(
                userName = authState.currentProfile?.displayName ?: "User",
                onJoinStokvel = {
                    navController.navigate(Screen.JoinStokvel.route)
                },
                onCreateStokvel = {
                    navController.navigate(Screen.CreateStokvel.route)
                },
                canCreateStokvel = true
            )
        }

        composable(route = Screen.JoinStokvel.route) {
            JoinStokvelScreen(
                onJoin = { inviteCode ->
                    authState.currentProfile?.let { profile ->
                        stokvelViewModel.joinStokvel(inviteCode, profile)
                    }
                },
                onBack = {
                    navController.popBackStack()
                },
                isLoading = stokvelState.isLoading,
                errorMessage = stokvelState.error,
                successMessage = stokvelState.successMessage
            )

            // Navigate to dashboard on successful join
            LaunchedEffect(stokvelState.currentStokvel, stokvelState.successMessage) {
                val joinedStokvel = stokvelState.currentStokvel
                if (joinedStokvel != null && stokvelState.successMessage != null) {
                    // Immediately add stokvel to auth state for instant UI update
                    authViewModel.addStokvelToState(joinedStokvel)
                    // Also refresh in background for full sync
                    authViewModel.refreshUserStokvels()

                    navController.navigate(Screen.Dashboard.route) {
                        popUpTo(Screen.EmptyState.route) { inclusive = true }
                    }
                }
            }
        }

        composable(route = Screen.CreateStokvel.route) {
            // Track if stokvel was created successfully
            val createdStokvel = stokvelState.currentStokvel
            val inviteCode = stokvelState.generatedInviteCode

            // Add created stokvel to auth state immediately
            LaunchedEffect(createdStokvel, inviteCode) {
                if (createdStokvel != null && inviteCode != null) {
                    authViewModel.addStokvelToState(createdStokvel)
                    authViewModel.refreshUserStokvels()
                }
            }

            CreateStokvelScreen(
                onCreate = { name, description, requiresApproval, bankCode, bankName, accountNumber, accountName ->
                    authState.currentProfile?.let { profile ->
                        stokvelViewModel.createStokvel(
                            name = name,
                            description = description,
                            requiresApproval = requiresApproval,
                            creatorProfile = profile,
                            bankCode = bankCode,
                            bankName = bankName,
                            accountNumber = accountNumber,
                            accountName = accountName
                        )
                    }
                },
                onBack = {
                    // If stokvel was created, go to Dashboard; otherwise just go back
                    if (inviteCode != null) {
                        navController.navigate(Screen.Dashboard.route) {
                            popUpTo(Screen.EmptyState.route) { inclusive = true }
                        }
                    } else {
                        navController.popBackStack()
                    }
                },
                isLoading = stokvelState.isLoading,
                errorMessage = stokvelState.error,
                successMessage = stokvelState.successMessage,
                generatedInviteCode = inviteCode
            )
        }

        // Main Dashboard with Bottom Navigation
        composable(route = Screen.Dashboard.route) {
            val initialStokvel = authState.userStokvels.firstOrNull()
            val currentProfile = authState.currentProfile

            // Real-time stokvel data
            var liveStokvel by remember { mutableStateOf(initialStokvel) }

            // Listen for real-time updates on stokvel document
            LaunchedEffect(initialStokvel?.id) {
                if (initialStokvel != null) {
                    val listener = FirebaseFirestore.getInstance()
                        .collection("stokvels")
                        .document(initialStokvel.id)
                        .addSnapshotListener { snapshot, error ->
                            if (error != null) return@addSnapshotListener

                            if (snapshot != null && snapshot.exists()) {
                                val updatedStokvel = Stokvel.fromMap(snapshot.data ?: emptyMap())
                                liveStokvel = updatedStokvel
                            }
                        }

                    // Cleanup listener
                    kotlinx.coroutines.coroutineScope {
                        try {
                            kotlinx.coroutines.delay(Long.MAX_VALUE)
                        } finally {
                            listener.remove()
                        }
                    }
                }
            }

            val stokvel = liveStokvel
            if (stokvel != null && currentProfile != null) {
                val isAdmin = currentProfile.role == ProfileRole.CREATOR || currentProfile.role == ProfileRole.ADMIN

                MainScreen(
                    stokvel = stokvel,
                    currentProfile = currentProfile,
                    allProfiles = authState.allProfiles,
                    isAdmin = isAdmin,
                    onContribute = {
                        navController.navigate(Screen.Contribution.route)
                    },
                    onRequestLoan = {
                        navController.navigate(Screen.LoanRequest.route)
                    },
                    onProfileSwitch = { profile ->
                        authViewModel.switchProfile(profile)
                    },
                    onAddProfile = {
                        navController.navigate(Screen.AddProfile.route)
                    },
                    onShareInvite = {
                        // Share invite via Android share sheet
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Join ${stokvel.name} on Gudu Stokvel")
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "Join my stokvel \"${stokvel.name}\" on Gudu Stokvel!\n\nUse invite code: ${stokvel.inviteCode}\n\nDownload the app to get started."
                            )
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "Share Invite Code"))
                    },
                    onEditBankDetails = {
                        navController.navigate(Screen.BankDetails.route)
                    },
                    onMemberApproval = {
                        navController.navigate(Screen.MemberApproval.route)
                    },
                    onViewEarnings = {
                        navController.navigate(Screen.Earnings.route)
                    },
                    onManageMembers = {
                        navController.navigate(Screen.ManageMembers.route)
                    },
                    onLogout = {
                        authViewModel.signOut()
                        navController.navigate(Screen.Onboarding.route) {
                            popUpTo(navController.graph.startDestinationId) { inclusive = true }
                        }
                    }
                )
            } else {
                // Loading state
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(BackgroundDark),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        CircularProgressIndicator(color = Primary)
                        Text(
                            text = "Loading stokvel data...",
                            fontFamily = PlusJakartaSans,
                            color = TextWhite
                        )
                    }
                }
            }
        }

        composable(route = Screen.AddProfile.route) {
            AddProfileScreen(
                onAddProfile = { displayName, surname ->
                    authViewModel.addProfile(displayName, surname)
                },
                onBack = {
                    navController.popBackStack()
                },
                isLoading = authState.isLoading,
                errorMessage = authState.error
            )

            // Navigate back on success
            LaunchedEffect(authState.profileAddedSuccessfully) {
                if (authState.profileAddedSuccessfully) {
                    authViewModel.resetProfileAddedFlag()
                    navController.popBackStack()
                }
            }
        }

        composable(route = Screen.Contribution.route) {
            val currentStokvel = authState.userStokvels.firstOrNull()
            val currentProfile = authState.currentProfile

            if (currentStokvel != null && currentProfile != null) {
                val contributionViewModel: ContributionViewModel = viewModel()

                ContributionScreen(
                    stokvelId = currentStokvel.id,
                    profileId = currentProfile.id,
                    stokvelName = currentStokvel.name,
                    currentBalance = currentStokvel.poolBalance,
                    onBack = {
                        navController.popBackStack()
                    },
                    onSuccess = {
                        navController.popBackStack()
                    },
                    contributionViewModel = contributionViewModel
                )
            }
        }

        // Loan Request Screen
        composable(route = Screen.LoanRequest.route) {
            val currentStokvel = authState.userStokvels.firstOrNull()
            val currentProfile = authState.currentProfile

            if (currentStokvel != null && currentProfile != null) {
                // Check if admin bank details are set up (subaccount code means Paystack is ready)
                val hasValidBankDetails = currentStokvel.adminBankDetails?.subaccountCode?.isNotEmpty() == true

                LoanRequestScreen(
                    stokvelId = currentStokvel.id,
                    profileId = currentProfile.id,
                    memberName = "${currentProfile.displayName} ${currentProfile.surname}",
                    hasValidBankDetails = hasValidBankDetails,
                    onBack = { navController.popBackStack() },
                    onSuccess = { navController.popBackStack() }
                )
            }
        }

        // Bank Details Screen (Admin Only)
        composable(route = Screen.BankDetails.route) {
            val currentStokvel = authState.userStokvels.firstOrNull()

            if (currentStokvel != null) {
                BankDetailsScreen(
                    stokvel = currentStokvel,
                    onSave = { bankCode, bankName, accountNumber, accountName ->
                        stokvelViewModel.updateAdminBankDetails(
                            stokvelId = currentStokvel.id,
                            bankCode = bankCode,
                            bankName = bankName,
                            accountNumber = accountNumber,
                            accountName = accountName
                        )
                    },
                    onBack = {
                        navController.popBackStack()
                    },
                    isLoading = stokvelState.isLoading,
                    errorMessage = stokvelState.error,
                    successMessage = stokvelState.successMessage
                )

                // Navigate back on success
                LaunchedEffect(stokvelState.successMessage) {
                    if (stokvelState.successMessage != null) {
                        kotlinx.coroutines.delay(1500)
                        stokvelViewModel.clearSuccess()
                        navController.popBackStack()
                    }
                }
            }
        }

        // Member Approval Screen (Admin Only)
        composable(route = Screen.MemberApproval.route) {
            val currentStokvel = authState.userStokvels.firstOrNull()

            if (currentStokvel != null) {
                MemberApprovalScreen(
                    stokvelId = currentStokvel.id,
                    stokvelName = currentStokvel.name,
                    onBack = {
                        navController.popBackStack()
                    }
                )
            }
        }

        // Earnings Screen
        composable(route = Screen.Earnings.route) {
            val currentProfile = authState.currentProfile

            if (currentProfile != null) {
                EarningsScreen(
                    profileId = currentProfile.id,
                    profileName = "${currentProfile.displayName} ${currentProfile.surname}",
                    totalInterestEarned = currentProfile.interestEarned,
                    onBack = {
                        navController.popBackStack()
                    }
                )
            }
        }

        // Manage Members Screen (Admin Only)
        composable(route = Screen.ManageMembers.route) {
            val currentStokvel = authState.userStokvels.firstOrNull()
            val currentProfile = authState.currentProfile

            if (currentStokvel != null && currentProfile != null) {
                ManageMembersScreen(
                    stokvelId = currentStokvel.id,
                    stokvelName = currentStokvel.name,
                    currentProfileId = currentProfile.id,
                    onViewMemberEarnings = { profileId, profileName, totalEarned ->
                        navController.navigate(
                            Screen.MemberEarnings.createRoute(profileId, profileName, totalEarned)
                        )
                    },
                    onBack = {
                        navController.popBackStack()
                    }
                )
            }
        }

        // Member Earnings Screen (Admin viewing a member's earnings)
        composable(
            route = Screen.MemberEarnings.route,
            arguments = listOf(
                androidx.navigation.navArgument("profileId") { type = androidx.navigation.NavType.StringType },
                androidx.navigation.navArgument("profileName") { type = androidx.navigation.NavType.StringType },
                androidx.navigation.navArgument("totalEarned") { type = androidx.navigation.NavType.StringType }
            )
        ) { backStackEntry ->
            val profileId = backStackEntry.arguments?.getString("profileId") ?: ""
            val profileName = java.net.URLDecoder.decode(
                backStackEntry.arguments?.getString("profileName") ?: "", "UTF-8"
            )
            val totalEarned = backStackEntry.arguments?.getString("totalEarned")?.toDoubleOrNull() ?: 0.0

            EarningsScreen(
                profileId = profileId,
                profileName = profileName,
                totalInterestEarned = totalEarned,
                onBack = {
                    navController.popBackStack()
                }
            )
        }
    }
}
