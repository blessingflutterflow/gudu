package com.lokaleza.gudustokvel.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContactPage
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Help
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Construction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokaleza.gudustokvel.ui.components.ActionCard
import com.lokaleza.gudustokvel.ui.components.PrimaryButton
import com.lokaleza.gudustokvel.ui.theme.BackgroundDark
import com.lokaleza.gudustokvel.ui.theme.SurfaceDark
import com.lokaleza.gudustokvel.ui.theme.Primary
import com.lokaleza.gudustokvel.ui.theme.PlusJakartaSans
import com.lokaleza.gudustokvel.ui.theme.TextWhite
import com.lokaleza.gudustokvel.ui.theme.TextWhite10
import com.lokaleza.gudustokvel.ui.theme.TextWhite20
import com.lokaleza.gudustokvel.ui.theme.TextWhite40
import com.lokaleza.gudustokvel.ui.theme.TextWhite60

@Composable
fun AuthScreen(
    onContinue: () -> Unit = {},
    onSendCode: (String) -> Unit = {},
    onJoinStokvel: () -> Unit,
    onStartStokvel: () -> Unit,
    onSignInWithEmail: (String, String) -> Unit = { _, _ -> },
    onSignUpWithEmail: (String, String) -> Unit = { _, _ -> },
    isLoading: Boolean = false,
    errorMessage: String? = null,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Email, 1 = Phone
    var phoneNumber by remember { mutableStateOf("") }
    var isPhoneFocused by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var isEmailFocused by remember { mutableStateOf(false) }
    var isPasswordFocused by remember { mutableStateOf(false) }
    val isEmailValid = email.contains("@") && email.contains(".") && password.length >= 6

    // Format phone number to include +27 for South Africa
    fun formatPhoneNumber(input: String): String {
        // Remove any non-digit characters first
        var digits = input.filter { it.isDigit() }

        // Remove leading 0 if present (e.g., 082 -> 82)
        if (digits.startsWith("0")) {
            digits = digits.substring(1)
        }
        // Remove leading 27 if present (user typed country code)
        if (digits.startsWith("27")) {
            digits = digits.substring(2)
        }

        return "+27$digits"
    }

    // Clean phone input - only allow digits, remove leading 0 or 27
    fun cleanPhoneInput(input: String): String {
        val digits = input.filter { it.isDigit() }
        return when {
            digits.startsWith("0") -> digits.substring(1)
            digits.startsWith("27") && digits.length > 2 -> digits.substring(2)
            else -> digits
        }.take(9) // SA numbers are 9 digits after country code
    }

    val isPhoneValid = phoneNumber.length >= 9

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        // Background gradient blobs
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
        Box(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .size(300.dp)
                .blur(80.dp)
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
                .verticalScroll(rememberScrollState())
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(
                                color = Primary.copy(alpha = 0.1f),
                                shape = CircleShape
                            )
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Savings,
                            contentDescription = null,
                            tint = Primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = "Stokvel",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextWhite
                    )
                }

                IconButton(onClick = { /* Help action */ }) {
                    Icon(
                        imageVector = Icons.Outlined.Help,
                        contentDescription = "Help",
                        tint = TextWhite60
                    )
                }
            }

            // Main content
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Hero text
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = buildAnnotatedString {
                            append("Let's get your\n")
                            withStyle(
                                style = SpanStyle(
                                    color = Primary,
                                    fontWeight = FontWeight.Bold
                                )
                            ) {
                                append("money moving.")
                            }
                        },
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 40.sp,
                        lineHeight = 44.sp,
                        color = TextWhite
                    )

                    Text(
                        text = "Enter your details to track, save, and grow your wealth together.",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Normal,
                        fontSize = 16.sp,
                        lineHeight = 24.sp,
                        color = TextWhite60
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // ── Auth method toggle ─────────────────────────────────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(color = TextWhite.copy(alpha = 0.05f), shape = RoundedCornerShape(50.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    listOf("Email", "Phone").forEachIndexed { index, label ->
                        val isSelected = selectedTab == index
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .background(
                                    color = if (isSelected) Primary else androidx.compose.ui.graphics.Color.Transparent,
                                    shape = RoundedCornerShape(50.dp)
                                )
                                .clickable { selectedTab = index }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (index == 0) Icons.Outlined.Email else Icons.Outlined.Phone,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = if (isSelected) BackgroundDark else TextWhite40
                                )
                                Text(
                                    text = label,
                                    fontFamily = PlusJakartaSans,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = if (isSelected) BackgroundDark else TextWhite40
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (selectedTab == 1) {
                    // ── Phone tab — Under construction ─────────────────────
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(color = TextWhite.copy(alpha = 0.04f), shape = RoundedCornerShape(20.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Construction,
                            contentDescription = null,
                            tint = Primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Under Construction",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = TextWhite
                        )
                        Text(
                            text = "Phone authentication is coming soon. Please use email to sign in for now.",
                            fontFamily = PlusJakartaSans,
                            fontSize = 14.sp,
                            color = TextWhite40,
                            textAlign = TextAlign.Center,
                            lineHeight = 20.sp
                        )
                    }
                } else {
                    // ── Email tab ──────────────────────────────────────────
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Email field
                        Column {
                            Text(
                                text = "Email address",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = TextWhite.copy(alpha = 0.8f),
                                modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .background(color = TextWhite.copy(alpha = 0.05f), shape = CircleShape)
                                    .border(width = 1.dp, color = if (isEmailFocused) Primary else TextWhite10, shape = CircleShape)
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BasicTextField(
                                    value = email,
                                    onValueChange = { email = it },
                                    modifier = Modifier.weight(1f).onFocusChanged { isEmailFocused = it.isFocused },
                                    enabled = !isLoading,
                                    textStyle = TextStyle(fontFamily = PlusJakartaSans, fontSize = 16.sp, color = TextWhite),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                    cursorBrush = SolidColor(Primary),
                                    decorationBox = { innerTextField ->
                                        if (email.isEmpty()) Text("you@example.com", fontFamily = PlusJakartaSans, fontSize = 16.sp, color = TextWhite20)
                                        innerTextField()
                                    }
                                )
                                Icon(imageVector = Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(24.dp), tint = if (isEmailFocused) Primary else TextWhite20)
                            }
                        }

                        // Password field
                        Column {
                            Text(
                                text = "Password",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = TextWhite.copy(alpha = 0.8f),
                                modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(64.dp)
                                    .background(color = TextWhite.copy(alpha = 0.05f), shape = CircleShape)
                                    .border(width = 1.dp, color = if (isPasswordFocused) Primary else TextWhite10, shape = CircleShape)
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BasicTextField(
                                    value = password,
                                    onValueChange = { password = it },
                                    modifier = Modifier.weight(1f).onFocusChanged { isPasswordFocused = it.isFocused },
                                    enabled = !isLoading,
                                    textStyle = TextStyle(fontFamily = PlusJakartaSans, fontSize = 16.sp, color = TextWhite),
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                                    cursorBrush = SolidColor(Primary),
                                    decorationBox = { innerTextField ->
                                        if (password.isEmpty()) Text("Min. 6 characters", fontFamily = PlusJakartaSans, fontSize = 16.sp, color = TextWhite20)
                                        innerTextField()
                                    }
                                )
                            }
                        }

                        // Error message
                        if (errorMessage != null) {
                            Text(text = errorMessage, fontFamily = PlusJakartaSans, fontWeight = FontWeight.Medium, fontSize = 14.sp, color = com.lokaleza.gudustokvel.ui.theme.ErrorRed, textAlign = TextAlign.Center)
                        }

                        // Sign In button
                        PrimaryButton(
                            text = if (isLoading) "Signing in..." else "Sign In",
                            onClick = { onSignInWithEmail(email, password) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = isEmailValid && !isLoading
                        )

                        // Sign Up button
                        androidx.compose.material3.OutlinedButton(
                            onClick = { onSignUpWithEmail(email, password) },
                            enabled = isEmailValid && !isLoading,
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                            border = androidx.compose.foundation.BorderStroke(1.dp, Primary.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = if (isLoading) "Creating account..." else "Create Account",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 16.sp,
                                color = Primary,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )
                        }

                        if (isLoading) {
                            androidx.compose.material3.CircularProgressIndicator(color = Primary, modifier = Modifier.size(24.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Divider with text
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        thickness = 1.dp,
                        color = TextWhite10
                    )
                    Text(
                        text = "OR START NEW",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        letterSpacing = 1.2.sp,
                        color = TextWhite40
                    )
                    HorizontalDivider(
                        modifier = Modifier.weight(1f),
                        thickness = 1.dp,
                        color = TextWhite10
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Action cards
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ActionCard(
                        title = "Join a Stokvel",
                        subtitle = "Got an invite code? Enter here.",
                        icon = Icons.Outlined.Groups,
                        onClick = onJoinStokvel,
                        modifier = Modifier.weight(1f)
                    )

                    ActionCard(
                        title = "Start a Stokvel",
                        subtitle = "Be the admin and manage funds.",
                        icon = Icons.Outlined.Add,
                        onClick = onStartStokvel,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Footer text
                Text(
                    text = buildAnnotatedString {
                        append("By continuing, you agree to our ")
                        withStyle(
                            style = SpanStyle(
                                color = Primary.copy(alpha = 0.7f)
                            )
                        ) {
                            append("Terms")
                        }
                        append(" and ")
                        withStyle(
                            style = SpanStyle(
                                color = Primary.copy(alpha = 0.7f)
                            )
                        ) {
                            append("Privacy Policy")
                        }
                        append(".")
                    },
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = TextWhite.copy(alpha = 0.3f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
