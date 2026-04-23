package com.lokaleza.gudustokvel.ui.contribution

import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AttachMoney
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import co.paystack.android.Paystack
import co.paystack.android.PaystackSdk
import co.paystack.android.Transaction
import co.paystack.android.model.Card
import co.paystack.android.model.Charge
import com.lokaleza.gudustokvel.data.model.ContributionStatus
import com.lokaleza.gudustokvel.ui.components.PrimaryButton
import com.lokaleza.gudustokvel.ui.components.SecondaryButton
import com.lokaleza.gudustokvel.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContributionScreen(
    stokvelId: String,
    profileId: String,
    stokvelName: String,
    currentBalance: Double,
    onBack: () -> Unit,
    onSuccess: () -> Unit,
    contributionViewModel: com.lokaleza.gudustokvel.viewmodel.ContributionViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val contributionState by contributionViewModel.contributionState.collectAsState()

    var amount by remember { mutableStateOf("") }
    var isInitializingPayment by remember { mutableStateOf(false) }

    // Initialize Paystack SDK
    LaunchedEffect(Unit) {
        PaystackSdk.initialize(context)
        // Set Paystack public key
        PaystackSdk.setPublicKey("pk_test_f67fcb76671f466d110b0ab530e81be6be76d709")

        // Check for pending contributions
        val userId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
        contributionViewModel.checkForPendingContributions(stokvelId, userId)
    }

    // Handle success
    LaunchedEffect(contributionState.successMessage) {
        if (contributionState.successMessage != null) {
            kotlinx.coroutines.delay(2000)
            contributionViewModel.clearSuccess()
            onSuccess()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        // Top Bar
        Surface(
            color = SurfaceDark,
            shadowElevation = 4.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = TextWhite
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column {
                    Text(
                        text = "Contribute to Pool",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = TextWhite
                    )
                    Text(
                        text = stokvelName,
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        color = TextWhite40
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            // Current Pool Balance Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Current Pool Balance",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = TextWhite40
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "R ${String.format("%.2f", currentBalance)}",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        color = Primary
                    )
                }
            }

            // Pending Transaction Warning
            if (contributionState.hasPendingTransaction && contributionState.currentContribution != null) {
                val contribution = contributionState.currentContribution!!
                PendingTransactionCard(
                    contribution = contribution,
                    onCancel = {
                        contributionViewModel.cancelContribution(stokvelId, contribution.id)
                    }
                )
            } else {
                // Amount Input
                OutlinedTextField(
                    value = amount,
                    onValueChange = { newValue ->
                        if (newValue.isEmpty() || newValue.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amount = newValue
                        }
                    },
                    label = {
                        Text(
                            "Amount to Contribute",
                            fontFamily = PlusJakartaSans,
                            color = TextWhite40
                        )
                    },
                    placeholder = {
                        Text(
                            "0.00",
                            fontFamily = PlusJakartaSans,
                            color = TextWhite20
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.AttachMoney,
                            contentDescription = null,
                            tint = Primary
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextWhite,
                        unfocusedTextColor = TextWhite,
                        focusedBorderColor = Primary,
                        unfocusedBorderColor = TextWhite20,
                        cursorColor = Primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                // Info Card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = Primary.copy(alpha = 0.1f)
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = Primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Secure Payment",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextWhite
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Your payment is processed securely through Paystack. The pool balance will update automatically once payment is confirmed.",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Normal,
                                fontSize = 12.sp,
                                color = TextWhite60,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }

                // Continue Button
                PrimaryButton(
                    text = if (isInitializingPayment) "Preparing Payment..." else "Continue to Payment",
                    onClick = {
                        val amountValue = amount.toDoubleOrNull()
                        if (amountValue != null && amountValue > 0) {
                            isInitializingPayment = true
                            contributionViewModel.createContribution(
                                stokvelId = stokvelId,
                                profileId = profileId,
                                amount = amountValue
                            )
                        }
                    },
                    enabled = !isInitializingPayment &&
                            amount.isNotEmpty() &&
                            (amount.toDoubleOrNull() ?: 0.0) > 0 &&
                            !contributionState.hasPendingTransaction,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Payment Status Card
            if (contributionState.paymentInProgress) {
                PaymentStatusCard(status = "processing")
            }

            // Success Message
            contributionState.successMessage?.let { message ->
                SuccessCard(message = message)
            }

            // Error Message
            contributionState.error?.let { error ->
                ErrorCard(
                    message = error,
                    onDismiss = { contributionViewModel.clearError() }
                )
            }
        }
    }

    // Launch Paystack payment when contribution is created
    LaunchedEffect(contributionState.currentContribution) {
        val contribution = contributionState.currentContribution
        if (contribution != null &&
            contribution.status == ContributionStatus.PENDING &&
            isInitializingPayment
        ) {
            isInitializingPayment = false

            // Use contribution.idempotencyKey as Paystack reference
            // This ensures idempotency
            val charge = Charge()
            charge.amount = (contribution.amount * 100).toInt() // Convert to cents
            charge.currency = "ZAR" // South African Rand

            // Get user email or use phone number as fallback
            val currentUser = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser
            val userEmail = currentUser?.email?.takeIf { it.isNotBlank() }
                ?: currentUser?.phoneNumber?.replace("+", "")?.takeIf { it.isNotBlank() }?.let { "$it@gudustokvel.app" }
                ?: "${currentUser?.uid ?: "user"}@gudustokvel.app"
            charge.email = userEmail

            charge.reference = contribution.idempotencyKey

            // Launch Paystack payment UI
            if (activity != null) {
                PaystackSdk.chargeCard(
                    activity,
                    charge,
                    object : Paystack.TransactionCallback {
                        override fun onSuccess(transaction: Transaction) {
                            // Payment successful, update to processing
                            contributionViewModel.markAsProcessing(
                                stokvelId = stokvelId,
                                contributionId = contribution.id,
                                paystackReference = transaction.reference
                            )
                        }

                        override fun beforeValidate(transaction: Transaction) {
                            // Transaction started
                        }

                        override fun onError(error: Throwable, transaction: Transaction) {
                            // Payment failed
                            contributionViewModel.markAsFailed(
                                stokvelId = stokvelId,
                                contributionId = contribution.id,
                                reason = error.message ?: "Payment failed"
                            )
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun PendingTransactionCard(
    contribution: com.lokaleza.gudustokvel.data.model.Contribution,
    onCancel: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = androidx.compose.ui.graphics.Color(0xFFFFA000).copy(alpha = 0.1f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Warning,
                    contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color(0xFFFFA000),
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = "Payment in Progress",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = TextWhite
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "You have a pending payment of R${String.format("%.2f", contribution.amount)}",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                color = TextWhite60
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Status: ${contribution.status.value.uppercase()}",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = TextWhite40
            )

            Spacer(modifier = Modifier.height(16.dp))

            if (contribution.status == ContributionStatus.PENDING ||
                contribution.status == ContributionStatus.PROCESSING) {
                SecondaryButton(
                    text = "Cancel Payment",
                    onClick = onCancel,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun PaymentStatusCard(status: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CircularProgressIndicator(
                color = Primary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Processing Payment...",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = TextWhite
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Waiting for payment confirmation from your bank",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                color = TextWhite40,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun SuccessCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = SuccessGreen.copy(alpha = 0.1f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = null,
                tint = SuccessGreen,
                modifier = Modifier.size(24.dp)
            )
            Text(
                text = message,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp,
                color = TextWhite
            )
        }
    }
}

@Composable
private fun ErrorCard(message: String, onDismiss: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = ErrorRed.copy(alpha = 0.1f)
        ),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Warning,
                contentDescription = null,
                tint = ErrorRed,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = message,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = TextWhite
                )
            }
            TextButton(onClick = onDismiss) {
                Text(
                    "Dismiss",
                    fontFamily = PlusJakartaSans,
                    color = Primary
                )
            }
        }
    }
}
