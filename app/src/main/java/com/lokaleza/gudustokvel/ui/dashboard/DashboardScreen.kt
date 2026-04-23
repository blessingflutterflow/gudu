package com.lokaleza.gudustokvel.ui.dashboard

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokaleza.gudustokvel.ui.components.PrimaryButton
import com.lokaleza.gudustokvel.ui.components.SecondaryButton
import com.lokaleza.gudustokvel.ui.components.StatCard
import com.lokaleza.gudustokvel.ui.components.TextButton
import com.lokaleza.gudustokvel.ui.theme.BackgroundDark
import com.lokaleza.gudustokvel.ui.theme.Primary
import com.lokaleza.gudustokvel.ui.theme.PrimaryDark
import com.lokaleza.gudustokvel.ui.theme.PrimaryVariant
import com.lokaleza.gudustokvel.ui.theme.PlusJakartaSans
import com.lokaleza.gudustokvel.ui.theme.SuccessGreen
import com.lokaleza.gudustokvel.ui.theme.ErrorRed
import com.lokaleza.gudustokvel.ui.theme.SurfaceDark
import com.lokaleza.gudustokvel.ui.theme.TextDark
import com.lokaleza.gudustokvel.ui.theme.TextDarker
import com.lokaleza.gudustokvel.ui.theme.TextWhite
import com.lokaleza.gudustokvel.ui.theme.TextWhite10
import com.lokaleza.gudustokvel.ui.theme.TextWhite40
import com.lokaleza.gudustokvel.ui.theme.TextWhite5

data class Activity(
    val title: String,
    val subtitle: String,
    val amount: String,
    val timestamp: String,
    val type: ActivityType
)

enum class ActivityType {
    DEPOSIT, INTEREST, WITHDRAWAL
}

