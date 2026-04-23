package com.lokaleza.gudustokvel.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.lokaleza.gudustokvel.data.model.Profile
import com.lokaleza.gudustokvel.MainActivity
import kotlinx.coroutines.tasks.await
import com.lokaleza.gudustokvel.data.model.Stokvel
import com.lokaleza.gudustokvel.ui.notifications.NotificationsScreen
import com.lokaleza.gudustokvel.ui.theme.BackgroundDark
import com.lokaleza.gudustokvel.ui.theme.PlusJakartaSans
import com.lokaleza.gudustokvel.ui.theme.Primary
import com.lokaleza.gudustokvel.ui.theme.SurfaceDark
import com.lokaleza.gudustokvel.ui.theme.TextWhite
import com.lokaleza.gudustokvel.ui.theme.TextWhite40

data class BottomNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun MainScreen(
    stokvel: Stokvel,
    currentProfile: Profile,
    allProfiles: List<Profile>,
    isAdmin: Boolean,
    onContribute: () -> Unit,
    onRequestLoan: () -> Unit,
    onProfileSwitch: (Profile) -> Unit,
    onAddProfile: () -> Unit,
    onShareInvite: () -> Unit,
    onEditBankDetails: () -> Unit,
    onMemberApproval: () -> Unit = {},
    onViewEarnings: () -> Unit = {},
    onManageMembers: () -> Unit = {},
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showNotifications by remember { mutableStateOf(false) }
    var unreadCount by remember { mutableIntStateOf(0) }

    // Handle notification navigation
    val pendingNavigation = MainActivity.pendingNavigateTo.value
    LaunchedEffect(pendingNavigation) {
        pendingNavigation?.let { navigateTo ->
            when (navigateTo) {
                "home" -> selectedTab = 0
                "activity" -> selectedTab = 1
                "loans", "loans_admin" -> {
                    selectedTab = 2
                    // If loans_admin, we could set a flag to show admin tab
                }
                "profile" -> selectedTab = 3
                "notifications" -> showNotifications = true
            }
            // Clear the pending navigation
            MainActivity.pendingNavigateTo.value = null
        }
    }

    // Save FCM token to profile on app load
    LaunchedEffect(currentProfile.id) {
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isNotEmpty()) {
                FirebaseFirestore.getInstance()
                    .collection("profiles")
                    .document(currentProfile.id)
                    .update("fcmToken", token)
            }
        } catch (e: Exception) {
            // Silently fail - FCM token not critical for app function
        }
    }

    // Subscribe admin to FCM topic and listen for unread notifications
    LaunchedEffect(stokvel.id, isAdmin) {
        if (isAdmin) {
            // Subscribe to FCM topic for this stokvel
            FirebaseMessaging.getInstance()
                .subscribeToTopic("stokvel_${stokvel.id}_admin")

            // Listen for unread notification count
            FirebaseFirestore.getInstance()
                .collection("stokvels")
                .document(stokvel.id)
                .collection("notifications")
                .whereEqualTo("isRead", false)
                .addSnapshotListener { snapshot, _ ->
                    unreadCount = snapshot?.size() ?: 0
                }
        }
    }

    val navItems = listOf(
        BottomNavItem(
            label = "Home",
            selectedIcon = Icons.Filled.Home,
            unselectedIcon = Icons.Outlined.Home
        ),
        BottomNavItem(
            label = "Activity",
            selectedIcon = Icons.Outlined.Receipt,
            unselectedIcon = Icons.Outlined.Receipt
        ),
        BottomNavItem(
            label = "Loans",
            selectedIcon = Icons.Outlined.AccountBalance,
            unselectedIcon = Icons.Outlined.AccountBalance
        ),
        BottomNavItem(
            label = "Profile",
            selectedIcon = Icons.Filled.Person,
            unselectedIcon = Icons.Outlined.Person
        )
    )

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = BackgroundDark,
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceDark,
                contentColor = TextWhite,
                modifier = Modifier
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .navigationBarsPadding()
            ) {
                navItems.forEachIndexed { index, item ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        icon = {
                            Icon(
                                imageVector = if (selectedTab == index) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                modifier = Modifier.size(24.dp)
                            )
                        },
                        label = {
                            Text(
                                text = item.label,
                                fontFamily = PlusJakartaSans,
                                fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 12.sp
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Primary,
                            selectedTextColor = Primary,
                            unselectedIconColor = TextWhite40,
                            unselectedTextColor = TextWhite40,
                            indicatorColor = Primary.copy(alpha = 0.1f)
                        )
                    )
                }
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .background(BackgroundDark)
        ) {
            // Show notifications screen if open
            if (showNotifications) {
                NotificationsScreen(
                    stokvelId = stokvel.id,
                    onBack = { showNotifications = false }
                )
            } else {
                when (selectedTab) {
                    0 -> HomeTab(
                        stokvel = stokvel,
                        currentProfile = currentProfile,
                        unreadNotificationCount = if (isAdmin) unreadCount else 0,
                        onContribute = onContribute,
                        onGetLoan = { selectedTab = 2 }, // Navigate to Loans tab
                        onNotificationsClick = { showNotifications = true }
                    )
                    1 -> ActivityTab(
                        stokvelId = stokvel.id,
                        memberCount = stokvel.memberCount,
                        profileId = currentProfile.id,
                        isAdmin = isAdmin
                    )
                    2 -> LoansTab(
                        stokvelId = stokvel.id,
                        profileId = currentProfile.id,
                        memberName = "${currentProfile.displayName} ${currentProfile.surname}",
                        poolBalance = stokvel.poolBalance,
                        isAdmin = isAdmin,
                        adminSubaccountCode = stokvel.adminBankDetails?.subaccountCode,
                        onRequestLoan = onRequestLoan
                    )
                    3 -> ProfileTab(
                        stokvel = stokvel,
                        currentProfile = currentProfile,
                        allProfiles = allProfiles,
                        isAdmin = isAdmin,
                        onProfileSwitch = onProfileSwitch,
                        onAddProfile = onAddProfile,
                        onShareInvite = onShareInvite,
                        onEditBankDetails = onEditBankDetails,
                        onMemberApproval = onMemberApproval,
                        onViewEarnings = onViewEarnings,
                        onManageMembers = onManageMembers,
                        onLogout = onLogout
                    )
                }
            }
        }
    }
}
