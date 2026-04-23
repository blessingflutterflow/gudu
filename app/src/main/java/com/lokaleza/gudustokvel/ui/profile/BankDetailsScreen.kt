package com.lokaleza.gudustokvel.ui.profile

import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokaleza.gudustokvel.data.model.AdminBankDetails
import com.lokaleza.gudustokvel.data.model.Stokvel
import com.lokaleza.gudustokvel.ui.components.PrimaryButton
import com.lokaleza.gudustokvel.ui.components.StokvelTextField
import com.lokaleza.gudustokvel.ui.stokvel.Bank
import com.lokaleza.gudustokvel.ui.theme.BackgroundDark
import com.lokaleza.gudustokvel.ui.theme.ErrorRed
import com.lokaleza.gudustokvel.ui.theme.PlusJakartaSans
import com.lokaleza.gudustokvel.ui.theme.Primary
import com.lokaleza.gudustokvel.ui.theme.SuccessGreen
import com.lokaleza.gudustokvel.ui.theme.SurfaceDark
import com.lokaleza.gudustokvel.ui.theme.TextWhite
import com.lokaleza.gudustokvel.ui.theme.TextWhite40
import com.lokaleza.gudustokvel.ui.theme.TextWhite60
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

@Composable
fun BankDetailsScreen(
    stokvel: Stokvel,
    onSave: (bankCode: String, bankName: String, accountNumber: String, accountName: String) -> Unit,
    onBack: () -> Unit,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    successMessage: String? = null,
    modifier: Modifier = Modifier
) {
    // Initialize with existing bank details
    val existingDetails = stokvel.adminBankDetails

    var banks by remember { mutableStateOf<List<Bank>>(emptyList()) }
    var selectedBank by remember {
        mutableStateOf(
            if (existingDetails != null && existingDetails.bankCode.isNotEmpty()) {
                Bank(name = existingDetails.bankName, code = existingDetails.bankCode)
            } else null
        )
    }
    var accountNumber by remember { mutableStateOf(existingDetails?.accountNumber ?: "") }
    var accountName by remember { mutableStateOf(existingDetails?.accountName ?: "") }  // Manual entry
    var verifiedAccountName by remember { mutableStateOf(existingDetails?.accountName ?: "") }
    var isVerified by remember { mutableStateOf(existingDetails?.verified ?: false) }
    var isFetchingBanks by remember { mutableStateOf(false) }
    var bankDropdownExpanded by remember { mutableStateOf(false) }
    var bankError by remember { mutableStateOf<String?>(null) }

    val client = remember { OkHttpClient() }

    // Fetch banks on screen load
    LaunchedEffect(Unit) {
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
            Log.e("BankDetails", "Error fetching banks: ${e.message}")
            bankError = "Failed to load banks. Please try again."
        } finally {
            isFetchingBanks = false
        }
    }

    // Reset verification when bank or account changes (only if different from original)
    LaunchedEffect(selectedBank, accountNumber) {
        val originalBankCode = existingDetails?.bankCode ?: ""
        val originalAccountNumber = existingDetails?.accountNumber ?: ""

        if (selectedBank?.code != originalBankCode || accountNumber != originalAccountNumber) {
            if (isVerified && (selectedBank?.code != existingDetails?.bankCode || accountNumber != existingDetails?.accountNumber)) {
                isVerified = false
                verifiedAccountName = ""
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        // Background gradient blob
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(400.dp)
                .blur(100.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Primary.copy(alpha = 0.05f),
                            BackgroundDark.copy(alpha = 0f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // Back button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back",
                        tint = TextWhite
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Title
            Text(
                text = "Bank Details",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                color = TextWhite
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Update your bank details for receiving loan interest payouts",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                color = TextWhite60
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Current Details Info (if exists and has valid subaccount)
            if (existingDetails != null && existingDetails.subaccountCode.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SuccessGreen.copy(alpha = 0.1f), shape = RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = null,
                        tint = SuccessGreen,
                        modifier = Modifier.size(24.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = "Current Bank Details",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = SuccessGreen
                        )
                        Text(
                            text = "${existingDetails.bankName} - ${existingDetails.accountNumber}",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = TextWhite
                        )
                        Text(
                            text = existingDetails.accountName,
                            fontFamily = PlusJakartaSans,
                            fontSize = 12.sp,
                            color = TextWhite60
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            } else {
                // Warning if no bank details
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ErrorRed.copy(alpha = 0.1f), shape = RoundedCornerShape(12.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Warning,
                        contentDescription = null,
                        tint = ErrorRed,
                        modifier = Modifier.size(24.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = "Bank Details Required",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp,
                            color = ErrorRed
                        )
                        Text(
                            text = "Members cannot request loans until you set up your bank details",
                            fontFamily = PlusJakartaSans,
                            fontSize = 12.sp,
                            color = TextWhite60
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            // Bank Selection Dropdown
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceDark, shape = RoundedCornerShape(16.dp))
                        .clickable(enabled = !isLoading && !isFetchingBanks) {
                            bankDropdownExpanded = true
                        }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccountBalance,
                        contentDescription = null,
                        tint = TextWhite60,
                        modifier = Modifier.size(24.dp)
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Select Bank",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = TextWhite60
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        Text(
                            text = if (isFetchingBanks) "Loading banks..." else (selectedBank?.name ?: "Choose your bank"),
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp,
                            color = if (selectedBank != null) TextWhite else TextWhite60
                        )
                    }

                    if (isFetchingBanks) {
                        CircularProgressIndicator(
                            color = Primary,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.KeyboardArrowDown,
                            contentDescription = "Select",
                            tint = TextWhite60
                        )
                    }
                }

                DropdownMenu(
                    expanded = bankDropdownExpanded,
                    onDismissRequest = { bankDropdownExpanded = false },
                    modifier = Modifier
                        .background(SurfaceDark)
                        .fillMaxWidth(0.9f)
                ) {
                    banks.forEach { bank ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = bank.name,
                                    fontFamily = PlusJakartaSans,
                                    color = TextWhite
                                )
                            },
                            onClick = {
                                selectedBank = bank
                                bankDropdownExpanded = false
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Account Number Input
            StokvelTextField(
                value = accountNumber,
                onValueChange = { newValue ->
                    if (newValue.all { it.isDigit() } && newValue.length <= 15) {
                        accountNumber = newValue
                    }
                },
                label = "Account Number",
                placeholder = "Enter your account number",
                icon = Icons.Outlined.Numbers,
                enabled = !isLoading
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Account Name Input (manual entry)
            StokvelTextField(
                value = if (isVerified) verifiedAccountName else accountName,
                onValueChange = { newValue ->
                    if (!isVerified && newValue.length <= 100) {
                        accountName = newValue
                    }
                },
                label = "Account Holder Name",
                placeholder = "Enter account holder name",
                icon = Icons.Outlined.Person,
                enabled = !isLoading && !isVerified
            )

            // Verification Result
            if (isVerified && verifiedAccountName.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SuccessGreen.copy(alpha = 0.1f), shape = RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Verified",
                        tint = SuccessGreen,
                        modifier = Modifier.size(20.dp)
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Text(
                        text = "Account Verified",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = SuccessGreen
                    )
                }
            }

            // Bank error message
            if (bankError != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = bankError!!,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 12.sp,
                    color = ErrorRed
                )
            }

            // Error message
            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = errorMessage,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = ErrorRed,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Success message
            if (successMessage != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = successMessage,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = SuccessGreen,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            // Save Button
            // Use verified name if available, otherwise use manual entry
            val effectiveAccountName = if (isVerified) verifiedAccountName else accountName

            PrimaryButton(
                text = if (isLoading) "Saving..." else "Save Bank Details",
                onClick = {
                    onSave(
                        selectedBank?.code ?: "",
                        selectedBank?.name ?: "",
                        accountNumber,
                        effectiveAccountName
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = selectedBank != null &&
                         accountNumber.length >= 10 &&
                         effectiveAccountName.isNotBlank() &&
                         !isLoading
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Help text
            Text(
                text = "Your bank details are securely stored and used for receiving your share of loan interest payments.",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = TextWhite40,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
