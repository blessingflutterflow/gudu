package com.lokaleza.gudustokvel.ui.profile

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lokaleza.gudustokvel.data.model.Profile
import com.lokaleza.gudustokvel.ui.components.PrimaryButton
import com.lokaleza.gudustokvel.ui.theme.BackgroundDark
import com.lokaleza.gudustokvel.ui.theme.ErrorRed
import com.lokaleza.gudustokvel.ui.theme.Primary
import com.lokaleza.gudustokvel.ui.theme.PlusJakartaSans
import com.lokaleza.gudustokvel.ui.theme.SuccessGreen
import com.lokaleza.gudustokvel.ui.theme.SurfaceDark
import com.lokaleza.gudustokvel.ui.theme.TextWhite
import com.lokaleza.gudustokvel.ui.theme.TextWhite10
import com.lokaleza.gudustokvel.ui.theme.TextWhite40
import com.lokaleza.gudustokvel.ui.theme.TextWhite5

@Composable
fun ProfileManagementScreen(
    profiles: List<Profile>,
    currentProfileId: String?,
    onProfileSelected: (Profile) -> Unit,
    onAddProfile: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canAddMore = profiles.size < 3

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundDark)
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize()
        ) {
            item {
                Spacer(modifier = Modifier.statusBarsPadding())
            }

            // Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(top = 24.dp, bottom = 32.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .background(SurfaceDark, CircleShape)
                            .border(1.dp, TextWhite5, CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Back",
                            tint = TextWhite
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "My Profiles",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp,
                            color = TextWhite
                        )

                        Text(
                            text = "${profiles.size}/3 profiles",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = TextWhite40,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }

            // Description
            item {
                Text(
                    text = "Switch between your identities to contribute or borrow under different profiles in the same stokvel.",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    color = TextWhite40,
                    lineHeight = 20.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 24.dp)
                )
            }

            // Profiles list
            items(profiles) { profile ->
                ProfileCard(
                    profile = profile,
                    isActive = profile.id == currentProfileId,
                    onClick = {
                        onProfileSelected(profile)
                        onBack()
                    },
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp)
                )
            }

            // Add profile button or max reached message
            item {
                Spacer(modifier = Modifier.height(16.dp))

                if (canAddMore) {
                    PrimaryButton(
                        text = "Add Another Profile",
                        onClick = onAddProfile,
                        icon = Icons.Outlined.Add,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(SurfaceDark)
                            .border(1.dp, TextWhite5, RoundedCornerShape(16.dp))
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = TextWhite40,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "Maximum profiles reached",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextWhite,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "You can have up to 3 profiles per account",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            color = TextWhite40,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }

            item {
                Spacer(modifier = Modifier.navigationBarsPadding())
            }
        }
    }
}

@Composable
private fun ProfileCard(
    profile: Profile,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                if (isActive) Primary.copy(alpha = 0.15f) else SurfaceDark
            )
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = if (isActive) Primary else TextWhite5,
                shape = RoundedCornerShape(20.dp)
            )
            .clickable(onClick = onClick)
            .padding(24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Profile name
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${profile.displayName} ${profile.surname}",
                    fontFamily = PlusJakartaSans,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = TextWhite
                )

                if (isActive) {
                    Text(
                        text = "ACTIVE",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        letterSpacing = 1.sp,
                        color = Primary,
                        modifier = Modifier
                            .background(Primary.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }

            // Role badge
            Text(
                text = profile.role.name,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = when (profile.role.name) {
                    "CREATOR" -> Primary
                    "ADMIN" -> SuccessGreen
                    else -> TextWhite40
                },
                modifier = Modifier
                    .background(
                        color = when (profile.role.name) {
                            "CREATOR" -> Primary.copy(alpha = 0.15f)
                            "ADMIN" -> SuccessGreen.copy(alpha = 0.15f)
                            else -> TextWhite10
                        },
                        shape = RoundedCornerShape(6.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            )

            // Stats
            Row(
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Contributions
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Contributions",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = TextWhite40
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowUpward,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "R ${String.format("%,.0f", profile.stats.totalContributed)}",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextWhite
                        )
                    }
                }

                // Loans
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Outstanding Debt",
                        fontFamily = PlusJakartaSans,
                        fontWeight = FontWeight.Medium,
                        fontSize = 11.sp,
                        color = TextWhite40
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowDownward,
                            contentDescription = null,
                            tint = if (profile.stats.outstandingDebt > 0) ErrorRed else TextWhite40,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "R ${String.format("%,.0f", profile.stats.outstandingDebt)}",
                            fontFamily = PlusJakartaSans,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = TextWhite
                        )
                    }
                }
            }
        }

        // Selected indicator
        if (isActive) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Active profile",
                tint = Primary,
                modifier = Modifier
                    .size(40.dp)
                    .background(Primary.copy(alpha = 0.2f), CircleShape)
                    .padding(8.dp)
            )
        }
    }
}
