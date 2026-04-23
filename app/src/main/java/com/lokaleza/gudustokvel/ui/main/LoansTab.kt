package com.lokaleza.gudustokvel.ui.main

import android.app.Activity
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.KeyboardType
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.lokaleza.gudustokvel.data.model.Loan
import com.lokaleza.gudustokvel.data.model.LoanStatus
import com.lokaleza.gudustokvel.ui.components.PrimaryButton
import com.lokaleza.gudustokvel.ui.components.SecondaryButton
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
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

@Composable
fun LoansTab(
    stokvelId: String,
    profileId: String,
    memberName: String,
    poolBalance: Double,
    isAdmin: Boolean,
    adminSubaccountCode: String?,
    onRequestLoan: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = if (isAdmin) listOf("My Loans", "Admin") else listOf("My Loans")

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
            .statusBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Loans",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                color = TextWhite
            )

            PrimaryButton(
                text = "Request",
                onClick = onRequestLoan,
                icon = Icons.Outlined.Add,
                modifier = Modifier.width(130.dp)
            )
        }

        // Tab Row (only if admin)
        if (isAdmin) {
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
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (index == 0) Icons.Outlined.AccountBalance else Icons.Outlined.AdminPanelSettings,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (selectedTab == index) Primary else TextWhite40
                                )
                                Text(
                                    text = title,
                                    fontFamily = PlusJakartaSans,
                                    fontWeight = if (selectedTab == index) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selectedTab == index) Primary else TextWhite40
                                )
                            }
                        }
                    )
                }
            }
        }

        // Content
        when (selectedTab) {
            0 -> MyLoansContent(
                stokvelId = stokvelId,
                profileId = profileId,
                adminSubaccountCode = adminSubaccountCode
            )
            1 -> if (isAdmin) {
                AdminLoansContent(
                    stokvelId = stokvelId,
                    adminName = memberName,
                    poolBalance = poolBalance
                )
            }
        }
    }
}

@Composable
private fun MyLoansContent(
    stokvelId: String,
    profileId: String,
    adminSubaccountCode: String?
) {
    var loans by remember { mutableStateOf<List<Loan>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val context = LocalContext.current

    LaunchedEffect(stokvelId, profileId) {
        val db = FirebaseFirestore.getInstance()

        db.collection("stokvels").document(stokvelId)
            .collection("loans")
            .whereEqualTo("profileId", profileId)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    isLoading = false
                    return@addSnapshotListener
                }

                loans = snapshot?.documents?.mapNotNull { doc ->
                    Loan.fromMap(doc.data ?: emptyMap(), doc.id)
                } ?: emptyList()
                isLoading = false
            }
    }

    if (isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Primary)
        }
    } else if (loans.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(SurfaceDark, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalance,
                        contentDescription = null,
                        tint = TextWhite40,
                        modifier = Modifier.size(40.dp)
                    )
                }
                Text(
                    text = "No loans yet",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    color = TextWhite40
                )
                Text(
                    text = "Request a loan to get started",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    color = TextWhite40,
                    textAlign = TextAlign.Center
                )
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }

            items(loans) { loan ->
                LoanCard(
                    loan = loan,
                    stokvelId = stokvelId,
                    onRepay = { amount ->
                        // Initiate Paystack payment for repayment with split
                        initiateRepayment(
                            context = context as Activity,
                            stokvelId = stokvelId,
                            loan = loan,
                            amount = amount,
                            subaccountCode = adminSubaccountCode
                        )
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(100.dp)) }
        }
    }
}

