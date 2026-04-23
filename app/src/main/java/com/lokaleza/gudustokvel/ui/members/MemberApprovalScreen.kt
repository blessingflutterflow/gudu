package com.lokaleza.gudustokvel.ui.members

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.lokaleza.gudustokvel.data.model.StokvelMember
import com.lokaleza.gudustokvel.ui.components.PrimaryButton
import com.lokaleza.gudustokvel.ui.components.SecondaryButton
import com.lokaleza.gudustokvel.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberApprovalScreen(
    stokvelId: String,
    stokvelName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingMembers by remember { mutableStateOf<List<Pair<StokvelMember, Profile?>>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var processingId by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val db = FirebaseFirestore.getInstance()

    // Load pending members
    LaunchedEffect(stokvelId) {
        db.collection("stokvels").document(stokvelId)
            .collection("members")
            .whereEqualTo("status", MemberStatus.PENDING.name)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    errorMessage = error.message
                    isLoading = false
                    return@addSnapshotListener
                }

                val members = snapshot?.documents?.mapNotNull { doc ->
                    doc.data?.let { StokvelMember.fromMap(it) }
                } ?: emptyList()

                // Fetch profile details for each pending member
                if (members.isEmpty()) {
                    pendingMembers = emptyList()
                    isLoading = false
                } else {
                    val results = mutableListOf<Pair<StokvelMember, Profile?>>()
                    var completed = 0

                    members.forEach { member ->
                        db.collection("profiles").document(member.profileId)
                            .get()
                            .addOnSuccessListener { profileDoc ->
                                val profile = if (profileDoc.exists()) {
                                    Profile.fromMap(profileDoc.data ?: emptyMap())
                                } else null
                                results.add(Pair(member, profile))
                                completed++
                                if (completed >= members.size) {
                                    pendingMembers = results.sortedBy { it.first.joinedAt }
                                    isLoading = false
                                }
                            }
                            .addOnFailureListener {
                                results.add(Pair(member, null))
                                completed++
                                if (completed >= members.size) {
                                    pendingMembers = results.sortedBy { it.first.joinedAt }
                                    isLoading = false
                                }
                            }
                    }
                }
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Pending Approvals",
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
        containerColor = BackgroundDark,
        snackbarHost = {
            successMessage?.let { msg ->
                Snackbar(
                    modifier = Modifier.padding(16.dp),
                    containerColor = SuccessGreen,
                    contentColor = TextWhite
                ) {
                    Text(msg, fontFamily = PlusJakartaSans)
                }
            }
            errorMessage?.let { msg ->
                Snackbar(
                    modifier = Modifier.padding(16.dp),
                    containerColor = ErrorRed,
                    contentColor = TextWhite
                ) {
                    Text(msg, fontFamily = PlusJakartaSans)
                }
            }
        }
    ) { padding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when {
                isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Primary)
                    }
                }
                pendingMembers.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .background(SurfaceDark, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = SuccessGreen,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No pending requests",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 18.sp,
                            color = TextWhite
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "All member requests have been processed",
                            fontFamily = PlusJakartaSans,
                            fontSize = 14.sp,
                            color = TextWhite40,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item { Spacer(modifier = Modifier.height(8.dp)) }

                        item {
                            Text(
                                text = "${pendingMembers.size} pending request${if (pendingMembers.size > 1) "s" else ""}",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = TextWhite40
                            )
                        }

                        items(pendingMembers) { (member, profile) ->
                            PendingMemberCard(
                                member = member,
                                profile = profile,
                                isProcessing = processingId == member.profileId,
                                onApprove = {
                                    processingId = member.profileId
                                    errorMessage = null
                                    successMessage = null

                                    // Approve member - update status in subcollection
                                    db.collection("stokvels").document(stokvelId)
                                        .collection("members").document(member.profileId)
                                        .update(
                                            mapOf(
                                                "status" to MemberStatus.ACTIVE.name,
                                                "approvedAt" to System.currentTimeMillis()
                                            )
                                        )
                                        .addOnSuccessListener {
                                            // Update stokvel member count
                                            db.collection("stokvels").document(stokvelId)
                                                .get()
                                                .addOnSuccessListener { stokvelDoc ->
                                                    val currentCount = (stokvelDoc.data?.get("memberCount") as? Number)?.toInt() ?: 0
                                                    db.collection("stokvels").document(stokvelId)
                                                        .update("memberCount", currentCount + 1)
                                                }

                                            // CRITICAL: Set the profile's stokvelId so user can access the stokvel
                                            db.collection("profiles").document(member.profileId)
                                                .update(
                                                    mapOf(
                                                        "stokvelId" to stokvelId,
                                                        "role" to "MEMBER"
                                                    )
                                                )
                                                .addOnSuccessListener {
                                                    android.util.Log.d("MemberApproval", "Successfully set stokvelId on profile ${member.profileId}")
                                                }
                                                .addOnFailureListener { e ->
                                                    android.util.Log.e("MemberApproval", "FAILED to set stokvelId on profile ${member.profileId}: ${e.message}")
                                                    // Show error to admin
                                                    errorMessage = "Warning: Member approved but profile update failed: ${e.message}"
                                                }

                                            // Also update the stokvel.members array
                                            db.collection("stokvels").document(stokvelId)
                                                .get()
                                                .addOnSuccessListener { stokvelDoc ->
                                                    @Suppress("UNCHECKED_CAST")
                                                    val membersArray = stokvelDoc.get("members") as? List<Map<String, Any>> ?: emptyList()

                                                    // Find and update the member in the array
                                                    val updatedMembers = membersArray.map { m ->
                                                        if (m["profileId"] == member.profileId) {
                                                            m.toMutableMap().apply {
                                                                put("status", MemberStatus.ACTIVE.name)
                                                                put("approvedAt", System.currentTimeMillis())
                                                            }
                                                        } else m
                                                    }

                                                    db.collection("stokvels").document(stokvelId)
                                                        .update("members", updatedMembers)
                                                }

                                            processingId = null
                                            successMessage = "${profile?.displayName ?: "Member"} approved!"
                                        }
                                        .addOnFailureListener { e ->
                                            processingId = null
                                            errorMessage = e.message ?: "Failed to approve"
                                        }
                                },
                                onReject = {
                                    processingId = member.profileId
                                    errorMessage = null
                                    successMessage = null

                                    // Reject member (set to REMOVED)
                                    db.collection("stokvels").document(stokvelId)
                                        .collection("members").document(member.profileId)
                                        .update(
                                            mapOf(
                                                "status" to MemberStatus.REMOVED.name,
                                                "removedAt" to System.currentTimeMillis()
                                            )
                                        )
                                        .addOnSuccessListener {
                                            // Clear stokvel from profile
                                            db.collection("profiles").document(member.profileId)
                                                .update("stokvelId", null)

                                            processingId = null
                                            successMessage = "Request rejected"
                                        }
                                        .addOnFailureListener { e ->
                                            processingId = null
                                            errorMessage = e.message ?: "Failed to reject"
                                        }
                                }
                            )
                        }

                        item { Spacer(modifier = Modifier.height(24.dp)) }
                    }
                }
            }
        }
    }

    // Clear messages after delay
    LaunchedEffect(successMessage, errorMessage) {
        if (successMessage != null || errorMessage != null) {
            kotlinx.coroutines.delay(3000)
            successMessage = null
            errorMessage = null
        }
    }
}