@Composable
fun DashboardScreen(
    profileName: String, // Current active profile's display name
    stokvelName: String,
    inviteCode: String,
    totalBalance: Double,
    memberCount: Int,
    totalContributions: Double,
    profileContributions: Double = 0.0, // Current profile's contributions
    profileLoans: Double = 0.0, // Current profile's loans
    onProfileSwitch: () -> Unit = {},
    onShareInvite: () -> Unit = {},
    onContribute: () -> Unit,
    onWithdraw: () -> Unit,
    onViewHistory: () -> Unit,
    onViewMembers: () -> Unit = {},
    onNotifications: () -> Unit,
    onLoans: () -> Unit = {},
    onLoanAdmin: () -> Unit = {},
    isAdmin: Boolean = false,
    modifier: Modifier = Modifier
) {
    val recentActivities = listOf(
        Activity(
            title = "Deposit Received",
            subtitle = "From Thabo Mbeki",
            amount = "+ R 500.00",
            timestamp = "Today, 10:23 AM",
            type = ActivityType.DEPOSIT
        ),
        Activity(
            title = "Interest Added",
            subtitle = "Monthly Yield",
            amount = "+ R 125.40",
            timestamp = "Yesterday",
            type = ActivityType.INTEREST
        ),
        Activity(
            title = "Withdrawal",
            subtitle = "Requested by Lerato",
            amount = "- R 2,000.00",
            timestamp = "22 Oct",
            type = ActivityType.WITHDRAWAL
        )
    )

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

        LazyColumn(
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Spacer(modifier = Modifier.statusBarsPadding())
            }

            item {
                // Header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                        .padding(top = 24.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier.size(48.dp)
                            ) {
                                // Profile picture placeholder
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                        .background(
                                            brush = Brush.radialGradient(
                                                colors = listOf(Primary, PrimaryDark)
                                            )
                                        )
                                        .border(
                                            width = 2.dp,
                                            color = Primary.copy(alpha = 0.2f),
                                            shape = CircleShape
                                        )
                                )
                                // Online status indicator
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(12.dp)
                                        .background(SuccessGreen, CircleShape)
                                        .border(2.dp, BackgroundDark, CircleShape)
                                )
                            }

                            Column {
                                Text(
                                    text = "Acting as",
                                    fontFamily = PlusJakartaSans,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp,
                                    color = TextWhite40
                                )
                                Text(
                                    text = profileName,
                                    fontFamily = PlusJakartaSans,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = TextWhite
                                )
                            }
                        }

                        IconButton(
                            onClick = onNotifications,
                            modifier = Modifier
                                .size(48.dp)
                                .background(SurfaceDark, CircleShape)
                                .border(1.dp, TextWhite5, CircleShape)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = "Notifications",
                                tint = TextWhite
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Stokvel name and invite code
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceDark)
                            .border(1.dp, TextWhite5, RoundedCornerShape(16.dp))
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stokvelName,
                                    fontFamily = PlusJakartaSans,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = TextWhite
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(TextWhite10)
                                        .clickable(onClick = onProfileSwitch)
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = Primary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = profileName,
                                        fontFamily = PlusJakartaSans,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = TextWhite
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.ArrowDownward,
                                        contentDescription = null,
                                        tint = TextWhite40,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }

                        // Invite code
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(BackgroundDark)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Invite Code",
                                    fontFamily = PlusJakartaSans,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 10.sp,
                                    color = TextWhite40
                                )
                                Text(
                                    text = inviteCode,
                                    fontFamily = PlusJakartaSans,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    letterSpacing = 2.sp,
                                    color = Primary
                                )
                            }

                            com.lokaleza.gudustokvel.ui.components.TextButton(
                                text = "Share",
                                onClick = onShareInvite,
                                icon = Icons.Outlined.ArrowOutward
                            )
                        }
                    }
                }
            }

            item {
                // Total Pool Balance Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 16.dp)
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
                            text = "R ${String.format("%,.2f", totalBalance)}",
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
                                text = "$memberCount members",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = TextDarker
                            )
                        }
                    }
                }
            }

            item {
                // Stats grid
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 32.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatCard(
                        value = "R ${String.format("%.0f", totalContributions)}",
                        label = "Total Pool",
                        icon = Icons.Outlined.Payments,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        value = "R ${String.format("%.0f", profileContributions)}",
                        label = "Contributions",
                        icon = Icons.Outlined.ArrowUpward,
                        modifier = Modifier.weight(1f)
                    )
                    StatCard(
                        value = "R ${String.format("%.0f", profileLoans)}",
                        label = "Loans",
                        icon = Icons.Outlined.ArrowDownward,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                // Action buttons
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 40.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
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
                            text = "Withdraw",
                            onClick = onWithdraw,
                            icon = Icons.Outlined.ArrowOutward,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        com.lokaleza.gudustokvel.ui.components.TextButton(
                            text = "View Members ($memberCount)",
                            onClick = onViewMembers,
                            icon = Icons.Outlined.Group,
                            modifier = Modifier.weight(1f)
                        )
                        com.lokaleza.gudustokvel.ui.components.TextButton(
                            text = "History",
                            onClick = onViewHistory,
                            icon = Icons.Outlined.History,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Loans Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SecondaryButton(
                            text = "My Loans",
                            onClick = onLoans,
                            icon = Icons.Outlined.AccountBalance,
                            modifier = Modifier.weight(1f)
                        )
                        if (isAdmin) {
                            SecondaryButton(
                                text = "Manage Loans",
                                onClick = onLoanAdmin,
                                icon = Icons.Outlined.AdminPanelSettings,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            item {
                // Recent Activity placeholder
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Recent Activity",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = TextWhite,
                        modifier = Modifier.align(Alignment.Start)
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceDark)
                            .border(1.dp, TextWhite5, RoundedCornerShape(16.dp))
                            .padding(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = TextWhite40,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "No activity yet",
                                fontFamily = PlusJakartaSans,
                                fontWeight = FontWeight.Medium,
                                fontSize = 14.sp,
                                color = TextWhite40
                            )
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(32.dp))
            }

            item {
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
fun ActivityItem(
    activity: Activity,
    modifier: Modifier = Modifier
) {
    val (icon, iconColor) = when (activity.type) {
        ActivityType.DEPOSIT -> Icons.Outlined.ArrowDownward to SuccessGreen
        ActivityType.INTEREST -> Icons.Outlined.Payments to Primary
        ActivityType.WITHDRAWAL -> Icons.Outlined.ArrowUpward to ErrorRed
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(vertical = 8.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(SurfaceDark)
            .border(1.dp, TextWhite5, RoundedCornerShape(24.dp))
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(
                    color = iconColor.copy(alpha = 0.2f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(24.dp)
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = activity.title,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = TextWhite
            )
            Text(
                text = activity.subtitle,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = TextWhite40
            )
        }

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = activity.amount,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = TextWhite
            )
            Text(
                text = activity.timestamp,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Normal,
                fontSize = 12.sp,
                color = TextWhite.copy(alpha = 0.5f)
            )
        }
    }
}
