package com.lokaleza.gudustokvel.ui.members

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.lokaleza.gudustokvel.data.model.MemberStatus
import com.lokaleza.gudustokvel.data.model.Profile
import com.lokaleza.gudustokvel.data.model.ProfileRole
import com.lokaleza.gudustokvel.data.model.StokvelMember
import com.lokaleza.gudustokvel.ui.theme.*

data class MemberWithProfile(
    val member: StokvelMember,
    val profile: Profile
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageMembersScreen(
    stokvelId: String,
    stokvelName: String,
    currentProfileId: String,
    onViewMemberEarnings: (profileId: String, profileName: String, totalEarned: Double) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var members by remember { mutableStateOf<List<MemberWithProfile>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var removingId by remember { mutableStateOf<String?>(null) }
    var showRemoveDialog by remember { mutableStateOf<MemberWithProfile?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    val db = FirebaseFirestore.getInstance()

    // Load active members with their profiles
    LaunchedEffect(stokvelId) {
        db.collection("stokvels").document(stokvelId)
            .collection("members")
            .whereEqualTo("status", MemberStatus.ACTIVE.name)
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

                val memberDocs = memberSnapshot.documents.mapNotNull { doc ->
                    doc.data?.let { StokvelMember.fromMap(it) }
                }

                val fetchedMembers = mutableListOf<MemberWithProfile>()
                var completedFetches = 0

                memberDocs.forEach { member ->
                    db.collection("profiles").document(member.profileId)
                        .get()
                        .addOnSuccessListener { profileDoc ->
                            if (profileDoc.exists()) {
                                try {
                                    val profile = Profile.fromMap(profileDoc.data ?: emptyMap())
                                    fetchedMembers.add(MemberWithProfile(member, profile))
                                } catch (_: Exception) { }
                            }
                            completedFetches++
                            if (completedFetches >= memberDocs.size) {
                                members = fetchedMembers.sortedBy {
                                    when (it.profile.role) {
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
                            if (completedFetches >= memberDocs.size) {
                                members = fetchedMembers.sortedBy {
                                    when (it.profile.role) {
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
    }

    // Clear success message after delay
    LaunchedEffect(successMessage) {
        if (successMessage != null) {
            kotlinx.coroutines.delay(3000)
            successMessage = null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Manage Members",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stokvelName,
                            fontFamily = PlusJakartaSans,
                            fontSize = 12.sp,
                            color = TextWhite40
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = BackgroundDark,
                    titleContentColor = TextWhite,
                    navigationIconContentColor = TextWhite
                )
            )
        },
        containerColor = BackgroundDark
    ) { padding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(modifier = Modifier.height(4.dp)) }

            // Success message
            if (successMessage != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(SuccessGreen.copy(alpha = 0.1f))
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = successMessage ?: "",
                            fontFamily = PlusJakartaSans,
                            fontSize = 14.sp,
                            color = SuccessGreen
                        )
                    }
                }
            }

            // Error message
            if (errorMessage != null) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(ErrorRed.copy(alpha = 0.1f))
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Warning,
                            contentDescription = null,
                            tint = ErrorRed,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = errorMessage ?: "",
                            fontFamily = PlusJakartaSans,
                            fontSize = 14.sp,
                            color = ErrorRed
                        )
                    }
                }
            }

            // Info card
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Primary.copy(alpha = 0.1f))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = Primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Tap a member to view their earnings history. Use the remove button to remove members from the stokvel.",
                        fontFamily = PlusJakartaSans,
                        fontSize = 12.sp,
                        color = TextWhite,
                        lineHeight = 18.sp
                    )
                }
            }

            // Member count
            item {
                Text(
                    text = "${members.size} Active Members",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextWhite
                )
            }

            when {
                isLoading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Primary)
                        }
                    }
                }
                members.isEmpty() -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .background(SurfaceDark, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Group,
                                    contentDescription = null,
                                    tint = TextWhite40,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                text = "No active members",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Medium,
                                fontSize = 16.sp,
                                color = TextWhite40
                            )
                        }
                    }
                }
                else -> {
                    items(members, key = { it.profile.id }) { memberWithProfile ->
                        MemberCard(
                            memberWithProfile = memberWithProfile,
                            isCurrentUser = memberWithProfile.profile.id == currentProfileId,
                            isRemoving = removingId == memberWithProfile.profile.id,
                            onViewEarnings = {
                                val profile = memberWithProfile.profile
                                onViewMemberEarnings(
                                    profile.id,
                                    "${profile.displayName} ${profile.surname}",
                                    profile.interestEarned
                                )
                            },
                            onRemove = {
                                showRemoveDialog = memberWithProfile
                            }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }

    // Remove Member Confirmation Dialog
    showRemoveDialog?.let { memberToRemove ->
        val profileName = "${memberToRemove.profile.displayName} ${memberToRemove.profile.surname}"

        AlertDialog(
            onDismissRequest = { showRemoveDialog = null },
            containerColor = SurfaceDark,
            title = {
                Text(
                    text = "Remove Member",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Are you sure you want to remove $profileName from the stokvel?",
                        fontFamily = PlusJakartaSans,
                        color = TextWhite
                    )
                    Text(
                        text = "This will revoke their access. Outstanding loans must still be repaid. Historical records will be preserved.",
                        fontFamily = PlusJakartaSans,
                        fontSize = 12.sp,
                        color = TextWhite40,
                        lineHeight = 18.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val profileId = memberToRemove.profile.id
                        showRemoveDialog = null
                        removingId = profileId
                        errorMessage = null

                        // Remove member: set status to REMOVED, clear stokvelId
                        db.collection("stokvels").document(stokvelId)
                            .collection("members")
                            .document(profileId)
                            .update(
                                mapOf(
                                    "status" to MemberStatus.REMOVED.name,
                                    "removedAt" to System.currentTimeMillis()
                                )
                            )
                            .addOnSuccessListener {
                                // Decrement memberCount
                                db.collection("stokvels").document(stokvelId)
                                    .get()
                                    .addOnSuccessListener { stokvelDoc ->
                                        val currentCount = (stokvelDoc.data?.get("memberCount") as? Number)?.toInt() ?: 1
                                        db.collection("stokvels").document(stokvelId)
                                            .update(
                                                mapOf(
                                                    "memberCount" to (currentCount - 1).coerceAtLeast(0),
                                                    "updatedAt" to System.currentTimeMillis()
                                                )
                                            )
                                    }

                                // Clear stokvelId from profile
                                db.collection("profiles").document(profileId)
                                    .update(
                                        mapOf(
                                            "stokvelId" to null,
                                            "role" to ProfileRole.MEMBER.name
                                        )
                                    )
                                    .addOnSuccessListener {
                                        removingId = null
                                        successMessage = "$profileName has been removed"
                                        // The snapshot listener will auto-refresh the list
                                    }
                                    .addOnFailureListener { e ->
                                        removingId = null
                                        errorMessage = "Failed to update profile: ${e.message}"
                                    }
                            }
                            .addOnFailureListener { e ->
                                removingId = null
                                errorMessage = "Failed to remove member: ${e.message}"
                            }
                    }
                ) {
                    Text(
                        text = "Remove",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        color = ErrorRed
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveDialog = null }) {
                    Text(
                        text = "Cancel",
                        fontFamily = PlusJakartaSans,
                        color = TextWhite40
                    )
                }
            }
        )
    }
}

