package com.example.ui.member

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardMembership
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.model.CrowdLevel
import com.example.data.model.GymMemberUi
import com.example.data.model.MembershipStatus
import com.example.ui.GymPulseUiState
import com.example.ui.components.AthleticImageBanner
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonLimeContainer
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.util.QrPosterHelper
import com.example.util.QrScannerHelper

@Composable
fun MemberCrowdScreen(
    uiState: GymPulseUiState,
    canSwitchMembers: Boolean,
    onScanFloorQr: (String) -> Unit,
    onCheckOutDirect: () -> Unit,
    onSelectActiveMember: (String) -> Unit,
    onEnrollOwnerSelf: () -> Unit,
    onNavigateToPlan: () -> Unit,
    onNavigateToAiCoach: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val gymStatus = uiState.gymStatus
    val activeMember = uiState.activeMember
    val activeOccupancy = gymStatus?.activeOccupancy ?: 0
    val maxCapacity = gymStatus?.maxCapacity ?: 35
    val todayCheckIns = gymStatus?.todayCheckIns ?: 0
    val crowdLevel = gymStatus?.crowdLevel ?: CrowdLevel.LOW
    val expectedGymQr = gymStatus?.qrPayload ?: "GYMPULSE://CHECKIN/IRONFORGE-BLR-01"
    val isOnFloorToday = activeMember?.isCheckedInForDay(uiState.todayEpochDay) == true

    val completedSets = uiState.activeMemberExercises.sumOf { it.completedSets }
    val totalSets = uiState.activeMemberExercises.sumOf { it.sets }

    var showMyPassQrDialog by rememberSaveable { mutableStateOf(false) }
    var showManualGymQrDialog by rememberSaveable { mutableStateOf(false) }
    var scannerFallbackNotice by rememberSaveable { mutableStateOf<String?>(null) }

    val launchFloorQrScanner = {
        QrScannerHelper.launchQrScanner(
            context = context,
            onScanned = { raw -> onScanFloorQr(raw) },
            onCanceled = { /* user backed out of scanner */ },
            onUnavailableOrError = { reason ->
                scannerFallbackNotice = reason
                showManualGymQrDialog = true
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "member_hero") {
                val planSubtitle = when {
                    activeMember == null -> gymStatus?.gymName ?: "IronForge Fitness Club"
                    activeMember.hasAssignedPlan ->
                        "${gymStatus?.gymName ?: "IronForge Fitness Club"} • ${activeMember.planType} Plan"
                    else ->
                        "${gymStatus?.gymName ?: "IronForge Fitness Club"} • Pending Plan"
                }
                AthleticImageBanner(
                    drawableRes = R.drawable.img_gym_hero,
                    contentDescription = "Member gym floor banner",
                    badgeText = activeMember?.realMemberCode ?: "MEMBER PASS",
                    title = "Hey, ${(activeMember?.name ?: uiState.currentSession.fullName).substringBefore(" ")}!",
                    subtitle = planSubtitle,
                    trailingAction = {
                        if (activeMember != null) {
                            MembershipStatusBadge(
                                status = activeMember.status,
                                daysRemaining = activeMember.daysRemaining
                            )
                        }
                    }
                )
            }

            if (activeMember != null) {
                item(key = "member_held_membership") {
                    MemberMembershipCard(
                        member = activeMember,
                        isOnFloorToday = isOnFloorToday,
                        onOpenMyPassQr = { showMyPassQrDialog = true }
                    )
                }
            } else if (canSwitchMembers) {
                item(key = "owner_no_real_members_card") {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "No Real Members Signed Up Yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "When athletes join via Google Sign-In, you can preview their Member Companion here, or enroll yourself as a real member to test floor check-ins & plans.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            OutlinedButton(
                                onClick = onEnrollOwnerSelf,
                                border = BorderStroke(1.dp, NeonLime),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("enroll_owner_self_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PersonAdd,
                                    contentDescription = null,
                                    tint = NeonLime,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Enroll My Account as Member",
                                    color = NeonLime,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if (canSwitchMembers && uiState.allMembers.isNotEmpty()) {
                item(key = "real_member_switcher") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Owner Preview • Real Signed-Up Members (${uiState.allMembers.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.allMembers, key = { it.uid }) { member ->
                                val selected = member.uid == activeMember?.uid
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectActiveMember(member.uid) },
                                    label = {
                                        Text(
                                            text = "${member.name} (${member.realMemberCode})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = SlateCard,
                                        labelColor = TextSecondary,
                                        selectedContainerColor = NeonLimeContainer,
                                        selectedLabelColor = NeonLime
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = SlateBorder,
                                        selectedBorderColor = NeonLime
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "crowd_meter_card") {
                LiveCrowdMeterCard(
                    activeOccupancy = activeOccupancy,
                    maxCapacity = maxCapacity,
                    todayCheckIns = todayCheckIns,
                    crowdLevel = crowdLevel,
                    canCheckIn = activeMember?.isAccessActive == true,
                    isOnFloorToday = isOnFloorToday,
                    onScanFloorQr = launchFloorQrScanner,
                    onCheckOutDirect = onCheckOutDirect,
                    onOpenManualCodeEntry = {
                        scannerFallbackNotice = null
                        showManualGymQrDialog = true
                    }
                )
            }

            item(key = "ai_quick_coach_strip") {
                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Quick AI Floor Coaching",
                                style = MaterialTheme.typography.titleSmall,
                                color = ElectricCyan
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val quickPrompts = listOf(
                                "30-min express workout" to "Build me a fast 30-minute express workout right now based on the live gym crowd ($activeOccupancy/$maxCapacity active) and my current split.",
                                "₹50 pre-workout food" to "Suggest a quick ₹50 Indian pre-workout snack I can eat before hitting the gym floor today.",
                                "Form & warmup cue" to "Give me a 5-minute dynamic warmup and top form cues for my current workout day."
                            )
                            items(quickPrompts) { (chipLabel, fullPrompt) ->
                                SuggestionChip(
                                    onClick = { onNavigateToAiCoach(fullPrompt) },
                                    label = {
                                        Text(
                                            text = chipLabel,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = SlateElevated,
                                        labelColor = TextPrimary
                                    ),
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f)),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "member_quick_links") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        onClick = onNavigateToPlan,
                        color = SlateCard,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_card_my_plan")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Checklist,
                                contentDescription = null,
                                tint = NeonLime,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "My Plan",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (totalSets > 0) {
                                    "$completedSets/$totalSets sets done"
                                } else {
                                    "Edit workouts & diet"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Edit & Track",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonLime
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = NeonLime,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = { onNavigateToAiCoach(null) },
                        color = SlateCard,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_card_ai_coach")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = ElectricCyan,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "AI Coach",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = uiState.activeMemberDietPlan?.let {
                                    "${it.totalCalories} kcal • ${it.totalProteinGrams}g P"
                                } ?: "Live chat & 5-day plans",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Ask AI",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = ElectricCyan
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    if (showMyPassQrDialog && activeMember != null) {
        MemberQrPassDialog(
            member = activeMember,
            gymName = gymStatus?.gymName ?: "IronForge Fitness Club",
            isOnFloorToday = isOnFloorToday,
            onDismiss = { showMyPassQrDialog = false }
        )
    }

    if (showManualGymQrDialog) {
        ManualGymQrCodeDialog(
            expectedPayloadHint = expectedGymQr,
            scannerNotice = scannerFallbackNotice,
            onDismiss = { showManualGymQrDialog = false },
            onSubmit = { enteredCode ->
                showManualGymQrDialog = false
                onScanFloorQr(enteredCode)
            }
        )
    }
}

@Composable
private fun MemberMembershipCard(
    member: GymMemberUi,
    isOnFloorToday: Boolean,
    onOpenMyPassQr: () -> Unit
) {
    val (accentColor, bgColor, accessHeadline, accessSubtext) = when (member.status) {
        MembershipStatus.ACTIVE -> listOf(
            StatusEmerald,
            StatusEmeraldBg,
            "Active Gym Access",
            "Plan & dates managed by Gym Owner"
        )
        MembershipStatus.EXPIRING_SOON -> listOf(
            StatusAmber,
            StatusAmberBg,
            "Expiring Soon",
            "Contact Gym Owner to renew your plan"
        )
        MembershipStatus.EXPIRED -> listOf(
            StatusCrimson,
            StatusCrimsonBg,
            "Membership Expired",
            "Only the Gym Owner can renew & restore access"
        )
        MembershipStatus.PAUSED -> listOf(
            StatusAmber,
            StatusAmberBg,
            "Access Paused by Owner",
            "Ask the Gym Owner to re-enable access"
        )
        MembershipStatus.NO_PLAN -> listOf(
            StatusCrimson,
            StatusCrimsonBg,
            "No Membership Plan Assigned",
            "Only the Gym Owner can assign a plan, dates, and gym access"
        )
    }

    val fg = accentColor as Color
    val pillBg = bgColor as Color
    val daysDisplay = when {
        !member.hasAssignedPlan -> "0 Days Remaining"
        member.daysRemaining < 0L -> "0 Days Remaining"
        member.daysRemaining == 1L -> "1 Day Remaining"
        else -> "${member.daysRemaining} Days Remaining"
    }

    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, fg.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("member_membership_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CardMembership,
                        contentDescription = null,
                        tint = NeonLime,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = if (member.hasAssignedPlan) {
                                "My Plan: ${member.planType} (₹${member.effectiveRateInr})"
                            } else {
                                "My Plan: None Assigned"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "${member.realMemberCode} • ${member.email}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricCyan
                        )
                    }
                }
                Icon(
                    imageVector = if (member.isAccessActive) Icons.Rounded.VerifiedUser else Icons.Rounded.Lock,
                    contentDescription = accessHeadline as String,
                    tint = fg,
                    modifier = Modifier.size(20.dp)
                )
            }

            Surface(
                color = pillBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = daysDisplay,
                            style = MaterialTheme.typography.titleLarge,
                            color = fg,
                            fontWeight = FontWeight.Bold
                        )
                        if (isOnFloorToday) {
                            Text(
                                text = "● Checked In",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusEmerald,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = if (member.hasAssignedPlan) {
                            "Start: ${member.formattedStartDate}  •  Expires: ${member.formattedExpiry}"
                        } else {
                            "Waiting for Gym Owner to select plan & start/expiry dates"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextPrimary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${accessHeadline} — ${accessSubtext as String}",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp)
                )
                OutlinedButton(
                    onClick = onOpenMyPassQr,
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("member_show_pass_qr_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = "Show My Pass QR",
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "My Pass QR",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveCrowdMeterCard(
    activeOccupancy: Int,
    maxCapacity: Int,
    todayCheckIns: Int,
    crowdLevel: CrowdLevel,
    canCheckIn: Boolean,
    isOnFloorToday: Boolean,
    onScanFloorQr: () -> Unit,
    onCheckOutDirect: () -> Unit,
    onOpenManualCodeEntry: () -> Unit
) {
    val targetFraction = (activeOccupancy.toFloat() / maxCapacity.coerceAtLeast(1)).coerceIn(0f, 1f)
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "crowdGaugeSweep"
    )

    val (crowdColor, crowdEmoji) = when (crowdLevel) {
        CrowdLevel.LOW -> StatusEmerald to "🟢"
        CrowdLevel.MODERATE -> StatusAmber to "🟡"
        CrowdLevel.HIGH -> StatusCrimson to "🔴"
    }

    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Live Crowd Meter",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Synced from real floor check-ins & exits",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Surface(
                    color = SlateElevated,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Text(
                        text = "Today: $todayCheckIns QR",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonLime,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier.size(216.dp)
                ) {
                    val strokeWidth = 22.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset(
                        (size.width - diameter) / 2f,
                        (size.height - diameter) / 2f + 16.dp.toPx()
                    )
                    val arcSize = Size(diameter, diameter)

                    drawArc(
                        color = SlateElevated,
                        startAngle = 160f,
                        sweepAngle = 220f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    drawArc(
                        brush = Brush.horizontalGradient(
                            colors = listOf(NeonLime, crowdColor)
                        ),
                        startAngle = 160f,
                        sweepAngle = 220f * animatedFraction,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 18.dp)
                ) {
                    Text(
                        text = "$activeOccupancy / $maxCapacity",
                        style = MaterialTheme.typography.displaySmall,
                        color = TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$activeOccupancy active — ${crowdLevel.label} $crowdEmoji",
                        style = MaterialTheme.typography.labelLarge,
                        color = crowdColor
                    )
                }
            }

            if (isOnFloorToday) {
                Surface(
                    color = StatusEmeraldBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "● On Floor Today — scan exit poster or tap Check Out when leaving",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusEmerald,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                Button(
                    onClick = onScanFloorQr,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = OnNeonLime
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("qr_scan_exit_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QrCodeScanner,
                        contentDescription = "Scan Exit QR",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Scan Exit QR",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onCheckOutDirect,
                    border = BorderStroke(1.25.dp, ElectricCyan.copy(alpha = 0.8f)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("qr_checkout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                        contentDescription = "Check Out Now",
                        tint = ElectricCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Check Out Now (Went Home)",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = onScanFloorQr,
                    enabled = canCheckIn,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonLime,
                        contentColor = OnNeonLime,
                        disabledContainerColor = SlateElevated,
                        disabledContentColor = TextSecondary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .testTag("qr_checkin_button")
                ) {
                    Icon(
                        imageVector = if (canCheckIn) Icons.Rounded.QrCodeScanner else Icons.Rounded.Lock,
                        contentDescription = "Scan Gym QR to Check In",
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (canCheckIn) "Scan Gym QR to Check In" else "Active Owner Plan Required",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (canCheckIn || isOnFloorToday) {
                TextButton(
                    onClick = onOpenManualCodeEntry,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("manual_gym_qr_fallback_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Keyboard,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Camera unavailable? Enter Gym Poster Code",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun MemberQrPassDialog(
    member: GymMemberUi,
    gymName: String,
    isOnFloorToday: Boolean,
    onDismiss: () -> Unit
) {
    val payload = remember(member.uid) { QrScannerHelper.buildMemberPassPayload(member.uid) }
    val qrBitmap = remember(payload) { QrPosterHelper.generateQrBitmap(payload, 540) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBg,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, ElectricCyan),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("member_qr_pass_dialog")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = NeonLime,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "MEMBER QR PASS",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnNeonLime,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Member QR Pass",
                            tint = TextSecondary
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${member.realMemberCode} • $gymName",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        textAlign = TextAlign.Center
                    )
                }

                Box(
                    modifier = Modifier
                        .size(220.dp)
                        .background(Color.White, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = qrBitmap.asImageBitmap(),
                        contentDescription = "Personal GymPulse Member QR Pass",
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MembershipStatusBadge(
                        status = member.status,
                        daysRemaining = member.daysRemaining
                    )
                    Surface(
                        color = if (isOnFloorToday) StatusEmeraldBg else SlateElevated,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            if (isOnFloorToday) StatusEmerald.copy(alpha = 0.6f) else SlateBorder
                        )
                    ) {
                        Text(
                            text = if (isOnFloorToday) "● On Floor" else "Off Floor",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isOnFloorToday) StatusEmerald else TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = if (member.hasAssignedPlan) {
                        "${member.planType} Plan • ${member.clampedDaysRemaining}d left (Exp: ${member.formattedExpiry})"
                    } else {
                        "No active plan yet — show at reception to assign 1M / 3M / 6M"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Show this pass at the front desk for check-in, check-out, or instant renewal.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ManualGymQrCodeDialog(
    expectedPayloadHint: String,
    scannerNotice: String?,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var codeText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateCard,
        title = {
            Text(
                text = "Enter Gym Poster QR Code",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!scannerNotice.isNullOrBlank()) {
                    Surface(
                        color = StatusAmberBg,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = "Scanner unavailable ($scannerNotice). Enter the code printed beneath the entrance poster QR.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAmber,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Type the code printed at the bottom of the gym's entrance/exit poster.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                OutlinedTextField(
                    value = codeText,
                    onValueChange = { codeText = it },
                    label = { Text("Poster QR Code") },
                    placeholder = {
                        Text(
                            text = expectedPayloadHint,
                            color = TextMuted,
                            fontFamily = FontFamily.Monospace
                        )
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SlateElevated,
                        unfocusedContainerColor = SlateElevated,
                        focusedBorderColor = NeonLime,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_gym_qr_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(codeText) },
                enabled = codeText.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonLime,
                    contentColor = OnNeonLime
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("submit_manual_gym_qr_button")
            ) {
                Text("Verify Code", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
