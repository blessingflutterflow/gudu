package com.lokaleza.gudustokvel.ui.main

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokaleza.gudustokvel.data.model.Profile
import com.lokaleza.gudustokvel.data.model.Stokvel
import com.lokaleza.gudustokvel.ui.components.NotificationBell
import com.lokaleza.gudustokvel.ui.components.PrimaryButton
import com.lokaleza.gudustokvel.ui.components.SecondaryButton
import com.lokaleza.gudustokvel.ui.theme.BackgroundDark
import com.lokaleza.gudustokvel.ui.theme.PlusJakartaSans
import com.lokaleza.gudustokvel.ui.theme.Primary
import com.lokaleza.gudustokvel.ui.theme.PrimaryDark
import com.lokaleza.gudustokvel.ui.theme.PrimaryVariant
import com.lokaleza.gudustokvel.ui.theme.TextDark
import com.lokaleza.gudustokvel.ui.theme.TextDarker
import com.lokaleza.gudustokvel.ui.theme.TextWhite
import com.lokaleza.gudustokvel.ui.theme.TextWhite40

@Composable
fun HomeTab(
    stokvel: Stokvel,
    currentProfile: Profile,
    unreadNotificationCount: Int,
    onContribute: () -> Unit,
    onGetLoan: () -> Unit,
    onNotificationsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        // Background ambient glow
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(400.dp)
                .blur(100.dp)
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Primary.copy(alpha = 0.1f),
                            BackgroundDark.copy(alpha = 0f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Header with greeting and notification bell
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Welcome back,",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        color = TextWhite40
                    )
                    Text(
                        text = currentProfile.displayName,
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = TextWhite
                    )
                }

                NotificationBell(
                    unreadCount = unreadNotificationCount,
                    onClick = onNotificationsClick
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Pool Balance Card (Gold/Primary)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(Primary, PrimaryVariant, PrimaryDark)
                        )
                    )
                    .padding(32.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "TOTAL POOL BALANCE",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.2.sp,
                        color = TextDark
                    )
                    Text(
                        text = "R ${String.format("%,.2f", stokvel.poolBalance)}",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 40.sp,
                        color = TextDarker
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .background(
                                color = TextDarker.copy(alpha = 0.1f),
                                shape = CircleShape
                            )
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Group,
                            contentDescription = null,
                            tint = TextDarker,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${stokvel.memberCount} members",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextDarker
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // User's contribution (smaller, underneath)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Primary.copy(alpha = 0.1f))
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(Primary.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.TrendingUp,
                            contentDescription = null,
                            tint = Primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Your Contributions",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 12.sp,
                            color = TextWhite40
                        )
                        Text(
                            text = "R ${String.format("%,.2f", currentProfile.stats.totalContributed)}",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = TextWhite
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PrimaryButton(
                    text = "Contribute",
                    onClick = onContribute,
                    icon = Icons.Outlined.Add,
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = "Get Loan",
                    onClick = onGetLoan,
                    icon = Icons.Outlined.TrendingUp,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
