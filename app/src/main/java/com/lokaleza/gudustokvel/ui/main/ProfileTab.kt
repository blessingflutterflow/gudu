package com.lokaleza.gudustokvel.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.SwitchAccount
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.lokaleza.gudustokvel.data.model.ProfileRole
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokaleza.gudustokvel.data.model.Profile
import com.lokaleza.gudustokvel.data.model.Stokvel
import com.lokaleza.gudustokvel.ui.theme.BackgroundDark
import com.lokaleza.gudustokvel.ui.theme.ErrorRed
import com.lokaleza.gudustokvel.ui.theme.PlusJakartaSans
import com.lokaleza.gudustokvel.ui.theme.Primary
import com.lokaleza.gudustokvel.ui.theme.PrimaryDark
import com.lokaleza.gudustokvel.ui.theme.SuccessGreen
import com.lokaleza.gudustokvel.ui.theme.SurfaceDark
import com.lokaleza.gudustokvel.ui.theme.TextWhite
import com.lokaleza.gudustokvel.ui.theme.TextWhite10
import com.lokaleza.gudustokvel.ui.theme.TextWhite40
import com.lokaleza.gudustokvel.ui.theme.TextWhite5

@Composable
fun ProfileTab(
    stokvel: Stokvel,
    currentProfile: Profile,
    allProfiles: List<Profile>,
    isAdmin: Boolean,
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
    var showProfileSwitcher by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showManageAdmins by remember { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

    val isCreator = currentProfile.role == ProfileRole.CREATOR

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Profile",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                color = TextWhite
            )
        }

        // Current Profile Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Primary.copy(alpha = 0.15f),
                                PrimaryDark.copy(alpha = 0.05f)
                            )
                        )
                    )
                    .border(1.dp, Primary.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Avatar
                    Box(
                        modifier = Modifier
                            .size(60.dp)
                            .clip(CircleShape)
                            .background(
                                brush = Brush.radialGradient(
                                    colors = listOf(Primary, PrimaryDark)
                                )
                            )
                            .border(2.dp, Primary.copy(alpha = 0.3f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${currentProfile.displayName.firstOrNull() ?: ""}${currentProfile.surname.firstOrNull() ?: ""}",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = TextWhite
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${currentProfile.displayName} ${currentProfile.surname}",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = TextWhite
                        )
                        Text(
                            text = "Active Profile",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = Primary
                        )
                    }
                }

                // Profile Stats
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProfileStatItem(
                        icon = Icons.Outlined.TrendingUp,
                        label = "Contributed",
                        value = "R ${String.format("%,.0f", currentProfile.stats.totalContributed)}",
                        modifier = Modifier.weight(1f)
                    )
                    ProfileStatItem(
                        icon = Icons.Outlined.Payments,
                        label = "Outstanding",
                        value = "R ${String.format("%,.0f", currentProfile.stats.outstandingDebt)}",
                        modifier = Modifier.weight(1f)
                    )
                }

                // Interest Earned (clickable to view earnings history)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SuccessGreen.copy(alpha = 0.1f))
                        .clickable(onClick = onViewEarnings)
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TrendingUp,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Interest Earned",
                            fontFamily = PlusJakartaSans,
                            fontSize = 10.sp,
                            color = TextWhite40
                        )
                        Text(
                            text = "R ${String.format("%,.2f", currentProfile.interestEarned)}",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = SuccessGreen
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = "View earnings",
                        tint = SuccessGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Switch Profile Button
                if (allProfiles.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(TextWhite10)
                            .clickable { showProfileSwitcher = true }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SwitchAccount,
                            contentDescription = null,
                            tint = TextWhite,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text(
                            text = "Switch Profile",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = TextWhite
                        )
                    }
                }
            }
        }

        // Stokvel Info Card (Vuka Container)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceDark)
                    .border(1.dp, TextWhite5, RoundedCornerShape(16.dp))
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Stokvel",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = TextWhite40
                        )
                        Text(
                            text = stokvel.name,
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = TextWhite
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Primary.copy(alpha = 0.1f))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Group,
                            contentDescription = null,
                            tint = Primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${stokvel.memberCount}",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = Primary
                        )
                    }
                }

                // Invite Code Section
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(BackgroundDark)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Invite Code",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                            color = TextWhite40
                        )
                        Text(
                            text = stokvel.inviteCode,
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            letterSpacing = 2.sp,
                            color = Primary
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Copy button
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(TextWhite10)
                                .clickable {
                                    clipboardManager.setText(AnnotatedString(stokvel.inviteCode))
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy",
                                tint = TextWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Share button
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Primary)
                                .clickable(onClick = onShareInvite),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ArrowOutward,
                                contentDescription = "Share",
                                tint = TextWhite,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Admin Bank Details Section (only visible to admins)
        if (isAdmin) {
            item {
                val bankDetails = stokvel.adminBankDetails
                // Bank details are valid if we have a subaccount code (means Paystack setup succeeded)
                val hasBankDetails = bankDetails != null && bankDetails.subaccountCode.isNotEmpty()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (hasBankDetails) SurfaceDark
                            else ErrorRed.copy(alpha = 0.1f)
                        )
                        .border(
                            1.dp,
                            if (hasBankDetails) TextWhite5 else ErrorRed.copy(alpha = 0.2f),
                            RoundedCornerShape(16.dp)
                        )
                        .clickable(onClick = onEditBankDetails)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(
                                    if (hasBankDetails) Primary.copy(alpha = 0.15f)
                                    else ErrorRed.copy(alpha = 0.15f),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (hasBankDetails) Icons.Outlined.AccountBalance
                                else Icons.Outlined.Warning,
                                contentDescription = null,
                                tint = if (hasBankDetails) Primary else ErrorRed,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Column {
                            Text(
                                text = "Bank Details",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                color = TextWhite
                            )
                            if (hasBankDetails) {
                                Text(
                                    text = "${bankDetails!!.bankName} - ****${bankDetails.accountNumber.takeLast(4)}",
                                    fontFamily = PlusJakartaSans,
                                    fontSize = 12.sp,
                                    color = TextWhite40
                                )
                            } else {
                                Text(
                                    text = "Required for loan interest payouts",
                                    fontFamily = PlusJakartaSans,
                                    fontSize = 12.sp,
                                    color = ErrorRed
                                )
                            }
                        }
                    }

                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = "Edit",
                        tint = if (hasBankDetails) TextWhite40 else ErrorRed,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Pending Member Approvals (only for admin when stokvel requires approval)
        if (isAdmin && stokvel.requiresApproval) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceDark)
                        .border(1.dp, Primary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onMemberApproval)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(Primary.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Group,
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Pending Approvals",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                color = TextWhite
                            )
                            Text(
                                text = "Review and approve member requests",
                                fontFamily = PlusJakartaSans,
                                fontSize = 12.sp,
                                color = TextWhite40
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = TextWhite40,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Manage Members Option (for all admins)
        if (isAdmin) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceDark)
                        .border(1.dp, Primary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .clickable(onClick = onManageMembers)
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(Primary.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Manage Members",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                color = TextWhite
                            )
                            Text(
                                text = "View earnings and manage stokvel members",
                                fontFamily = PlusJakartaSans,
                                fontSize = 12.sp,
                                color = TextWhite40
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = TextWhite40,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Manage Admins Option (only for CREATOR)
        if (isCreator) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SurfaceDark)
                        .border(1.dp, Primary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .clickable { showManageAdmins = true }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(Primary.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AdminPanelSettings,
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Manage Admins",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                color = TextWhite
                            )
                            Text(
                                text = "Appoint or remove stokvel administrators",
                                fontFamily = PlusJakartaSans,
                                fontSize = 12.sp,
                                color = TextWhite40
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = TextWhite40,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Add Profile Option
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceDark)
                    .border(1.dp, TextWhite5, RoundedCornerShape(16.dp))
                    .clickable(onClick = onAddProfile)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(Primary.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = "Add Profile",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = TextWhite
                    )
                    Text(
                        text = "Create another profile for this stokvel",
                        fontFamily = PlusJakartaSans,
                        fontSize = 12.sp,
                        color = TextWhite40
                    )
                }
            }
        }

        // Logout
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ErrorRed.copy(alpha = 0.1f))
                    .border(1.dp, ErrorRed.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                    .clickable { showLogoutDialog = true }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(ErrorRed.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Logout,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = "Sign Out",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                    color = ErrorRed
                )
            }
        }

        item {
            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    // Profile Switcher Dialog
    if (showProfileSwitcher) {
        ProfileSwitcherDialog(
            profiles = allProfiles,
            currentProfileId = currentProfile.id,
            onProfileSelected = { profile ->
                showProfileSwitcher = false
                onProfileSwitch(profile)
            },
            onDismiss = { showProfileSwitcher = false }
        )
    }

    // Logout Confirmation Dialog
    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            containerColor = SurfaceDark,
            title = {
                Text(
                    text = "Sign Out",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to sign out?",
                    fontFamily = PlusJakartaSans,
                    color = TextWhite40
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showLogoutDialog = false
                    onLogout()
                }) {
                    Text(
                        text = "Sign Out",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        color = ErrorRed
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text(
                        text = "Cancel",
                        fontFamily = PlusJakartaSans,
                        color = TextWhite40
                    )
                }
            }
        )
    }

    // Manage Admins Dialog
    if (showManageAdmins) {
        ManageAdminsDialog(
            stokvelId = stokvel.id,
            onDismiss = { showManageAdmins = false }
        )
    }
}

