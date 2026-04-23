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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Schedule
import com.lokaleza.gudustokvel.data.model.Loan
import com.lokaleza.gudustokvel.data.model.LoanStatus
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.lokaleza.gudustokvel.ui.theme.BackgroundDark
import com.lokaleza.gudustokvel.ui.theme.ErrorRed
import com.lokaleza.gudustokvel.ui.theme.PlusJakartaSans
import com.lokaleza.gudustokvel.ui.theme.Primary
import com.lokaleza.gudustokvel.ui.theme.SuccessGreen
import com.lokaleza.gudustokvel.ui.theme.SurfaceDark
import com.lokaleza.gudustokvel.ui.theme.TextWhite
import com.lokaleza.gudustokvel.ui.theme.TextWhite10
import com.lokaleza.gudustokvel.ui.theme.TextWhite40
import com.lokaleza.gudustokvel.ui.theme.TextWhite5
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Transaction(
    val id: String,
    val type: TransactionType,
    val amount: Double,
    val status: String,
    val profileId: String,
    val userId: String,
    val createdAt: Date
)

enum class TransactionType {
    CONTRIBUTION, LOAN_DISBURSEMENT, LOAN_REPAYMENT
}

data class Member(
    val id: String,
    val displayName: String,
    val surname: String,
    val totalContributed: Double
)

// Helper function to process contribution snapshots
private fun processContributionSnapshot(
    snapshot: com.google.firebase.firestore.QuerySnapshot?,
    error: com.google.firebase.firestore.FirebaseFirestoreException?,
    callback: (List<Transaction>, Boolean) -> Unit
) {
    if (error != null) {
        callback(emptyList(), false)
        return
    }

    val contributionList = snapshot?.documents?.mapNotNull { doc ->
        try {
            // Handle createdAt as either Long or Firestore Timestamp
            val createdAtValue = doc.get("createdAt")
            val createdAtDate = when (createdAtValue) {
                is Number -> Date(createdAtValue.toLong())
                is com.google.firebase.Timestamp -> createdAtValue.toDate()
                else -> Date()
            }

            Transaction(
                id = doc.id,
                type = TransactionType.CONTRIBUTION,
                amount = (doc.getDouble("amount") ?: 0.0),
                status = doc.getString("status") ?: "pending",
                profileId = doc.getString("profileId") ?: "",
                userId = doc.getString("userId") ?: "",
                createdAt = createdAtDate
            )
        } catch (e: Exception) {
            null
        }
    } ?: emptyList()

    callback(contributionList, false)
}

@Composable
fun ActivityTab(
    stokvelId: String,
    memberCount: Int,
    profileId: String,
    isAdmin: Boolean,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Transactions", "Members", "Loans")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
    ) {
        // Header
        Text(
            text = "Activity",
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            color = TextWhite,
            modifier = Modifier.padding(24.dp)
        )

        // Tab Row
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = BackgroundDark,
            contentColor = TextWhite,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = Primary
                )
            },
            divider = {}
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            fontFamily = PlusJakartaSans,
                            fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                            color = if (selectedTab == index) Primary else TextWhite40
                        )
                    }
                )
            }
        }

        // Content
        when (selectedTab) {
            0 -> TransactionsContent(
                stokvelId = stokvelId,
                profileId = profileId,
                isAdmin = isAdmin
            )
            1 -> MembersContent(stokvelId = stokvelId, memberCount = memberCount)
            2 -> LoansContent(
                stokvelId = stokvelId,
                profileId = profileId,
                isAdmin = isAdmin
            )
        }
    }
}

// Data class for member info lookup
private data class MemberInfo(
    val profileId: String,
    val userId: String,
    val displayName: String,
    val surname: String
)