@Composable
private fun MemberCard(
    memberWithProfile: MemberWithProfile,
    isCurrentUser: Boolean,
    isRemoving: Boolean,
    onViewEarnings: () -> Unit,
    onRemove: () -> Unit
) {
    val profile = memberWithProfile.profile
    val isCreator = profile.role == ProfileRole.CREATOR
    val isAdmin = profile.role == ProfileRole.ADMIN

    val roleColor = when {
        isCreator -> Primary
        isAdmin -> SuccessGreen
        else -> TextWhite40
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, TextWhite5, RoundedCornerShape(16.dp))
            .clickable(onClick = onViewEarnings)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top row: Avatar, Name, Role
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            isCreator -> Primary
                            isAdmin -> SuccessGreen
                            else -> TextWhite10
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "${profile.displayName.firstOrNull() ?: ""}${profile.surname.firstOrNull() ?: ""}",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextWhite
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${profile.displayName} ${profile.surname}",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = TextWhite
                    )
                    if (isCurrentUser) {
                        Text(
                            text = "(You)",
                            fontFamily = PlusJakartaSans,
                            fontSize = 12.sp,
                            color = TextWhite40
                        )
                    }
                }
                Text(
                    text = when (profile.role) {
                        ProfileRole.CREATOR -> "Creator"
                        ProfileRole.ADMIN -> "Admin"
                        ProfileRole.MEMBER -> "Member"
                    },
                    fontFamily = PlusJakartaSans,
                    fontSize = 12.sp,
                    color = roleColor
                )
            }

            // Chevron to indicate clickable
            Icon(
                imageVector = Icons.Outlined.ChevronRight,
                contentDescription = "View earnings",
                tint = TextWhite40,
                modifier = Modifier.size(20.dp)
            )
        }

        // Stats row: Contributed, Outstanding, Interest Earned
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MemberStatChip(
                label = "Contributed",
                value = "R ${String.format("%,.0f", profile.stats.totalContributed)}",
                modifier = Modifier.weight(1f)
            )
            MemberStatChip(
                label = "Debt",
                value = "R ${String.format("%,.0f", profile.stats.outstandingDebt)}",
                modifier = Modifier.weight(1f)
            )
            MemberStatChip(
                label = "Earned",
                value = "R ${String.format("%,.2f", profile.interestEarned)}",
                valueColor = SuccessGreen,
                modifier = Modifier.weight(1f)
            )
        }

        // Remove button (not for CREATOR and not for self)
        if (!isCreator && !isCurrentUser) {
            if (isRemoving) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        color = ErrorRed,
                        strokeWidth = 2.dp
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(ErrorRed.copy(alpha = 0.1f))
                        .clickable(onClick = onRemove)
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonRemove,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.size(8.dp))
                    Text(
                        text = "Remove from Stokvel",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                        color = ErrorRed
                    )
                }
            }
        }
    }
}

@Composable
private fun MemberStatChip(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = TextWhite,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(BackgroundDark)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontFamily = PlusJakartaSans,
            fontSize = 10.sp,
            color = TextWhite40,
            textAlign = TextAlign.Center
        )
        Text(
            text = value,
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = valueColor,
            textAlign = TextAlign.Center
        )
    }
}
