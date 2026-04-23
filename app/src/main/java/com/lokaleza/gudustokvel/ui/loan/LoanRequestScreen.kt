package com.lokaleza.gudustokvel.ui.loan

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lokaleza.gudustokvel.data.model.*
import com.lokaleza.gudustokvel.ui.theme.BackgroundDark
import com.lokaleza.gudustokvel.ui.theme.SurfaceDark
import com.lokaleza.gudustokvel.ui.theme.TextWhite
import com.lokaleza.gudustokvel.ui.theme.TextWhite40
import com.lokaleza.gudustokvel.ui.theme.Primary
import com.lokaleza.gudustokvel.ui.theme.PlusJakartaSans
import com.lokaleza.gudustokvel.viewmodel.LoanViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

// Bank data class for dropdown
private data class Bank(
    val name: String,
    val code: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoanRequestScreen(
    stokvelId: String,
    profileId: String,
    memberName: String,
    hasValidBankDetails: Boolean = true,
    onBack: () -> Unit,
    onSuccess: () -> Unit,
    loanViewModel: LoanViewModel = viewModel()
) {
    val loanState by loanViewModel.loanState.collectAsState()
    var amount by remember { mutableStateOf("") }

    // Fixed loan terms - no user selection needed
    val termMonths = 1  // Always 30 days
    val interestRate = 0.30  // Always 30%
    val interestType = InterestType.FIXED
    val repaymentType = RepaymentType.LUMP_SUM

    // Bank details state
    var banks by remember { mutableStateOf<List<Bank>>(emptyList()) }
    var selectedBank by remember { mutableStateOf<Bank?>(null) }
    var accountNumber by remember { mutableStateOf("") }
    var accountName by remember { mutableStateOf("") }
    var isFetchingBanks by remember { mutableStateOf(false) }
    var bankDropdownExpanded by remember { mutableStateOf(false) }
    var bankError by remember { mutableStateOf<String?>(null) }

    val client = remember { OkHttpClient() }

    // Fetch banks on screen load
    LaunchedEffect(Unit) {
        loanViewModel.checkEligibility(stokvelId, profileId)

        // Fetch banks
        isFetchingBanks = true
        try {
            val result = withContext(Dispatchers.IO) {
                val request = Request.Builder()
                    .url("https://us-central1-gudu-stokvel.cloudfunctions.net/getBanks")
                    .get()
                    .build()

                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) {
                        val jsonResponse = JSONObject(response.body?.string() ?: "{}")
                        if (jsonResponse.optBoolean("success", false)) {
                            val banksArray = jsonResponse.getJSONArray("banks")
                            val bankList = mutableListOf<Bank>()
                            for (i in 0 until banksArray.length()) {
                                val bankObj = banksArray.getJSONObject(i)
                                bankList.add(Bank(
                                    name = bankObj.getString("name"),
                                    code = bankObj.getString("code")
                                ))
                            }
                            bankList.sortedBy { it.name }
                        } else {
                            emptyList()
                        }
                    } else {
                        emptyList()
                    }
                }
            }
            banks = result
        } catch (e: Exception) {
            Log.e("LoanRequest", "Error fetching banks: ${e.message}")
            bankError = "Failed to load banks"
        } finally {
            isFetchingBanks = false
        }
    }

    // Calculate loan preview (simple: principal + 30%)
    val loanPreview = remember(amount) {
        val principal = amount.toDoubleOrNull() ?: 0.0
        if (principal > 0) {
            val totalInterest = principal * interestRate
            val totalAmount = principal + totalInterest
            Triple(totalInterest, totalAmount, totalAmount) // monthlyPayment = totalAmount (lump sum)
        } else null
    }

    // Handle success
    LaunchedEffect(loanState.successMessage) {
        if (loanState.successMessage != null) {
            onSuccess()
        }
    }

    Scaffold(
        containerColor = BackgroundDark,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Request Loan",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        color = TextWhite
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = TextWhite)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BackgroundDark)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BackgroundDark)
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Bank Details Not Set Warning (blocks loan requests)
            if (!hasValidBankDetails) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.border(1.dp, Color(0xFFD32F2F).copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            Icons.Outlined.AccountBalance,
                            contentDescription = null,
                            tint = Color(0xFFD32F2F),
                            modifier = Modifier.size(48.dp)
                        )

                        Text(
                            text = "Loans Unavailable",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFD32F2F)
                        )

                        Text(
                            text = "The stokvel admin has not set up their bank details yet. Loan requests are blocked until bank details are configured.",
                            fontFamily = PlusJakartaSans,
                            color = TextWhite40,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = "Please contact your stokvel admin to set up bank details.",
                            fontFamily = PlusJakartaSans,
                            color = TextWhite40,
                            textAlign = TextAlign.Center
                        )

                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F))
                        ) {
                            Text("Go Back", fontFamily = PlusJakartaSans)
                        }
                    }
                }
                return@Scaffold
            }

            // Eligibility Card
            loanState.eligibility?.let { eligibility ->
                EligibilityCard(eligibility = eligibility)
            }

            // Error Message
            loanState.error?.let { error ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.border(1.dp, Color(0xFFD32F2F).copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFD32F2F))
                        Text(error, color = Color(0xFFD32F2F), fontFamily = PlusJakartaSans)
                    }
                }
            }

            // Only show form if eligible
            if (loanState.eligibility?.isEligible == true) {
                // Loan Terms Info Card
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.border(1.dp, Primary.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Loan Terms",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            color = Primary
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Interest Rate:", fontFamily = PlusJakartaSans, color = TextWhite40)
                            Text("30%", fontFamily = PlusJakartaSans, fontWeight = FontWeight.Bold, color = TextWhite)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Repayment:", fontFamily = PlusJakartaSans, color = TextWhite40)
                            Text("30 days (Lump Sum)", fontFamily = PlusJakartaSans, fontWeight = FontWeight.Bold, color = TextWhite)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Interest Split:", fontFamily = PlusJakartaSans, color = TextWhite40)
                            Text("15% Pool / 15% to Members", fontFamily = PlusJakartaSans, fontWeight = FontWeight.Bold, color = TextWhite)
                        }
                    }
                }

                // Amount Input
                val textFieldColors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextWhite,
                    unfocusedTextColor = TextWhite,
                    focusedBorderColor = Primary,
                    unfocusedBorderColor = TextWhite40,
                    focusedLabelColor = Primary,
                    unfocusedLabelColor = TextWhite40,
                    cursorColor = Primary,
                    focusedPlaceholderColor = TextWhite40,
                    unfocusedPlaceholderColor = TextWhite40,
                    focusedSupportingTextColor = TextWhite40,
                    unfocusedSupportingTextColor = TextWhite40
                )

                OutlinedTextField(
                    value = amount,
                    onValueChange = { newValue ->
                        if (newValue.isEmpty() || newValue.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amount = newValue
                        }
                    },
                    label = { Text("Loan Amount (R)", fontFamily = PlusJakartaSans) },
                    placeholder = { Text("Enter amount", fontFamily = PlusJakartaSans) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = textFieldColors,
                    supportingText = {
                        Text(
                            "Max: R${String.format("%.2f", loanState.eligibility?.maxLoanAmount ?: 0.0)}",
                            fontFamily = PlusJakartaSans
                        )
                    }
                )

                // Bank Details Section for Disbursement
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = TextWhite40.copy(alpha = 0.3f)
                )

                Text(
                    "Bank Details for Disbursement",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    color = TextWhite
                )
                Text(
                    "Enter your bank account where the loan will be deposited",
                    fontFamily = PlusJakartaSans,
                    color = TextWhite40
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Bank Selection Dropdown
                ExposedDropdownMenuBox(
                    expanded = bankDropdownExpanded,
                    onExpandedChange = { if (!isFetchingBanks) bankDropdownExpanded = it }
                ) {
                    OutlinedTextField(
                        value = selectedBank?.name ?: "",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Select Bank", fontFamily = PlusJakartaSans) },
                        placeholder = { Text(if (isFetchingBanks) "Loading banks..." else "Choose your bank", fontFamily = PlusJakartaSans) },
                        trailingIcon = {
                            if (isFetchingBanks) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Primary)
                            } else {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = bankDropdownExpanded)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(),
                        singleLine = true,
                        colors = textFieldColors
                    )
                    ExposedDropdownMenu(
                        expanded = bankDropdownExpanded,
                        onDismissRequest = { bankDropdownExpanded = false },
                        modifier = Modifier.background(SurfaceDark)
                    ) {
                        banks.forEach { bank ->
                            DropdownMenuItem(
                                text = { Text(bank.name, fontFamily = PlusJakartaSans, color = TextWhite) },
                                onClick = {
                                    selectedBank = bank
                                    bankDropdownExpanded = false
                                }
                            )
                        }
                    }
                }

                // Account Number Input
                OutlinedTextField(
                    value = accountNumber,
                    onValueChange = { newValue ->
                        if (newValue.all { it.isDigit() } && newValue.length <= 15) {
                            accountNumber = newValue
                        }
                    },
                    label = { Text("Account Number", fontFamily = PlusJakartaSans) },
                    placeholder = { Text("Enter your account number", fontFamily = PlusJakartaSans) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = textFieldColors
                )

                // Account Holder Name
                OutlinedTextField(
                    value = accountName,
                    onValueChange = { accountName = it },
                    label = { Text("Account Holder Name", fontFamily = PlusJakartaSans) },
                    placeholder = { Text("Name as it appears on account", fontFamily = PlusJakartaSans) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    colors = textFieldColors
                )

                if (bankError != null) {
                    Text(
                        text = bankError!!,
                        color = Color(0xFFD32F2F),
                        fontFamily = PlusJakartaSans
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = TextWhite40.copy(alpha = 0.3f)
                )

                // Loan Preview
                loanPreview?.let { (totalInterest, totalAmount, _) ->
                    LoanPreviewCard(
                        principal = amount.toDoubleOrNull() ?: 0.0,
                        totalInterest = totalInterest,
                        totalAmount = totalAmount
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Submit Button
                Button(
                    onClick = {
                        val principal = amount.toDoubleOrNull() ?: return@Button
                        val bank = selectedBank ?: return@Button
                        if (accountNumber.isEmpty() || accountName.isEmpty()) return@Button

                        loanViewModel.requestLoan(
                            stokvelId = stokvelId,
                            profileId = profileId,
                            memberName = memberName,
                            principalAmount = principal,
                            termMonths = termMonths,
                            interestRate = interestRate,
                            interestType = interestType,
                            repaymentType = repaymentType,
                            borrowerBankCode = bank.code,
                            borrowerBankName = bank.name,
                            borrowerAccountNumber = accountNumber,
                            borrowerAccountName = accountName
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Primary),
                    enabled = !loanState.isLoading &&
                              (amount.toDoubleOrNull() ?: 0.0) > 0 &&
                              (amount.toDoubleOrNull() ?: 0.0) <= (loanState.eligibility?.maxLoanAmount ?: 0.0) &&
                              selectedBank != null &&
                              accountNumber.isNotEmpty() &&
                              accountName.isNotEmpty()
                ) {
                    if (loanState.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color.White
                        )
                    } else {
                        Text("Submit Loan Request", fontFamily = PlusJakartaSans, fontWeight = FontWeight.Bold)
                    }
                }

                // Info Note
                Card(
                    colors = CardDefaults.cardColors(containerColor = SurfaceDark),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.border(1.dp, TextWhite40.copy(alpha = 0.2f), RoundedCornerShape(12.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.Info, contentDescription = null, tint = TextWhite40)
                        Text(
                            "Your loan request will be reviewed by the stokvel admin. " +
                            "Once approved, funds will be disbursed to your bank account. " +
                            "Repayment is due in 30 days.",
                            fontFamily = PlusJakartaSans,
                            color = TextWhite40
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EligibilityCard(eligibility: LoanEligibility) {
    val borderColor = if (eligibility.isEligible) Color(0xFF4CAF50) else Color(0xFFFF9800)

    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.border(1.dp, borderColor.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    if (eligibility.isEligible) Icons.Default.CheckCircle else Icons.Default.Warning,
                    contentDescription = null,
                    tint = if (eligibility.isEligible) Color(0xFF4CAF50) else Color(0xFFFF9800)
                )
                Text(
                    if (eligibility.isEligible) "You're eligible for a loan!" else "Not eligible",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    color = if (eligibility.isEligible) Color(0xFF4CAF50) else Color(0xFFFF9800)
                )
            }

            if (eligibility.isEligible) {
                Text(
                    "Maximum loan amount: R${String.format("%.2f", eligibility.maxLoanAmount)}",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    color = TextWhite
                )
            } else {
                Text(
                    eligibility.reason ?: "Cannot determine eligibility",
                    fontFamily = PlusJakartaSans,
                    color = TextWhite
                )
            }

            HorizontalDivider(color = TextWhite40.copy(alpha = 0.3f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Your Contributions", fontFamily = PlusJakartaSans, color = TextWhite40)
                    Text("R${String.format("%.2f", eligibility.memberContributions)}", fontFamily = PlusJakartaSans, fontWeight = FontWeight.Bold, color = TextWhite)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Active Loans", fontFamily = PlusJakartaSans, color = TextWhite40)
                    Text("${eligibility.activeLoansCount}", fontFamily = PlusJakartaSans, fontWeight = FontWeight.Bold, color = TextWhite)
                }
            }
        }
    }
}

@Composable
private fun LoanPreviewCard(
    principal: Double,
    totalInterest: Double,
    totalAmount: Double
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = SurfaceDark),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.border(1.dp, Primary.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                "Loan Summary",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                color = Primary
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("You Borrow", fontFamily = PlusJakartaSans, color = TextWhite40)
                Text("R${String.format("%.2f", principal)}", fontFamily = PlusJakartaSans, fontWeight = FontWeight.Medium, color = TextWhite)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Interest (30%)", fontFamily = PlusJakartaSans, color = TextWhite40)
                Text("R${String.format("%.2f", totalInterest)}", fontFamily = PlusJakartaSans, fontWeight = FontWeight.Medium, color = TextWhite)
            }

            HorizontalDivider(color = TextWhite40.copy(alpha = 0.3f))

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("You Pay Back", fontFamily = PlusJakartaSans, fontWeight = FontWeight.Bold, color = TextWhite)
                Text("R${String.format("%.2f", totalAmount)}", fontFamily = PlusJakartaSans, fontWeight = FontWeight.Bold, color = Primary)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Due in", fontFamily = PlusJakartaSans, color = TextWhite40)
                Text("30 days", fontFamily = PlusJakartaSans, fontWeight = FontWeight.Medium, color = TextWhite)
            }
        }
    }
}