@Composable
private fun TransactionsContent(
    stokvelId: String,
    profileId: String,
    isAdmin: Boolean
) {
    var transactions by remember { mutableStateOf<List<Transaction>>(emptyList()) }
    var memberInfoMap by remember { mutableStateOf<Map<String, MemberInfo>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    var filterType by remember { mutableStateOf<TransactionType?>(null) }

    // Load members from stokvel document's members array (not subcollection)
    LaunchedEffect(stokvelId) {
        val db = FirebaseFirestore.getInstance()

        // Load stokvel document to get members array
        db.collection("stokvels").document(stokvelId)
            .addSnapshotListener { stokvelSnapshot, _ ->
                if (stokvelSnapshot == null || !stokvelSnapshot.exists()) return@addSnapshotListener

                // Get members array from stokvel document
                @Suppress("UNCHECKED_CAST")
                val membersArray = stokvelSnapshot.get("members") as? List<Map<String, Any>> ?: emptyList()

                val memberUserIdMap = membersArray.mapNotNull { memberMap ->
                    val membProfileId = memberMap["profileId"] as? String ?: ""
                    val membUserId = memberMap["userId"] as? String ?: ""
                    if (membProfileId.isNotEmpty()) membProfileId to membUserId else null
                }.toMap()

                val profileIds = memberUserIdMap.keys.toList()
                if (profileIds.isEmpty()) {
                    memberInfoMap = emptyMap()
                    return@addSnapshotListener
                }

                // Query profiles in batches if more than 10 (Firestore whereIn limit)
                val profileBatches = profileIds.chunked(10)
                val allMemberInfo = mutableMapOf<String, MemberInfo>()

                profileBatches.forEachIndexed { batchIndex, batchIds ->
                    db.collection("profiles")
                        .whereIn("id", batchIds)
                        .addSnapshotListener { profileSnapshot, _ ->
                            profileSnapshot?.documents?.forEach { doc ->
                                try {
                                    val profId = doc.getString("id") ?: doc.id
                                    val profUserId = doc.getString("userId") ?: memberUserIdMap[profId] ?: ""
                                    val info = MemberInfo(
                                        profileId = profId,
                                        userId = profUserId,
                                        displayName = doc.getString("displayName") ?: "Unknown",
                                        surname = doc.getString("surname") ?: ""
                                    )
                                    allMemberInfo[profId] = info
                                } catch (e: Exception) {
                                    // Skip invalid entries
                                }
                            }
                            // Update map after processing
                            memberInfoMap = allMemberInfo.toMap()
                        }
                }
            }
    }

    // Track user's profile IDs for multi-profile activity view
    var userProfileIds by remember { mutableStateOf<List<String>>(listOf(profileId)) }

    // Find all profiles belonging to current user from stokvel members
    LaunchedEffect(stokvelId, profileId) {
        if (!isAdmin) {
            val db = FirebaseFirestore.getInstance()
            db.collection("stokvels").document(stokvelId)
                .addSnapshotListener { stokvelSnapshot, _ ->
                    if (stokvelSnapshot == null || !stokvelSnapshot.exists()) return@addSnapshotListener

                    // Get current profile's userId first
                    db.collection("profiles").document(profileId)
                        .get()
                        .addOnSuccessListener { profileDoc ->
                            val currentUserId = profileDoc.getString("userId") ?: return@addOnSuccessListener

                            // Get all profileIds for this userId from stokvel members
                            @Suppress("UNCHECKED_CAST")
                            val membersArray = stokvelSnapshot.get("members") as? List<Map<String, Any>> ?: emptyList()

                            val profileIdsForUser = membersArray
                                .filter { (it["userId"] as? String) == currentUserId }
                                .mapNotNull { it["profileId"] as? String }

                            if (profileIdsForUser.isNotEmpty()) {
                                userProfileIds = profileIdsForUser
                            }
                        }
                }
        }
    }

    // Load transactions from Firestore
    LaunchedEffect(stokvelId, userProfileIds, isAdmin) {
        val db = FirebaseFirestore.getInstance()

        // Build query - filter by user's profile IDs for regular users
        val baseQuery = db.collection("stokvels").document(stokvelId)
            .collection("contributions")

        if (isAdmin) {
            // Admin sees all contributions
            baseQuery.orderBy("createdAt", Query.Direction.DESCENDING).limit(50)
                .addSnapshotListener { snapshot, error ->
                    processContributionSnapshot(snapshot, error) { list, loading ->
                        transactions = list
                        isLoading = loading
                    }
                }
        } else {
            // Regular user sees all their profiles' contributions
            if (userProfileIds.size == 1) {
                // Single profile - use simple query
                baseQuery
                    .whereEqualTo("profileId", userProfileIds.first())
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(50)
                    .addSnapshotListener { snapshot, error ->
                        processContributionSnapshot(snapshot, error) { list, loading ->
                            transactions = list
                            isLoading = loading
                        }
                    }
            } else {
                // Multiple profiles - use whereIn
                baseQuery
                    .whereIn("profileId", userProfileIds.take(10)) // Firestore whereIn limit
                    .orderBy("createdAt", Query.Direction.DESCENDING)
                    .limit(50)
                    .addSnapshotListener { snapshot, error ->
                        processContributionSnapshot(snapshot, error) { list, loading ->
                            transactions = list
                            isLoading = loading
                        }
                    }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Filter chips
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = filterType == null,
                onClick = { filterType = null },
                label = { Text("All", fontFamily = PlusJakartaSans) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Primary.copy(alpha = 0.2f),
                    selectedLabelColor = Primary
                )
            )
            FilterChip(
                selected = filterType == TransactionType.CONTRIBUTION,
                onClick = { filterType = TransactionType.CONTRIBUTION },
                label = { Text("Contributions", fontFamily = PlusJakartaSans) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = SuccessGreen.copy(alpha = 0.2f),
                    selectedLabelColor = SuccessGreen
                )
            )
            FilterChip(
                selected = filterType == TransactionType.LOAN_REPAYMENT,
                onClick = { filterType = TransactionType.LOAN_REPAYMENT },
                label = { Text("Repayments", fontFamily = PlusJakartaSans) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = Primary.copy(alpha = 0.2f),
                    selectedLabelColor = Primary
                )
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Primary)
            }
        } else if (transactions.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Receipt,
                message = "No transactions yet"
            )
        } else {
            val filteredTransactions = if (filterType != null) {
                transactions.filter { it.type == filterType }
            } else {
                transactions
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredTransactions) { transaction ->
                    TransactionItem(
                        transaction = transaction,
                        memberInfoMap = memberInfoMap,
                        isAdmin = isAdmin
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(100.dp))
                }
            }
        }
    }
}

