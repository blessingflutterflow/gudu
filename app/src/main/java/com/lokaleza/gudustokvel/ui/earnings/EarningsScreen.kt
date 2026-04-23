package com.lokaleza.gudustokvel.ui.earnings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.lokaleza.gudustokvel.data.model.InterestEarning
import com.lokaleza.gudustokvel.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EarningsScreen(
    profileId: String,
    profileName: String,
    totalInterestEarned: Double,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    var earnings by remember { mutableStateOf<List<InterestEarning>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var liveTotal by remember { mutableStateOf(totalInterestEarned) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val db = FirebaseFirestore.getInstance()

    // Load earnings history
    LaunchedEffect(profileId) {
        // Listen to profile for live total updates
        db.collection("profiles").document(profileId)
            .addSnapshotListener { snapshot, _ ->
                if (snapshot != null && snapshot.exists()) {
                    liveTotal = (snapshot.data?.get("interestEarned") as? Number)?.toDouble() ?: 0.0
                }
            }

        // Load earnings history
        db.collection("profiles").document(profileId)
            .collection("interestEarnings")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e("EarningsScreen", "Error loading earnings: ${error.message}", error)
                    errorMsg = error.message
                    isLoading = false
                    return@addSnapshotListener
                }

                android.util.Log.d("EarningsScreen", "Loaded ${snapshot?.documents?.size ?: 0} earning documents for profile $profileId")

                earnings = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        doc.data?.let { InterestEarning.fromMap(it, doc.id) }
                    } catch (e: Exception) {
                        android.util.Log.e("EarningsScreen", "Error parsing earning doc ${doc.id}: ${e.message}")
                        null
                    }
                } ?: emptyList()
                isLoading = false
            }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Interest Earnings",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold
                    )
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }

            // Total Earnings Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    SuccessGreen.copy(alpha = 0.2f),
                                    Primary.copy(alpha = 0.1f)
                                )
                            )
                        )
                        .border(1.dp, SuccessGreen.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.TrendingUp,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "Total Earned",
                        fontFamily = PlusJakartaSans,
                        fontSize = 14.sp,
                        color = TextWhite40
                    )
                    Text(
                        text = "R ${String.format("%,.2f", liveTotal)}",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        color = SuccessGreen
                    )
                    Text(
                        text = profileName,
                        fontFamily = PlusJakartaSans,
                        fontSize = 12.sp,
                        color = TextWhite40
                    )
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
                        text = "You earn interest from loan repayments: when you repay your own loan, you get 50% of the interest back. Additionally, 50% of all interest is split equally among all members.",
                        fontFamily = PlusJakartaSans,
                        fontSize = 12.sp,
                        color = TextWhite,
                        lineHeight = 18.sp
                    )
                }
            }

            // Earnings History Header
            item {
                Text(
                    text = "Earnings History",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextWhite
                )
            }

            // Show error if any
            if (errorMsg != null) {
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
                            text = "Error loading earnings: $errorMsg",
                            fontFamily = PlusJakartaSans,
                            fontSize = 12.sp,
                            color = ErrorRed
                        )
                    }
                }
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
                earnings.isEmpty() && errorMsg == null -> {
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
                                    imageVector = Icons.Outlined.Payments,
                                    contentDescription = null,
                                    tint = TextWhite40,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Text(
                                text = "No earnings yet",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Medium,
                                fontSize = 16.sp,
                                color = TextWhite40
                            )
                            Text(
                                text = "You'll earn interest when members repay their loans",
                                fontFamily = PlusJakartaSans,
                                fontSize = 14.sp,
                                color = TextWhite40,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                else -> {
                    items(earnings) { earning ->
                        EarningCard(earning = earning)
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun EarningCard(earning: InterestEarning) {
    val dateFormatter = remember { SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()) }
    val formattedDate = remember(earning.createdAt) {
        dateFormatter.format(Date(earning.createdAt))
    }

    // Determine if this is a borrower credit or member distribution
    val isBorrowerCredit = earning.type == "borrower_credit"
    val iconColor = if (isBorrowerCredit) Primary else SuccessGreen

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceDark)
            .border(1.dp, TextWhite5, RoundedCornerShape(12.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Icon
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(iconColor.copy(alpha = 0.15f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isBorrowerCredit) Icons.Outlined.Star else Icons.Outlined.ArrowDownward,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(22.dp)
            )
        }

        // Details
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isBorrowerCredit) "Your loan repayment bonus" else "Interest from ${earning.borrowerName}",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = TextWhite
            )
            Text(
                text = formattedDate,
                fontFamily = PlusJakartaSans,
                fontSize = 12.sp,
                color = TextWhite40
            )
            Text(
                text = if (isBorrowerCredit) "50% interest credit for repaying" else "Split among ${earning.totalActiveProfiles} members",
                fontFamily = PlusJakartaSans,
                fontSize = 11.sp,
                color = TextWhite40
            )
        }

        // Amount
        Text(
            text = "+R ${String.format("%.2f", earning.amount)}",
            fontFamily = PlusJakartaSans,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = iconColor
        )
    }
}