@Composable
private fun ProfileStatItem(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(TextWhite10)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Primary,
            modifier = Modifier.size(18.dp)
        )
        Column {
            Text(
                text = label,
                fontFamily = PlusJakartaSans,
                fontSize = 10.sp,
                color = TextWhite40
            )
            Text(
                text = value,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = TextWhite
            )
        }
    }
}

@Composable
private fun ProfileSwitcherDialog(
    profiles: List<Profile>,
    currentProfileId: String,
    onProfileSelected: (Profile) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Text(
                text = "Switch Profile",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                color = TextWhite
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                profiles.forEach { profile ->
                    val isSelected = profile.id == currentProfileId

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) Primary.copy(alpha = 0.15f)
                                else BackgroundDark
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) Primary else TextWhite10,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onProfileSelected(profile) }
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    if (isSelected) Primary else TextWhite10,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${profile.displayName.firstOrNull() ?: ""}${profile.surname.firstOrNull() ?: ""}",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextWhite
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${profile.displayName} ${profile.surname}",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.SemiBold,
                                color = TextWhite
                            )
                            Text(
                                text = "R ${String.format("%,.0f", profile.stats.totalContributed)} contributed",
                                fontFamily = PlusJakartaSans,
                                fontSize = 12.sp,
                                color = TextWhite40
                            )
                        }

                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = Primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancel",
                    fontFamily = PlusJakartaSans,
                    color = TextWhite40
                )
            }
        }
    )
}