@Composable
private fun PendingMemberCard(
    member: StokvelMember,
    profile: Profile?,
    isProcessing: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    val displayName = profile?.displayName ?: "Unknown"
    val surname = profile?.surname ?: ""
    val initials = "${displayName.firstOrNull() ?: ""}${surname.firstOrNull() ?: ""}"

    // Format join date
    val joinedDate = remember(member.joinedAt) {
        val formatter = java.text.SimpleDateFormat("d MMM yyyy", java.util.Locale.getDefault())
        formatter.format(java.util.Date(member.joinedAt))
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, Primary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(Primary.copy(alpha = 0.2f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = Primary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$displayName $surname",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextWhite
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = TextWhite40,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Requested on $joinedDate",
                        fontFamily = PlusJakartaSans,
                        fontSize = 12.sp,
                        color = TextWhite40
                    )
                }
            }

            // Status badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Primary.copy(alpha = 0.15f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "Pending",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = Primary
                )
            }
        }

        // Action buttons
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SecondaryButton(
                text = if (isProcessing) "..." else "Reject",
                onClick = onReject,
                enabled = !isProcessing,
                modifier = Modifier.weight(1f)
            )
            PrimaryButton(
                text = if (isProcessing) "..." else "Approve",
                onClick = onApprove,
                enabled = !isProcessing,
                icon = Icons.Outlined.CheckCircle,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