@Composable
private fun TransactionItem(
    transaction: Transaction,
    memberInfoMap: Map<String, MemberInfo>,
    isAdmin: Boolean
) {
    val (icon, iconColor, prefix) = when (transaction.type) {
        TransactionType.CONTRIBUTION -> Triple(Icons.Outlined.ArrowDownward, SuccessGreen, "+")
        TransactionType.LOAN_DISBURSEMENT -> Triple(Icons.Outlined.ArrowUpward, ErrorRed, "-")
        TransactionType.LOAN_REPAYMENT -> Triple(Icons.Outlined.Payments, Primary, "+")
    }

    val dateFormat = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())

    // Get member name from the member info map
    val memberInfo = memberInfoMap[transaction.profileId]
    val memberName = memberInfo?.let { "${it.displayName} ${it.surname}".trim() } ?: "Unknown"

    // For admin view, find the account holder name
    // Account holder is the primary profile - we look for other profiles with same userId
    val accountHolderName = if (isAdmin && memberInfo != null) {
        // Find the first profile with same userId that isn't this profile
        // (could be the primary/account holder profile)
        val accountHolderProfiles = memberInfoMap.values.filter {
            it.userId == memberInfo.userId && it.profileId != transaction.profileId
        }
        val primaryProfile = accountHolderProfiles.firstOrNull()
        if (primaryProfile != null && primaryProfile.displayName != memberInfo.displayName) {
            "${primaryProfile.displayName} ${primaryProfile.surname}".trim()
        } else {
            null // Same person or no other profiles found
        }
    } else null

    // Build the display text for admin
    val contributionByText = if (isAdmin) {
        if (accountHolderName != null) {
            "by $memberName under $accountHolderName"
        } else {
            "by $memberName"
        }
    } else null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, TextWhite5, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(iconColor.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when (transaction.type) {
                    TransactionType.CONTRIBUTION -> "Contribution"
                    TransactionType.LOAN_DISBURSEMENT -> "Loan Disbursed"
                    TransactionType.LOAN_REPAYMENT -> "Loan Repayment"
                },
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = TextWhite
            )
            // Show "by X under Y" for admin, or just date for regular users
            if (contributionByText != null) {
                Text(
                    text = contributionByText,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = Primary
                )
            }
            Text(
                text = dateFormat.format(transaction.createdAt),
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = TextWhite40
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = "$prefix R ${String.format("%,.2f", transaction.amount)}",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = iconColor
            )
            Text(
                text = transaction.status.replaceFirstChar { it.uppercase() },
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                color = when (transaction.status) {
                    "completed" -> SuccessGreen
                    "pending" -> Primary
                    else -> TextWhite40
                }
            )
        }
    }
}