@Composable
private fun LoanCard(
    loan: Loan,
    stokvelId: String,
    onRepay: (Double) -> Unit
) {
    var showRepayDialog by remember { mutableStateOf(false) }
    val progress = if (loan.totalAmount > 0) {
        (loan.amountRepaid / loan.totalAmount).coerceIn(0.0, 1.0).toFloat()
    } else 0f

    val statusColor = when (loan.status) {
        LoanStatus.PENDING -> Primary
        LoanStatus.APPROVED -> Primary
        LoanStatus.DISBURSED -> SuccessGreen
        LoanStatus.ACTIVE -> SuccessGreen
        LoanStatus.COMPLETED -> TextWhite40
        LoanStatus.REJECTED -> ErrorRed
        LoanStatus.DEFAULTED -> ErrorRed
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, TextWhite5, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "R ${String.format("%,.2f", loan.principalAmount)}",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = TextWhite
                )
                Text(
                    text = if (loan.dueDate != null) {
                        val formatter = SimpleDateFormat("d MMM yyyy", Locale.getDefault())
                        "30% interest • Due ${formatter.format(Date(loan.dueDate))}"
                    } else {
                        "30% interest • Due 30 days after disbursement"
                    },
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = if (loan.dueDate != null && System.currentTimeMillis() > loan.dueDate) ErrorRed else TextWhite40
                )
            }

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusColor.copy(alpha = 0.15f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = loan.status.name.lowercase().replaceFirstChar { it.uppercase() },
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = statusColor
                )
            }
        }

        // Progress and repayment (for disbursed and active loans)
        if (loan.status == LoanStatus.ACTIVE || loan.status == LoanStatus.DISBURSED) {
            // Overdue warning
            val isOverdue = loan.dueDate != null && System.currentTimeMillis() > loan.dueDate && loan.remainingBalance > 0
            if (isOverdue) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(ErrorRed.copy(alpha = 0.15f))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "OVERDUE",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = ErrorRed
                        )
                        Text(
                            text = "30% interest will be added to your balance",
                            fontFamily = PlusJakartaSans,
                            fontSize = 11.sp,
                            color = ErrorRed.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Repaid: R ${String.format("%,.2f", loan.amountRepaid)}",
                        fontFamily = PlusJakartaSans,
                        fontSize = 12.sp,
                        color = TextWhite40
                    )
                    Text(
                        text = "Remaining: R ${String.format("%,.2f", loan.remainingBalance)}",
                        fontFamily = PlusJakartaSans,
                        fontSize = 12.sp,
                        color = if (isOverdue) ErrorRed else TextWhite
                    )
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = if (isOverdue) ErrorRed else SuccessGreen,
                    trackColor = TextWhite10,
                    strokeCap = StrokeCap.Round
                )
            }

            // Repay button
            SecondaryButton(
                text = if (isOverdue) "Pay Now (Overdue)" else "Make Payment",
                onClick = { showRepayDialog = true },
                icon = Icons.Outlined.Payments,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Completed status
        if (loan.status == LoanStatus.COMPLETED) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(SuccessGreen.copy(alpha = 0.1f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = SuccessGreen,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Fully repaid",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = SuccessGreen
                )
            }
        }

        // Pending status info
        if (loan.status == LoanStatus.PENDING) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Primary.copy(alpha = 0.1f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = Primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Awaiting admin approval",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = Primary
                )
            }
        }
    }

    // Repayment dialog
    if (showRepayDialog) {
        RepaymentDialog(
            loan = loan,
            onDismiss = { showRepayDialog = false },
            onConfirm = { amount ->
                showRepayDialog = false
                onRepay(amount)
            }
        )
    }
}

