package com.lokaleza.gudustokvel.ui.loan

import android.app.Activity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import co.paystack.android.Paystack
import co.paystack.android.PaystackSdk
import co.paystack.android.Transaction
import co.paystack.android.model.Charge
import com.google.firebase.auth.FirebaseAuth
import com.lokaleza.gudustokvel.data.model.*
import com.lokaleza.gudustokvel.viewmodel.LoanViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanDashboardScreen(
    stokvelId: String,
    profileId: String,
    onBack: () -> Unit,
    onRequestLoan: () -> Unit,
    loanViewModel: LoanViewModel = viewModel()
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val loanState by loanViewModel.loanState.collectAsState()

    var selectedLoan by remember { mutableStateOf<Loan?>(null) }
    var showRepaymentDialog by remember { mutableStateOf(false) }
    var repaymentAmount by remember { mutableStateOf("") }
    var isProcessingPayment by remember { mutableStateOf(false) }

    // Initialize Paystack
    LaunchedEffect(Unit) {
        PaystackSdk.initialize(context)
        PaystackSdk.setPublicKey("pk_test_f67fcb76671f466d110b0ab530e81be6be76d709")
        loanViewModel.loadUserLoans(stokvelId)
    }

    // Handle Paystack payment when repayment is created
    LaunchedEffect(loanState.currentRepayment) {
        val repayment = loanState.currentRepayment
        if (repayment != null && repayment.status == RepaymentStatus.PENDING && isProcessingPayment) {
            isProcessingPayment = false

            val charge = Charge()
            charge.amount = (repayment.amount * 100).toInt()
            charge.currency = "ZAR"

            val currentUser = FirebaseAuth.getInstance().currentUser
            val userEmail = currentUser?.email?.takeIf { it.isNotBlank() }
                ?: currentUser?.phoneNumber?.replace("+", "")?.takeIf { it.isNotBlank() }?.let { "$it@gudustokvel.app" }
                ?: "${currentUser?.uid ?: "user"}@gudustokvel.app"
            charge.email = userEmail
            charge.reference = repayment.idempotencyKey

            if (activity != null) {
                PaystackSdk.chargeCard(
                    activity,
                    charge,
                    object : Paystack.TransactionCallback {
                        override fun onSuccess(transaction: Transaction) {
                            loanViewModel.markRepaymentProcessing(
                                stokvelId, repayment.id, transaction.reference
                            )
                        }

                        override fun beforeValidate(transaction: Transaction) {}

                        override fun onError(error: Throwable, transaction: Transaction) {
                            loanViewModel.cancelRepayment(stokvelId, repayment.id)
                        }
                    }
                )
            }
        }
    }

    // Success/Error Snackbar
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(loanState.successMessage, loanState.error) {
        loanState.successMessage?.let {
            snackbarHostState.showSnackbar(it)
            loanViewModel.clearMessages()
        }
        loanState.error?.let {
            snackbarHostState.showSnackbar(it)
            loanViewModel.clearMessages()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Loans") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { loanViewModel.loadUserLoans(stokvelId) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onRequestLoan,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Request Loan") }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (loanState.isLoading && loanState.userLoans.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (loanState.userLoans.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Default.AccountBalance,
                        contentDescription = null,
                        modifier = Modifier.size(64.dp),
                        tint = Color.Gray
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("No loans yet", style = MaterialTheme.typography.titleMedium)
                    Text("Tap the button below to request a loan", color = Color.Gray)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(loanState.userLoans) { loan ->
                    LoanCard(
                        loan = loan,
                        onMakePayment = {
                            selectedLoan = loan
                            repaymentAmount = loan.remainingBalance.toString()
                            showRepaymentDialog = true
                        }
                    )
                }
            }
        }

        // Repayment Dialog
        if (showRepaymentDialog && selectedLoan != null) {
            AlertDialog(
                onDismissRequest = { showRepaymentDialog = false },
                title = { Text("Make Repayment") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Remaining Balance: R${String.format("%.2f", selectedLoan!!.remainingBalance)}")

                        OutlinedTextField(
                            value = repaymentAmount,
                            onValueChange = { newValue ->
                                if (newValue.isEmpty() || newValue.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                                    repaymentAmount = newValue
                                }
                            },
                            label = { Text("Amount (R)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.fillMaxWidth(),
                            supportingText = {
                                Text("Pay full balance (lump sum)")
                            }
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val amount = repaymentAmount.toDoubleOrNull() ?: return@Button
                            if (amount > 0 && amount <= selectedLoan!!.remainingBalance) {
                                isProcessingPayment = true
                                loanViewModel.createRepayment(stokvelId, selectedLoan!!.id, amount)
                                showRepaymentDialog = false
                            }
                        },
                        enabled = (repaymentAmount.toDoubleOrNull() ?: 0.0) > 0 &&
                                  (repaymentAmount.toDoubleOrNull() ?: 0.0) <= selectedLoan!!.remainingBalance
                    ) {
                        Text("Pay with Paystack")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showRepaymentDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
}

@Composable
private fun LoanCard(
    loan: Loan,
    onMakePayment: () -> Unit
) {
    val statusColor = when (loan.status) {
        LoanStatus.PENDING -> Color(0xFFFF9800)
        LoanStatus.APPROVED -> Color(0xFF2196F3)
        LoanStatus.REJECTED -> Color(0xFFF44336)
        LoanStatus.DISBURSED, LoanStatus.ACTIVE -> Color(0xFF4CAF50)
        LoanStatus.COMPLETED -> Color(0xFF9E9E9E)
        LoanStatus.DEFAULTED -> Color(0xFFD32F2F)
    }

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
                    Text(
                        "R${String.format("%.2f", loan.principalAmount)}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "30% interest • Due in 30 days",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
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

            // Progress (for active loans)
            if (loan.status == LoanStatus.ACTIVE || loan.status == LoanStatus.DISBURSED) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Repaid", style = MaterialTheme.typography.bodySmall)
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
                }

                // Remaining balance
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Remaining", fontWeight = FontWeight.Medium)
                    Text(
                        "R${String.format("%.2f", loan.remainingBalance)}",
                        fontWeight = FontWeight.Bold,
                        color = if (loan.remainingBalance > 0) Color(0xFFD32F2F) else Color(0xFF4CAF50)
                    )
                }

                // Make Payment Button
                if (loan.remainingBalance > 0) {
                    Button(
                        onClick = onMakePayment,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Payment, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Make Repayment")
                    }
                }
            }

            // For pending loans
            if (loan.status == LoanStatus.PENDING) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.HourglassTop, contentDescription = null, tint = Color(0xFFFF9800))
                        Text("Awaiting admin approval", color = Color(0xFFFF9800))
                    }
                }
            }

            // For rejected loans
            if (loan.status == LoanStatus.REJECTED && loan.rejectionReason != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Cancel, contentDescription = null, tint = Color(0xFFD32F2F))
                        Text("Rejected: ${loan.rejectionReason}", color = Color(0xFFD32F2F))
                    }
                }
            }

            // For completed loans
            if (loan.status == LoanStatus.COMPLETED) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF4CAF50))
                        Text("Fully repaid!", color = Color(0xFF4CAF50))
                    }
                }
            }
        }
    }
}