@Composable
private fun MembersContent(stokvelId: String, memberCount: Int) {
    var members by remember { mutableStateOf<List<Member>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    // Load members from stokvel document's members array
    LaunchedEffect(stokvelId) {
        val db = FirebaseFirestore.getInstance()

        // Get members array from stokvel document
        db.collection("stokvels").document(stokvelId)
            .addSnapshotListener { stokvelSnapshot, error ->
                if (error != null || stokvelSnapshot == null || !stokvelSnapshot.exists()) {
                    isLoading = false
                    return@addSnapshotListener
                }

                // Get members array, filter for ACTIVE members only
                @Suppress("UNCHECKED_CAST")
                val membersArray = stokvelSnapshot.get("members") as? List<Map<String, Any>> ?: emptyList()

                val activeProfileIds = membersArray
                    .filter { (it["status"] as? String) == "ACTIVE" }
                    .mapNotNull { it["profileId"] as? String }

                if (activeProfileIds.isEmpty()) {
                    members = emptyList()
                    isLoading = false
                    return@addSnapshotListener
                }

                // Query profiles in batches if more than 10 (Firestore whereIn limit)
                val profileBatches = activeProfileIds.chunked(10)
                val allMembers = mutableListOf<Member>()
                var batchesProcessed = 0

                profileBatches.forEach { batchIds ->
                    db.collection("profiles")
                        .whereIn("id", batchIds)
                        .get()
                        .addOnSuccessListener { profileSnapshot ->
                            profileSnapshot.documents.forEach { doc ->
                                try {
                                    val statsMap = doc.get("stats") as? Map<*, *>
                                    val totalContributed = (statsMap?.get("totalContributed") as? Number)?.toDouble() ?: 0.0
                                    allMembers.add(
                                        Member(
                                            id = doc.getString("id") ?: doc.id,
                                            displayName = doc.getString("displayName") ?: "Unknown",
                                            surname = doc.getString("surname") ?: "",
                                            totalContributed = totalContributed
                                        )
                                    )
                                } catch (e: Exception) {
                                    // Skip invalid entries
                                }
                            }
                            batchesProcessed++
                            if (batchesProcessed >= profileBatches.size) {
                                members = allMembers.sortedByDescending { it.totalContributed }
                                isLoading = false
                            }
                        }
                        .addOnFailureListener {
                            batchesProcessed++
                            if (batchesProcessed >= profileBatches.size) {
                                members = allMembers.sortedByDescending { it.totalContributed }
                                isLoading = false
                            }
                        }
                }
            }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Member count header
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
                imageVector = Icons.Outlined.Group,
                contentDescription = null,
                tint = Primary,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = "$memberCount members in this stokvel",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = TextWhite
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Primary)
            }
        } else if (members.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Group,
                message = "No members found"
            )
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(members) { member ->
                    MemberItem(member = member)
                }

                item {
                    Spacer(modifier = Modifier.height(100.dp))
                }
            }
        }
    }
}

@Composable
private fun MemberItem(member: Member) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, TextWhite5, RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Avatar
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(Primary.copy(alpha = 0.2f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${member.displayName.firstOrNull() ?: ""}${member.surname.firstOrNull() ?: ""}",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = Primary
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${member.displayName} ${member.surname}",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = TextWhite
            )
            Text(
                text = "Contributed: R ${String.format("%,.2f", member.totalContributed)}",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = TextWhite40
            )
        }
    }
}

@Composable
private fun EmptyState(
    icon: ImageVector,
    message: String
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .background(SurfaceDark, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TextWhite40,
                    modifier = Modifier.size(40.dp)
                )
            }
            Text(
                text = message,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Medium,
                fontSize = 16.sp,
                color = TextWhite40
            )
        }
    }
}

