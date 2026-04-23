package com.lokaleza.gudustokvel.ui.stokvel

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
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Numbers
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokaleza.gudustokvel.ui.components.PrimaryButton
import com.lokaleza.gudustokvel.ui.components.StokvelTextField
import com.lokaleza.gudustokvel.ui.theme.BackgroundDark
import com.lokaleza.gudustokvel.ui.theme.ErrorRed
import com.lokaleza.gudustokvel.ui.theme.Primary
import com.lokaleza.gudustokvel.ui.theme.PlusJakartaSans
import com.lokaleza.gudustokvel.ui.theme.SuccessGreen
import com.lokaleza.gudustokvel.ui.theme.SurfaceDark
import com.lokaleza.gudustokvel.ui.theme.TextWhite
import com.lokaleza.gudustokvel.ui.theme.TextWhite60
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class Bank(
    val name: String,
    val code: String
)

@Composable
fun CreateStokvelScreen(
    onCreate: (name: String, description: String, requiresApproval: Boolean, bankCode: String, bankName: String, accountNumber: String, accountName: String) -> Unit,
    onBack: () -> Unit,
    isLoading: Boolean = false,
    errorMessage: String? = null,
    successMessage: String? = null,
    generatedInviteCode: String? = null,
    modifier: Modifier = Modifier
) {
    var stokvelName by remember { mutableStateOf("") }
    var stokvelDescription by remember { mutableStateOf("") }
    var requiresApproval by remember { mutableStateOf(true) }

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
            Log.e("CreateStokvel", "Error fetching banks: ${e.message}")
            bankError = "Failed to load banks. Please try again."
        } finally {
            isFetchingBanks = false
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

            // Title and description
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Create a Stokvel",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    color = TextWhite
                )

                Text(
                    text = "Set up your stokvel and invite members to join",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    color = TextWhite60,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            // Stokvel name input
            StokvelTextField(
                value = stokvelName,
                onValueChange = { newValue ->
                    if (newValue.length <= 50) {
                        stokvelName = newValue
                    }
                },
                label = "Stokvel Name",
                placeholder = "e.g. Family Savings Group",
                icon = Icons.Outlined.Groups,
                enabled = !isLoading && generatedInviteCode == null
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Description input
            StokvelTextField(
                value = stokvelDescription,
                onValueChange = { newValue ->
                    if (newValue.length <= 200) {
                        stokvelDescription = newValue
                    }
                },
                label = "Description",
                placeholder = "Brief description of your stokvel",
                icon = Icons.Outlined.Description,
                singleLine = false,
                enabled = !isLoading && generatedInviteCode == null
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Bank Details Section
            Text(
                text = "Admin Bank Details",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                color = TextWhite
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Required for receiving loan interest payouts",
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = TextWhite60
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Bank Selection Dropdown
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceDark, shape = RoundedCornerShape(16.dp))
                        .clickable(enabled = !isLoading && generatedInviteCode == null && !isFetchingBanks) {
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
                enabled = !isLoading && generatedInviteCode == null
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Account Name Input
            StokvelTextField(
                value = accountName,
                onValueChange = { newValue ->
                    if (newValue.length <= 100) {
                        accountName = newValue
                    }
                },
                label = "Account Holder Name",
                placeholder = "Enter account holder name",
                icon = Icons.Outlined.Person,
                enabled = !isLoading && generatedInviteCode == null
            )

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

            Spacer(modifier = Modifier.height(24.dp))

            // Require approval toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceDark, shape = RoundedCornerShape(16.dp))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Require Approval",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        color = TextWhite
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "New members need admin approval to join",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        color = TextWhite60
                    )
                }

                Switch(
                    checked = requiresApproval,
                    onCheckedChange = {
                        if (!isLoading && generatedInviteCode == null) {
                            requiresApproval = it
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Primary,
                        checkedTrackColor = Primary.copy(alpha = 0.5f),
                        uncheckedThumbColor = TextWhite60,
                        uncheckedTrackColor = SurfaceDark
                    ),
                    enabled = !isLoading && generatedInviteCode == null
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Error message
            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = ErrorRed,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Success message with invite code
            if (successMessage != null && generatedInviteCode != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SuccessGreen.copy(alpha = 0.1f), shape = RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = successMessage,
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 14.sp,
                        color = SuccessGreen,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = "Your Invite Code",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = TextWhite60
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = generatedInviteCode,
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp,
                        color = Primary,
                        letterSpacing = 4.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "Share this code with members to invite them",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Normal,
                        fontSize = 12.sp,
                        color = TextWhite60,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            Spacer(modifier = Modifier.weight(1f))

            // Create button
            if (generatedInviteCode == null) {
                PrimaryButton(
                    text = if (isLoading) "Creating..." else "Create Stokvel",
                    onClick = {
                        onCreate(
                            stokvelName,
                            stokvelDescription,
                            requiresApproval,
                            selectedBank?.code ?: "",
                            selectedBank?.name ?: "",
                            accountNumber,
                            accountName
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = stokvelName.isNotBlank() &&
                             stokvelDescription.isNotBlank() &&
                             selectedBank != null &&
                             accountNumber.length >= 10 &&
                             accountName.isNotBlank() &&
                             !isLoading
                )
            } else {
                // Share/Done buttons after creation
                PrimaryButton(
                    text = "Done",
                    onClick = onBack,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Loading indicator
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = Primary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Help text
            if (generatedInviteCode == null) {
                Text(
                    text = "As the creator, you will automatically become the admin of this stokvel. Your bank details are required to receive your share of loan interest.",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = TextWhite.copy(alpha = 0.4f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