@Composable
private fun RepaymentDialog(
    loan: Loan,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    val remaining = loan.remainingBalance
    val minPayment = 100.0 // Minimum R100 payment

    // Suggested amounts: 25%, 50%, 75%, Full
    val suggestedAmounts = listOf(
        Pair("25%", (remaining * 0.25).coerceAtLeast(minPayment).coerceAtMost(remaining)),
        Pair("50%", (remaining * 0.50).coerceAtLeast(minPayment).coerceAtMost(remaining)),
        Pair("75%", (remaining * 0.75).coerceAtLeast(minPayment).coerceAtMost(remaining)),
        Pair("Full", remaining)
    ).filter { it.second >= minPayment }.distinctBy { "%.2f".format(it.second) }

    var selectedPreset by remember { mutableStateOf<String?>("Full") }
    var customAmount by remember { mutableStateOf("") }
    var useCustom by remember { mutableStateOf(false) }

    val selectedAmount = if (useCustom) {
        customAmount.toDoubleOrNull() ?: 0.0
    } else {
        suggestedAmounts.find { it.first == selectedPreset }?.second ?: remaining
    }

    val isValidAmount = selectedAmount >= minPayment && selectedAmount <= remaining

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceDark,
        title = {
            Text(
                text = "Make Repayment",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                color = TextWhite
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Remaining balance info
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(Primary.copy(alpha = 0.1f))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Remaining Balance:",
                        fontFamily = PlusJakartaSans,
                        fontSize = 14.sp,
                        color = TextWhite40
                    )
                    Text(
                        text = "R ${String.format("%,.2f", remaining)}",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = Primary
                    )
                }

                Text(
                    text = "Select amount to repay:",
                    fontFamily = PlusJakartaSans,
                    color = TextWhite40
                )

                // Preset amount options
                suggestedAmounts.forEach { (label, amount) ->
                    val isSelected = !useCustom && selectedPreset == label

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isSelected) Primary.copy(alpha = 0.2f)
                                else BackgroundDark
                            )
                            .border(
                                width = 1.dp,
                                color = if (isSelected) Primary else TextWhite10,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                selectedPreset = label
                                useCustom = false
                            }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (label == "Full") "Full Balance" else "Pay $label",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            color = TextWhite
                        )
                        Text(
                            text = "R ${String.format("%,.2f", amount)}",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) Primary else TextWhite
                        )
                    }
                }

                // Custom amount option
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (useCustom) Primary.copy(alpha = 0.2f)
                            else BackgroundDark
                        )
                        .border(
                            width = 1.dp,
                            color = if (useCustom) Primary else TextWhite10,
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { useCustom = true }
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Custom Amount",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Medium,
                        color = TextWhite
                    )
                    if (useCustom) {
                        OutlinedTextField(
                            value = customAmount,
                            onValueChange = { value ->
                                if (value.isEmpty() || value.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                    customAmount = value
                                }
                            },
                            modifier = Modifier.width(120.dp),
                            prefix = { Text("R ", color = TextWhite40) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Primary,
                                unfocusedBorderColor = TextWhite10,
                                focusedTextColor = TextWhite,
                                unfocusedTextColor = TextWhite
                            )
                        )
                    }
                }

                // Validation message
                if (useCustom && customAmount.isNotEmpty() && !isValidAmount) {
                    Text(
                        text = if (selectedAmount < minPayment) {
                            "Minimum payment is R ${String.format("%.2f", minPayment)}"
                        } else {
                            "Amount cannot exceed R ${String.format("%,.2f", remaining)}"
                        },
                        fontFamily = PlusJakartaSans,
                        fontSize = 12.sp,
                        color = ErrorRed
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selectedAmount) },
                enabled = isValidAmount
            ) {
                Text(
                    text = "Pay R ${String.format("%,.2f", selectedAmount)}",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    color = if (isValidAmount) Primary else TextWhite40
                )
            }
        },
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
private fun AdminLoansContent(
    stokvelId: String,
    adminName: String,
    poolBalance: Double
) {
    var pendingLoans by remember { mutableStateOf<List<Loan>>(emptyList()) }
    var approvedLoans by remember { mutableStateOf<List<Loan>>(emptyList()) }
    var activeLoans by remember { mutableStateOf<List<Loan>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(stokvelId) {
        val db = FirebaseFirestore.getInstance()

        db.collection("stokvels").document(stokvelId)
            .collection("loans")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    isLoading = false
                    return@addSnapshotListener
                }

                val allLoans = snapshot?.documents?.mapNotNull { doc ->
                    Loan.fromMap(doc.data ?: emptyMap(), doc.id)
                } ?: emptyList()

                pendingLoans = allLoans.filter { it.status == LoanStatus.PENDING }
                approvedLoans = allLoans.filter { it.status == LoanStatus.APPROVED || it.status == LoanStatus.DISBURSED }
                activeLoans = allLoans.filter { it.status == LoanStatus.ACTIVE }
                isLoading = false
            }
    }

    if (isLoading) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = Primary)
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }

            // Pool balance info
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Primary.copy(alpha = 0.1f))
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Available for loans:",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Medium,
                        color = TextWhite40
                    )
                    Text(
                        text = "R ${String.format("%,.2f", poolBalance)}",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Primary
                    )
                }
            }

            // Pending section
            if (pendingLoans.isNotEmpty()) {
                item {
                    Text(
                        text = "Pending Requests (${pendingLoans.size})",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextWhite
                    )
                }

                items(pendingLoans) { loan ->
                    AdminLoanCard(
                        loan = loan,
                        stokvelId = stokvelId,
                        poolBalance = poolBalance,
                        adminName = adminName
                    )
                }
            }

            // Approved section (ready for disbursement)
            if (approvedLoans.isNotEmpty()) {
                item {
                    Text(
                        text = "Approved - Ready to Disburse (${approvedLoans.size})",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = SuccessGreen,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                items(approvedLoans) { loan ->
                    ApprovedLoanCard(
                        loan = loan,
                        stokvelId = stokvelId
                    )
                }
            }

            // Active section
            if (activeLoans.isNotEmpty()) {
                item {
                    Text(
                        text = "Active Loans (${activeLoans.size})",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextWhite,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                items(activeLoans) { loan ->
                    ActiveLoanCard(loan = loan)
                }
            }

            if (pendingLoans.isEmpty() && approvedLoans.isEmpty() && activeLoans.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AdminPanelSettings,
                                contentDescription = null,
                                tint = TextWhite40,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "No loan requests",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Medium,
                                color = TextWhite40
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(100.dp)) }
        }
    }
}

