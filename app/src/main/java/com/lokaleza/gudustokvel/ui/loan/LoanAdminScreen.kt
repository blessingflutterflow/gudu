package com.lokaleza.gudustokvel.ui.loan

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lokaleza.gudustokvel.data.model.Loan
import com.lokaleza.gudustokvel.data.model.LoanStatus
import com.lokaleza.gudustokvel.viewmodel.LoanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanAdminScreen(
    stokvelId: String,
    adminProfileId: String,
    adminName: String,
    poolBalance: Double,
    onBack: () -> Unit,
    loanViewModel: LoanViewModel = viewModel()
) {
    val loanState by loanViewModel.loanState.collectAsState()
    var selectedTab by remember { mutableIntStateOf(0) }
    var showRejectDialog by remember { mutableStateOf(false) }
    var selectedLoan by remember { mutableStateOf<Loan?>(null) }
    var rejectionReason by remember { mutableStateOf("") }
    var disbursingLoanId by remember { mutableStateOf<String?>(null) }

    val tabs = listOf("Pending", "Approved", "Active")

    LaunchedEffect(Unit) {
        loanViewModel.loadPendingLoans(stokvelId)
        loanViewModel.loadApprovedLoans(stokvelId)
        loanViewModel.loadActiveLoans(stokvelId)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(loanState.successMessage, loanState.error) {
        loanState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            loanViewModel.clearMessages()
            loanViewModel.loadPendingLoans(stokvelId)
            loanViewModel.loadApprovedLoans(stokvelId)
            loanViewModel.loadActiveLoans(stokvelId)
        }
        loanState.error?.let {
            snackbarHostState.showSnackbar(it)
            loanViewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Loan Management") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Pool Balance Card
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Available Pool Balance", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "R${String.format("%.2f", poolBalance)}",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Icon(
                        Icons.Default.AccountBalance,
                        contentDescription = null,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }

            // Tabs
            TabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = {
                            val count = when (index) {
                                0 -> loanState.pendingLoans.size
                                1 -> loanState.approvedLoans.size
                                else -> loanState.activeLoans.size
                            }
                            Text("$title ($count)")
                        }
                    )
                }
            }

            // Content
            val loans = when (selectedTab) {
                0 -> loanState.pendingLoans
                1 -> loanState.approvedLoans
                else -> loanState.activeLoans
            }

            if (loans.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Inbox,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = Color.Gray
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            when (selectedTab) {
                                0 -> "No pending loan requests"
                                1 -> "No active loans"
                                else -> "No loans"
                            },
                            color = Color.Gray
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(loans) { loan ->
                        AdminLoanCard(
                            loan = loan,
                            poolBalance = poolBalance,
                            onApprove = {
                                loanViewModel.approveLoan(stokvelId, loan.id, adminProfileId, adminName)
                            },
                            onReject = {
                                selectedLoan = loan
                                showRejectDialog = true
                            },
                            onDisburse = {
                                loanViewModel.disburseLoan(stokvelId, loan.id)
                            },
                            isDisbursing = loanState.isDisbursing
                        )
                    }
                }
            }
        }

        // Reject Dialog
        if (showRejectDialog && selectedLoan != null) {
            AlertDialog(
                onDismissRequest = {
                    showRejectDialog = false
                    rejectionReason = ""
                },
                title = { Text("Reject Loan") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Rejecting loan request from ${selectedLoan!!.memberName}")
                        OutlinedTextField(
                            value = rejectionReason,
                            onValueChange = { rejectionReason = it },
                            label = { Text("Reason for rejection") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (rejectionReason.isNotBlank()) {
                                loanViewModel.rejectLoan(stokvelId, selectedLoan!!.id, rejectionReason)
                                showRejectDialog = false
                                rejectionReason = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F)),
                        enabled = rejectionReason.isNotBlank()
                    ) {
                        Text("Reject")
                    }
                },
                dismissButton = {
                    TextButton(onClick = {
                        showRejectDialog = false
                        rejectionReason = ""
                    }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun AdminLoanCard(
    loan: Loan,
    poolBalance: Double,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDisburse: () -> Unit = {},
    isDisbursing: Boolean = false
) {
    val canApprove = loan.principalAmount <= poolBalance && loan.status == LoanStatus.PENDING

    Card(
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                    Text(loan.memberName, fontWeight = FontWeight.Bold)
                    Text(
                        "Applied: ${java.text.SimpleDateFormat("dd MMM yyyy").format(java.util.Date(loan.createdAt))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }

                val statusColor = when (loan.status) {
                    LoanStatus.PENDING -> Color(0xFFFF9800)
                    LoanStatus.APPROVED -> Color(0xFF2196F3)
                    LoanStatus.ACTIVE, LoanStatus.DISBURSED -> Color(0xFF4CAF50)
                    else -> Color.Gray
                }

                AssistChip(
                    onClick = {},
                    label = { Text(loan.status.value.uppercase()) },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = statusColor.copy(alpha = 0.1f),
                        labelColor = statusColor
                    )
                )
            }

            Divider()

            // Loan Details
            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Borrowed", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text("R${String.format("%.2f", loan.principalAmount)}", fontWeight = FontWeight.Medium)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Interest", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text("30%")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Due in", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text("30 days")
                }
            }

            Row(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Total Repayment", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text("R${String.format("%.2f", loan.totalAmount)}", fontWeight = FontWeight.Bold)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Interest Split", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text("15% Pool / 15% Members")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Contributed", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                    Text("R${String.format("%.2f", loan.memberTotalContributed)}")
                }
            }

            // Action buttons for pending loans
            if (loan.status == LoanStatus.PENDING) {
                Divider()

                if (!canApprove) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFD32F2F))
                            Text(
                                "Insufficient pool balance (R${String.format("%.2f", poolBalance)})",
                                color = Color(0xFFD32F2F)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFD32F2F))
                    ) {
                        Icon(Icons.Default.Close, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reject")
                    }

                    Button(
                        onClick = onApprove,
                        modifier = Modifier.weight(1f),
                        enabled = canApprove,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50))
                    ) {
                        Icon(Icons.Default.Check, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Approve")
                    }
                }
            }

            // For APPROVED loans - show bank details and Disburse button
            if (loan.status == LoanStatus.APPROVED) {
                Divider()

                // Bank Details Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF5F5F5)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Disbursement Bank Details",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )

                        if (loan.borrowerBankCode.isNotEmpty()) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Bank", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                    Text(loan.borrowerBankName.ifEmpty { "Not provided" })
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Account Number", style = MaterialTheme.typography.labelSmall, color = Color.Gray)
                                    Text(loan.borrowerAccountNumber.ifEmpty { "Not provided" })
                                }
                            }
                            Text(
                                "Account Holder: ${loan.borrowerAccountName.ifEmpty { "Not provided" }}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = Color(0xFFFF9800),
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    "No bank details provided by borrower",
                                    color = Color(0xFFFF9800),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }

                // Disburse Button
                Button(
                    onClick = onDisburse,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isDisbursing && loan.borrowerBankCode.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2196F3))
                ) {
                    if (isDisbursing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Disbursing...")
                    } else {
                        Icon(Icons.Default.Send, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Disburse R${String.format("%.2f", loan.principalAmount)}")
                    }
                }
            }

            // For active loans show repayment progress
            if (loan.status == LoanStatus.ACTIVE || loan.status == LoanStatus.DISBURSED) {
                Divider()

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Repayment Progress", style = MaterialTheme.typography.labelSmall)
                        Text(
                            "R${String.format("%.2f", loan.amountRepaid)} / R${String.format("%.2f", loan.totalAmount)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    LinearProgressIndicator(
                        progress = { loan.repaymentProgress() / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp),
                        color = Color(0xFF4CAF50),
                        trackColor = Color(0xFFE0E0E0)
                    )
                    Text(
                        "Remaining: R${String.format("%.2f", loan.remainingBalance)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}