@Composable
private fun LoansContent(
    stokvelId: String,
    profileId: String,
    isAdmin: Boolean
) {
    var loans by remember { mutableStateOf<List<Loan>>(emptyList()) }
    var memberInfoMap by remember { mutableStateOf<Map<String, MemberInfo>>(emptyMap()) }
    var isLoading by remember { mutableStateOf(true) }
    var filterStatus by remember { mutableStateOf<LoanStatus?>(null) }

    // Load member info for name lookups (admin view)
    LaunchedEffect(stokvelId) {
        if (isAdmin) {
            val db = FirebaseFirestore.getInstance()

            // Load from stokvel document's members array
            db.collection("stokvels").document(stokvelId)
                .addSnapshotListener { stokvelSnapshot, _ ->
                    if (stokvelSnapshot == null || !stokvelSnapshot.exists()) return@addSnapshotListener

                    @Suppress("UNCHECKED_CAST")
                    val membersArray = stokvelSnapshot.get("members") as? List<Map<String, Any>> ?: emptyList()

                    val profileIds = membersArray.mapNotNull { it["profileId"] as? String }
                    if (profileIds.isEmpty()) return@addSnapshotListener

                    // Query profiles in batches
                    val profileBatches = profileIds.chunked(10)
                    val allMemberInfo = mutableMapOf<String, MemberInfo>()

                    profileBatches.forEach { batchIds ->
                        db.collection("profiles")
                            .whereIn("id", batchIds)
                            .addSnapshotListener { profileSnapshot, _ ->
                                profileSnapshot?.documents?.forEach { doc ->
                                    try {
                                        val profId = doc.getString("id") ?: doc.id
                                        allMemberInfo[profId] = MemberInfo(
                                            profileId = profId,
                                            userId = doc.getString("userId") ?: "",
                                            displayName = doc.getString("displayName") ?: "Unknown",
                                            surname = doc.getString("surname") ?: ""
                                        )
                                    } catch (e: Exception) {
                                        // Skip invalid entries
                                    }
                                }
                                memberInfoMap = allMemberInfo.toMap()
                            }
                    }
                }
        }
    }

    // Load loans from Firestore
    LaunchedEffect(stokvelId, profileId, isAdmin) {
        val db = FirebaseFirestore.getInstance()

        val baseQuery = db.collection("stokvels").document(stokvelId)
            .collection("loans")

        val query = if (isAdmin) {
            baseQuery.orderBy("createdAt", Query.Direction.DESCENDING).limit(50)
        } else {
            baseQuery
                .whereEqualTo("profileId", profileId)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
        }

        query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                isLoading = false
                return@addSnapshotListener
            }

            loans = snapshot?.documents?.mapNotNull { doc ->
                try {
                    Loan.fromMap(doc.data ?: emptyMap(), doc.id)
                } catch (e: Exception) {
                    null
                }
            } ?: emptyList()
            isLoading = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(16.dp))

        // Filter chips - scrollable row
        androidx.compose.foundation.lazy.LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = filterStatus == null,
                    onClick = { filterStatus = null },
                    label = { Text("All", fontFamily = PlusJakartaSans, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Primary.copy(alpha = 0.2f),
                        selectedLabelColor = Primary
                    )
                )
            }
            item {
                FilterChip(
                    selected = filterStatus == LoanStatus.PENDING,
                    onClick = { filterStatus = LoanStatus.PENDING },
                    label = { Text("Pending", fontFamily = PlusJakartaSans, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Primary.copy(alpha = 0.2f),
                        selectedLabelColor = Primary
                    )
                )
            }
            item {
                FilterChip(
                    selected = filterStatus == LoanStatus.APPROVED,
                    onClick = { filterStatus = LoanStatus.APPROVED },
                    label = { Text("Approved", fontFamily = PlusJakartaSans, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SuccessGreen.copy(alpha = 0.2f),
                        selectedLabelColor = SuccessGreen
                    )
                )
            }
            item {
                FilterChip(
                    selected = filterStatus == LoanStatus.DISBURSED,
                    onClick = { filterStatus = LoanStatus.DISBURSED },
                    label = { Text("Disbursed", fontFamily = PlusJakartaSans, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SuccessGreen.copy(alpha = 0.2f),
                        selectedLabelColor = SuccessGreen
                    )
                )
            }
            item {
                FilterChip(
                    selected = filterStatus == LoanStatus.ACTIVE,
                    onClick = { filterStatus = LoanStatus.ACTIVE },
                    label = { Text("Active", fontFamily = PlusJakartaSans, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SuccessGreen.copy(alpha = 0.2f),
                        selectedLabelColor = SuccessGreen
                    )
                )
            }
            item {
                FilterChip(
                    selected = filterStatus == LoanStatus.COMPLETED,
                    onClick = { filterStatus = LoanStatus.COMPLETED },
                    label = { Text("Completed", fontFamily = PlusJakartaSans, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = TextWhite40.copy(alpha = 0.2f),
                        selectedLabelColor = TextWhite40
                    )
                )
            }
            item {
                FilterChip(
                    selected = filterStatus == LoanStatus.REJECTED,
                    onClick = { filterStatus = LoanStatus.REJECTED },
                    label = { Text("Rejected", fontFamily = PlusJakartaSans, fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ErrorRed.copy(alpha = 0.2f),
                        selectedLabelColor = ErrorRed
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (isLoading) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = Primary)
            }
        } else if (loans.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.AccountBalance,
                message = if (isAdmin) "No loans in this stokvel" else "You have no loans"
            )
        } else {
            val filteredLoans = if (filterStatus != null) {
                loans.filter { it.status == filterStatus }
            } else {
                loans
            }

            if (filteredLoans.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.AccountBalance,
                    message = "No ${filterStatus?.name?.lowercase() ?: ""} loans"
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredLoans) { loan ->
                        LoanItem(
                            loan = loan,
                            memberInfoMap = memberInfoMap,
                            isAdmin = isAdmin
                        )
                    }

                    item {
                        Spacer(modifier = Modifier.height(100.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun LoanItem(
    loan: Loan,
    memberInfoMap: Map<String, MemberInfo>,
    isAdmin: Boolean
) {
    val (statusColor, statusIcon) = when (loan.status) {
        LoanStatus.PENDING -> Primary to Icons.Outlined.Schedule
        LoanStatus.APPROVED -> SuccessGreen to Icons.Outlined.CheckCircle
        LoanStatus.DISBURSED -> SuccessGreen to Icons.Outlined.Payments
        LoanStatus.ACTIVE -> SuccessGreen to Icons.Outlined.AccountBalance
        LoanStatus.COMPLETED -> TextWhite40 to Icons.Outlined.CheckCircle
        LoanStatus.REJECTED -> ErrorRed to Icons.Outlined.History
        LoanStatus.DEFAULTED -> ErrorRed to Icons.Outlined.History
    }

    val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    val createdDate = if (loan.createdAt > 0) dateFormat.format(Date(loan.createdAt)) else ""

    // Get member name for admin view
    val memberName = if (isAdmin) {
        val info = memberInfoMap[loan.profileId]
        info?.let { "${it.displayName} ${it.surname}".trim() } ?: loan.memberName
    } else null

    val progress = if (loan.status == LoanStatus.ACTIVE && loan.totalAmount > 0) {
        (loan.amountRepaid / loan.totalAmount).coerceIn(0.0, 1.0).toFloat()
    } else null

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, statusColor.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(statusColor.copy(alpha = 0.15f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "R ${String.format("%,.2f", loan.principalAmount)}",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextWhite
                    )
                    if (isAdmin && memberName != null) {
                        Text(
                            text = memberName,
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = Primary
                        )
                    }
                }
            }

            // Status badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusColor.copy(alpha = 0.15f))
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = loan.status.name.lowercase().replaceFirstChar { it.uppercase() },
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    color = statusColor
                )
            }
        }

        // Details row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${loan.termMonths} months • ${loan.interestRate}% interest",
                fontFamily = PlusJakartaSans,
                fontSize = 12.sp,
                color = TextWhite40
            )
            Text(
                text = createdDate,
                fontFamily = PlusJakartaSans,
                fontSize = 12.sp,
                color = TextWhite40
            )
        }

        // Progress bar for active loans
        if (progress != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Repaid: R ${String.format("%,.2f", loan.amountRepaid)}",
                        fontFamily = PlusJakartaSans,
                        fontSize = 11.sp,
                        color = TextWhite40
                    )
                    Text(
                        text = "${(progress * 100).toInt()}%",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = SuccessGreen
                    )
                }
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = SuccessGreen,
                    trackColor = TextWhite10,
                )
            }
        }

        // Total to repay for non-completed loans
        if (loan.status != LoanStatus.COMPLETED && loan.status != LoanStatus.REJECTED) {
            Text(
                text = "Total to repay: R ${String.format("%,.2f", loan.totalAmount)}",
                fontFamily = PlusJakartaSans,
                fontSize = 12.sp,
                color = TextWhite40
            )
        }
    }
}