@Composable
private fun AdminLoanCard(
    loan: Loan,
    stokvelId: String,
    poolBalance: Double,
    adminName: String
) {
    var isProcessing by remember { mutableStateOf(false) }
    val canApprove = poolBalance >= loan.principalAmount
    val db = FirebaseFirestore.getInstance()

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
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = loan.memberName,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextWhite
                )
                Text(
                    text = "Requested: R ${String.format("%,.2f", loan.principalAmount)}",
                    fontFamily = PlusJakartaSans,
                    fontSize = 14.sp,
                    color = TextWhite40
                )
            }
            Text(
                text = "Total: R ${String.format("%,.2f", loan.totalAmount)}",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                color = Primary
            )
        }

        Text(
            text = "30% interest • Repay R ${String.format("%,.2f", loan.totalAmount)} in 30 days",
            fontFamily = PlusJakartaSans,
            fontSize = 12.sp,
            color = TextWhite40
        )

        if (!canApprove) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ErrorRed.copy(alpha = 0.1f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = null,
                    tint = ErrorRed,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Insufficient pool balance",
                    fontFamily = PlusJakartaSans,
                    fontSize = 12.sp,
                    color = ErrorRed
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SecondaryButton(
                text = "Reject",
                onClick = {
                    isProcessing = true
                    db.collection("stokvels").document(stokvelId)
                        .collection("loans").document(loan.id)
                        .update(
                            mapOf(
                                "status" to LoanStatus.REJECTED.value,
                                "rejectedBy" to adminName,
                                "updatedAt" to com.google.firebase.Timestamp.now()
                            )
                        )
                        .addOnCompleteListener { isProcessing = false }
                },
                enabled = !isProcessing,
                modifier = Modifier.weight(1f)
            )
            PrimaryButton(
                text = if (isProcessing) "..." else "Approve",
                onClick = {
                    isProcessing = true
                    db.collection("stokvels").document(stokvelId)
                        .collection("loans").document(loan.id)
                        .update(
                            mapOf(
                                "status" to LoanStatus.APPROVED.value,
                                "approvedBy" to adminName,
                                "updatedAt" to com.google.firebase.Timestamp.now()
                            )
                        )
                        .addOnCompleteListener { isProcessing = false }
                },
                enabled = canApprove && !isProcessing,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ApprovedLoanCard(
    loan: Loan,
    stokvelId: String
) {
    var isDisbursing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val statusText = when (loan.status) {
        LoanStatus.APPROVED -> "Approved - Ready"
        LoanStatus.DISBURSED -> "Disbursing..."
        else -> loan.status.name
    }

    val statusColor = when (loan.status) {
        LoanStatus.APPROVED -> SuccessGreen
        LoanStatus.DISBURSED -> Primary
        else -> TextWhite40
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, SuccessGreen.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header with member name and status
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = loan.memberName,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextWhite
                )
                Text(
                    text = "Amount: R ${String.format("%,.2f", loan.principalAmount)}",
                    fontFamily = PlusJakartaSans,
                    fontSize = 14.sp,
                    color = TextWhite40
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(statusColor.copy(alpha = 0.15f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text(
                    text = statusText,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    color = statusColor
                )
            }
        }

        // Bank details
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(BackgroundDark)
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Bank Details",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = TextWhite40
            )
            Text(
                text = "${loan.borrowerBankName} • ${loan.borrowerAccountNumber}",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = TextWhite
            )
            Text(
                text = loan.borrowerAccountName,
                fontFamily = PlusJakartaSans,
                fontSize = 12.sp,
                color = TextWhite40
            )
        }

        // Error message if any
        errorMessage?.let { error ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(ErrorRed.copy(alpha = 0.1f))
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = null,
                    tint = ErrorRed,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = error,
                    fontFamily = PlusJakartaSans,
                    fontSize = 12.sp,
                    color = ErrorRed
                )
            }
        }

        // Disburse button (only show for APPROVED status)
        if (loan.status == LoanStatus.APPROVED) {
            PrimaryButton(
                text = if (isDisbursing) "Disbursing..." else "Disburse R ${String.format("%,.2f", loan.principalAmount)}",
                onClick = {
                    isDisbursing = true
                    errorMessage = null
                    disburseLoan(
                        context = context,
                        stokvelId = stokvelId,
                        loanId = loan.id,
                        onSuccess = {
                            isDisbursing = false
                            Toast.makeText(context, "Disbursement initiated!", Toast.LENGTH_SHORT).show()
                        },
                        onError = { error ->
                            isDisbursing = false
                            errorMessage = error
                        }
                    )
                },
                enabled = !isDisbursing,
                icon = Icons.Outlined.Payments,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Show status for DISBURSED loans - transfer was initiated successfully
        if (loan.status == LoanStatus.DISBURSED) {
            var isActivating by remember { mutableStateOf(false) }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // Success message
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(SuccessGreen.copy(alpha = 0.1f))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Disbursed successfully",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = SuccessGreen
                    )
                }

                // Activate button - manually confirm and move to Active
                SecondaryButton(
                    text = if (isActivating) "Activating..." else "Confirm & Activate Loan",
                    onClick = {
                        isActivating = true
                        // Update loan status to active
                        FirebaseFirestore.getInstance()
                            .collection("stokvels").document(stokvelId)
                            .collection("loans").document(loan.id)
                            .update(
                                mapOf(
                                    "status" to LoanStatus.ACTIVE.value,
                                    "transferStatus" to "success",
                                    "activatedAt" to com.google.firebase.Timestamp.now(),
                                    "updatedAt" to com.google.firebase.Timestamp.now()
                                )
                            )
                            .addOnCompleteListener { isActivating = false }
                    },
                    enabled = !isActivating,
                    icon = Icons.Outlined.CheckCircle,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

private fun disburseLoan(
    context: android.content.Context,
    stokvelId: String,
    loanId: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val functions = com.google.firebase.functions.FirebaseFunctions.getInstance()

    val data = hashMapOf(
        "stokvelId" to stokvelId,
        "loanId" to loanId
    )

    functions
        .getHttpsCallable("disburseLoan")
        .call(data)
        .addOnSuccessListener { result ->
            val response = result.getData() as? Map<*, *>
            if (response?.get("success") == true) {
                onSuccess()
            } else {
                onError("Disbursement failed")
            }
        }
        .addOnFailureListener { e ->
            Log.e("LoansTab", "Disbursement error: ${e.message}")
            onError(e.message ?: "Disbursement failed")
        }
}

@Composable
private fun ActiveLoanCard(loan: Loan) {
    val progress = if (loan.totalAmount > 0) {
        (loan.amountRepaid / loan.totalAmount).coerceIn(0.0, 1.0).toFloat()
    } else 0f

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SurfaceDark)
            .border(1.dp, TextWhite5, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = loan.memberName,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                color = TextWhite
            )
            Text(
                text = "R ${String.format("%,.2f", loan.remainingBalance)} left",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Medium,
                color = TextWhite40
            )
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = SuccessGreen,
            trackColor = TextWhite10,
            strokeCap = StrokeCap.Round
        )

        Text(
            text = "${(progress * 100).toInt()}% repaid",
            fontFamily = PlusJakartaSans,
            fontSize = 12.sp,
            color = SuccessGreen
        )
    }
}