@Composable
private fun ManageAdminsDialog(
    stokvelId: String,
    onDismiss: () -> Unit
) {
    var members by remember { mutableStateOf<List<Profile>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var updatingId by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val db = FirebaseFirestore.getInstance()

    // Load all members - fetch profiles directly from members subcollection
    androidx.compose.runtime.LaunchedEffect(stokvelId) {
        isLoading = true
        errorMessage = null

        try {
            db.collection("stokvels").document(stokvelId)
                .collection("members")
                .addSnapshotListener { memberSnapshot, memberError ->
                    if (memberError != null) {
                        errorMessage = "Failed to load members: ${memberError.message}"
                        isLoading = false
                        return@addSnapshotListener
                    }

                    if (memberSnapshot == null || memberSnapshot.isEmpty) {
                        members = emptyList()
                        isLoading = false
                        return@addSnapshotListener
                    }

                    val profileIds = memberSnapshot.documents.mapNotNull { it.id }

                    // Fetch each profile individually to avoid whereIn limitations
                    val fetchedProfiles = mutableListOf<Profile>()
                    var completedFetches = 0

                    profileIds.forEach { profileId ->
                        db.collection("profiles").document(profileId)
                            .get()
                            .addOnSuccessListener { profileDoc ->
                                if (profileDoc.exists()) {
                                    try {
                                        val profile = Profile.fromMap(profileDoc.data ?: emptyMap())
                                        fetchedProfiles.add(profile)
                                    } catch (e: Exception) {
                                        // Skip invalid profiles
                                    }
                                }
                                completedFetches++
                                if (completedFetches >= profileIds.size) {
                                    members = fetchedProfiles.sortedBy {
                                        when (it.role) {
                                            ProfileRole.CREATOR -> 0
                                            ProfileRole.ADMIN -> 1
                                            ProfileRole.MEMBER -> 2
                                        }
                                    }
                                    isLoading = false
                                }
                            }
                            .addOnFailureListener {
                                completedFetches++
                                if (completedFetches >= profileIds.size) {
                                    members = fetchedProfiles.sortedBy {
                                        when (it.role) {
                                            ProfileRole.CREATOR -> 0
                                            ProfileRole.ADMIN -> 1
                                            ProfileRole.MEMBER -> 2
                                        }
                                    }
                                    isLoading = false
                                }
                            }
                    }
                }
        } catch (e: Exception) {
            errorMessage = "Error: ${e.message}"
            isLoading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Column {
                Text(
                    text = "Manage Admins",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite
                )
                Text(
                    text = "Appoint members as admins",
                    fontFamily = PlusJakartaSans,
                    fontSize = 12.sp,
                    color = TextWhite40
                )
            }
        },
        text = {
            Column {
                // Show error message if any
                errorMessage?.let { error ->
                    Text(
                        text = error,
                        fontFamily = PlusJakartaSans,
                        fontSize = 12.sp,
                        color = ErrorRed,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                if (isLoading) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Primary)
                    }
                } else if (members.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No members found",
                            fontFamily = PlusJakartaSans,
                            color = TextWhite40
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(400.dp)
                    ) {
                        items(members.size) { index ->
                            val profile = members[index]
                            val isCreator = profile.role == ProfileRole.CREATOR
                            val isAdmin = profile.role == ProfileRole.ADMIN
                            val isUpdating = updatingId == profile.id

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        when {
                                            isCreator -> Primary.copy(alpha = 0.15f)
                                            isAdmin -> SuccessGreen.copy(alpha = 0.1f)
                                            else -> BackgroundDark
                                        }
                                    )
                                    .border(
                                        1.dp,
                                        when {
                                            isCreator -> Primary.copy(alpha = 0.3f)
                                            isAdmin -> SuccessGreen.copy(alpha = 0.3f)
                                            else -> TextWhite10
                                        },
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Avatar
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .background(
                                            when {
                                                isCreator -> Primary
                                                isAdmin -> SuccessGreen
                                                else -> TextWhite10
                                            },
                                            CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${profile.displayName.firstOrNull() ?: ""}${profile.surname.firstOrNull() ?: ""}",
                                        fontFamily = PlusJakartaSans,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = TextWhite
                                    )
                                }

                                // Name and Role
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${profile.displayName} ${profile.surname}",
                                        fontFamily = PlusJakartaSans,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = TextWhite
                                    )
                                    Text(
                                        text = when (profile.role) {
                                            ProfileRole.CREATOR -> "Creator"
                                            ProfileRole.ADMIN -> "Admin"
                                            ProfileRole.MEMBER -> "Member"
                                        },
                                        fontFamily = PlusJakartaSans,
                                        fontSize = 12.sp,
                                        color = when {
                                            isCreator -> Primary
                                            isAdmin -> SuccessGreen
                                            else -> TextWhite40
                                        }
                                    )
                                }

                                // Action button (not for CREATOR)
                                if (!isCreator) {
                                    if (isUpdating) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(24.dp),
                                            color = Primary,
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isAdmin) ErrorRed.copy(alpha = 0.15f)
                                                    else SuccessGreen.copy(alpha = 0.15f)
                                                )
                                                .clickable {
                                                    updatingId = profile.id
                                                    errorMessage = null
                                                    val newRole = if (isAdmin) ProfileRole.MEMBER else ProfileRole.ADMIN

                                                    // Update profile role in profiles collection
                                                    db.collection("profiles")
                                                        .document(profile.id)
                                                        .update("role", newRole.name)
                                                        .addOnSuccessListener {
                                                            // Also update role in stokvel members subcollection
                                                            db.collection("stokvels")
                                                                .document(stokvelId)
                                                                .collection("members")
                                                                .document(profile.id)
                                                                .update("role", newRole.name)
                                                                .addOnCompleteListener {
                                                                    // Refresh the list
                                                                    val updatedMembers = members.map {
                                                                        if (it.id == profile.id) it.copy(role = newRole) else it
                                                                    }.sortedBy { p ->
                                                                        when (p.role) {
                                                                            ProfileRole.CREATOR -> 0
                                                                            ProfileRole.ADMIN -> 1
                                                                            ProfileRole.MEMBER -> 2
                                                                        }
                                                                    }
                                                                    members = updatedMembers
                                                                    updatingId = null
                                                                }
                                                        }
                                                        .addOnFailureListener { e ->
                                                            errorMessage = "Failed to update: ${e.message}"
                                                            updatingId = null
                                                        }
                                                }
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = if (isAdmin) "Remove" else "Make Admin",
                                                fontFamily = PlusJakartaSans,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = if (isAdmin) ErrorRed else SuccessGreen
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Done",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    color = Primary
                )
            }
        }
    )
}