private fun initiateRepayment(
    context: Activity,
    stokvelId: String,
    loan: Loan,
    amount: Double,
    subaccountCode: String?
) {
    val client = OkHttpClient()

    CoroutineScope(Dispatchers.IO).launch {
        try {
            val jsonBody = JSONObject().apply {
                put("stokvelId", stokvelId)
                put("loanId", loan.id)
                put("profileId", loan.profileId)
                put("userId", loan.userId)
                put("amount", amount)
                put("email", "user@gudustokvel.com")
                put("subaccountCode", subaccountCode ?: "")
                put("interestAmount", loan.totalInterest)
                put("totalLoanAmount", loan.totalAmount)
            }

            val requestBody = jsonBody.toString()
                .toRequestBody("application/json".toMediaType())

            val request = Request.Builder()
                .url("https://us-central1-gudu-stokvel.cloudfunctions.net/initializeRepayment")
                .post(requestBody)
                .build()

            val response = client.newCall(request).execute()
            val responseBody = response.body?.string() ?: "{}"
            val jsonResponse = JSONObject(responseBody)

            withContext(Dispatchers.Main) {
                if (response.isSuccessful && jsonResponse.optBoolean("success", false)) {
                    val authorizationUrl = jsonResponse.getString("authorizationUrl")

                    // Open Paystack payment page in browser
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(authorizationUrl))
                    context.startActivity(intent)

                    Toast.makeText(
                        context,
                        "Opening payment page...",
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    val error = jsonResponse.optString("error", "Failed to initialize payment")
                    Toast.makeText(
                        context,
                        "Payment error: $error",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        } catch (e: Exception) {
            Log.e("LoansTab", "Error initiating repayment: ${e.message}")
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    context,
                    "Payment failed: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }
}
