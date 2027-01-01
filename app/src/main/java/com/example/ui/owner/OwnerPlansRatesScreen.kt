package com.example.ui.owner

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CurrencyRupee
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditCalendar
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.GymMemberUi
import com.example.ui.GymPulseUiState
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonLimeContainer
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

@Composable
fun OwnerPlansRatesScreen(
    uiState: GymPulseUiState,
    onUpdateGlobalRatesForAllMembers: (rate1M: Int, rate3M: Int, rate6M: Int) -> Unit,
    onUpdateMemberMembership: (
        memberUid: String,
        planType: String,
        customRateInr: Int?,
        startEpochDay: Long,
        expiryEpochDay: Long,
        hasMembershipAccess: Boolean
    ) -> Unit,
    onRenewMemberByMonths: (memberUid: String, months: Int) -> Unit,
    onRemoveMember: (memberUid: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ratesMap = uiState.membershipRates.associate { it.planType to it.priceInr }
    var rate1MText by rememberSaveable { mutableStateOf((ratesMap["1M"] ?: 1200).toString()) }
    var rate3MText by rememberSaveable { mutableStateOf((ratesMap["3M"] ?: 3200).toString()) }
    var rate6MText by rememberSaveable { mutableStateOf((ratesMap["6M"] ?: 5800).toString()) }
    var rateValidationError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.membershipRates) {
        if (uiState.membershipRates.isNotEmpty()) {
            rate1MText = (ratesMap["1M"] ?: 1200).toString()
            rate3MText = (ratesMap["3M"] ?: 3200).toString()
            rate6MText = (ratesMap["6M"] ?: 5800).toString()
        }
    }

    var selectedPlanFilter by rememberSaveable { mutableStateOf("ALL") }
    var editingMember by remember { mutableStateOf<GymMemberUi?>(null) }
    var removingMember by remember { mutableStateOf<GymMemberUi?>(null) }

    val filteredPlanMembers = uiState.allMembers.filter { member ->
        when (selectedPlanFilter) {
            "ALL" -> true
            "PENDING" -> !member.hasAssignedPlan || !member.hasMembershipAccess
            else -> member.planType == selectedPlanFilter
        }
    }

    val activePlanRevenue = uiState.allMembers
        .filter { it.isAccessActive }
        .sumOf { it.effectiveRateInr }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "plans_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Owner Plans, Dates & Rates",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Assign plans, pick start/expiry dates, grant or revoke access, renew memberships, and set global rates.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            item(key = "global_rates_card") {
                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CurrencyRupee,
                                    contentDescription = null,
                                    tint = NeonLime,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "Set Rates for All Members",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = NeonLime
                                )
                            }
                            Text(
                                text = "Active: ₹$activePlanRevenue",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusEmerald
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RateInputField(
                                label = "1M (₹)",
                                value = rate1MText,
                                onValueChange = {
                                    rate1MText = it.filter { c -> c.isDigit() }.take(6)
                                    rateValidationError = null
                                },
                                testTag = "rate_input_1m",
                                modifier = Modifier.weight(1f)
                            )
                            RateInputField(
                                label = "3M (₹)",
                                value = rate3MText,
                                onValueChange = {
                                    rate3MText = it.filter { c -> c.isDigit() }.take(6)
                                    rateValidationError = null
                                },
                                testTag = "rate_input_3m",
                                modifier = Modifier.weight(1f)
                            )
                            RateInputField(
                                label = "6M (₹)",
                                value = rate6MText,
                                onValueChange = {
                                    rate6MText = it.filter { c -> c.isDigit() }.take(6)
                                    rateValidationError = null
                                },
                                testTag = "rate_input_6m",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (rateValidationError != null) {
                            Text(
                                text = rateValidationError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = {
                                val r1 = rate1MText.toIntOrNull()
                                val r3 = rate3MText.toIntOrNull()
                                val r6 = rate6MText.toIntOrNull()
                                if (r1 == null || r3 == null || r6 == null || r1 < 100 || r3 < 100 || r6 < 100) {
                                    rateValidationError = "Enter valid rates (minimum ₹100) for all 3 plans."
                                } else {
                                    rateValidationError = null
                                    onUpdateGlobalRatesForAllMembers(r1, r3, r6)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonLime,
                                contentColor = OnNeonLime
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 50.dp)
                                .testTag("save_all_rates_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Apply Rates to All Members",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item(key = "everyone_plans_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Everyone's Membership Plans",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "${filteredPlanMembers.size} members",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }

                    val count1M = uiState.allMembers.count { it.planType == "1M" }
                    val count3M = uiState.allMembers.count { it.planType == "3M" }
                    val count6M = uiState.allMembers.count { it.planType == "6M" }
                    val countPending = uiState.allMembers.count { !it.hasAssignedPlan || !it.hasMembershipAccess }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val chips = listOf(
                            "ALL" to "All (${uiState.allMembers.size})",
                            "PENDING" to "Pending ($countPending)",
                            "1M" to "1M ($count1M)",
                            "3M" to "3M ($count3M)",
                            "6M" to "6M ($count6M)"
                        )
                        items(chips) { (key, label) ->
                            val selected = selectedPlanFilter == key
                            FilterChip(
                                selected = selected,
                                onClick = { selectedPlanFilter = key },
                                label = { Text(label, style = MaterialTheme.typography.labelLarge) },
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
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("plan_filter_${key.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filteredPlanMembers.isEmpty()) {
                item(key = "plans_empty_state") {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "No members in this view",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Real users appear here automatically after signing in with Google.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                items(filteredPlanMembers, key = { it.uid }) { member ->
                    MemberPlanOverviewCard(
                        member = member,
                        onManagePlanAndDates = { editingMember = member },
                        onQuickRenew = { onRenewMemberByMonths(member.uid, 1) },
                        onRequestRemove = { removingMember = member }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    editingMember?.let { target ->
        OwnerManageMembershipDialog(
            member = target,
            globalRates = ratesMap,
            onDismiss = { editingMember = null },
            onSave = { planType, customRate, startEpochDay, expiryEpochDay, hasAccess ->
                onUpdateMemberMembership(
                    target.uid,
                    planType,
                    customRate,
                    startEpochDay,
                    expiryEpochDay,
                    hasAccess
                )
                editingMember = null
            }
        )
    }

    removingMember?.let { target ->
        AlertDialog(
            onDismissRequest = { removingMember = null },
            containerColor = SlateCard,
            icon = {
                Icon(
                    imageVector = Icons.Rounded.PersonRemove,
                    contentDescription = null,
                    tint = StatusCrimson
                )
            },
            title = {
                Text(
                    text = "Remove ${target.name}?",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            },
            text = {
                Text(
                    text = "This permanently removes ${target.name} (${target.realMemberCode}) from the membership list along with their workout and diet records.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveMember(target.uid)
                        removingMember = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusCrimson,
                        contentColor = TextPrimary
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Remove Member", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { removingMember = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun RateInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        shape = RoundedCornerShape(12.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = SlateElevated,
            unfocusedContainerColor = SlateElevated,
            focusedBorderColor = NeonLime,
            unfocusedBorderColor = SlateBorder,
            focusedTextColor = TextPrimary,
            unfocusedTextColor = TextPrimary,
            focusedLabelColor = NeonLime,
            unfocusedLabelColor = TextSecondary,
            cursorColor = NeonLime
        ),
        modifier = modifier.testTag(testTag)
    )
}

@Composable
private fun MemberPlanOverviewCard(
    member: GymMemberUi,
    onManagePlanAndDates: () -> Unit,
    onQuickRenew: () -> Unit,
    onRequestRemove: () -> Unit
) {
    val daysText = when {
        !member.hasAssignedPlan -> "0 days remaining • No plan assigned yet"
        !member.hasMembershipAccess -> "${member.clampedDaysRemaining} days remaining • Access paused by Owner"
        member.daysRemaining < 0L -> "0 days remaining • Expired ${-member.daysRemaining}d ago"
        member.daysRemaining == 0L -> "0 days remaining • Expires today"
        member.daysRemaining == 1L -> "1 day remaining"
        else -> "${member.daysRemaining} days remaining"
    }
    val daysColor = when {
        !member.hasAssignedPlan || member.daysRemaining < 0L -> StatusCrimson
        !member.hasMembershipAccess || member.daysRemaining <= 3L -> StatusAmber
        else -> StatusEmerald
    }

    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plan_overview_card_${member.uid}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${member.realMemberCode} • ${member.email}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = member.phone,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                MembershipStatusBadge(
                    status = member.status,
                    daysRemaining = member.daysRemaining
                )
            }

            Surface(
                color = SlateElevated,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, daysColor.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = daysText,
                        style = MaterialTheme.typography.labelLarge,
                        color = daysColor,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (member.hasAssignedPlan) {
                            "Start: ${member.formattedStartDate}  •  Expiry: ${member.formattedExpiry}"
                        } else {
                            "Plan & dates pending Owner assignment"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = SlateElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (member.hasAssignedPlan) NeonLime.copy(alpha = 0.5f) else StatusCrimson.copy(alpha = 0.5f)
                    )
                ) {
                    Text(
                        text = if (member.hasAssignedPlan) "${member.planType} Plan" else "No Plan",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (member.hasAssignedPlan) NeonLime else StatusCrimson,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (member.hasAssignedPlan) {
                    Surface(
                        color = SlateElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(
                            1.dp,
                            if (member.hasCustomRate) StatusAmber.copy(alpha = 0.6f) else ElectricCyan.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(
                            text = if (member.hasCustomRate) {
                                "₹${member.effectiveRateInr} (Custom)"
                            } else {
                                "₹${member.effectiveRateInr}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (member.hasCustomRate) StatusAmber else ElectricCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onManagePlanAndDates,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("edit_member_plan_${member.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditCalendar,
                        contentDescription = "Manage plan, dates, and access",
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (member.hasAssignedPlan) "Plan & Dates" else "Assign Plan",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onQuickRenew,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonLime,
                        contentColor = OnNeonLime
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("plans_renew_${member.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Autorenew,
                        contentDescription = "Renew membership",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (member.hasAssignedPlan) "Renew +1M" else "Grant +1M",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Surface(
                    color = StatusCrimsonBg,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.45f))
                ) {
                    IconButton(
                        onClick = onRequestRemove,
                        modifier = Modifier.testTag("plans_remove_${member.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove ${member.name}",
                            tint = StatusCrimson
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OwnerManageMembershipDialog(
    member: GymMemberUi,
    globalRates: Map<String, Int>,
    onDismiss: () -> Unit,
    onSave: (
        planType: String,
        customRateInr: Int?,
        startEpochDay: Long,
        expiryEpochDay: Long,
        hasMembershipAccess: Boolean
    ) -> Unit
) {
    val todayDay = remember { currentLocalEpochDay() }
    var selectedPlan by rememberSaveable(member.uid) {
        mutableStateOf(if (member.hasAssignedPlan) member.planType else "1M")
    }
    var accessGranted by rememberSaveable(member.uid) {
        mutableStateOf(if (member.hasAssignedPlan) member.hasMembershipAccess else true)
    }
    var startDay by rememberSaveable(member.uid) {
        mutableLongStateOf(if (member.hasAssignedPlan) member.startEpochDay else todayDay)
    }
    var expiryDay by rememberSaveable(member.uid) {
        mutableLongStateOf(
            if (member.hasAssignedPlan) member.expiryEpochDay else todayDay + 30L
        )
    }
    var useStandardRate by rememberSaveable(member.uid) { mutableStateOf(!member.hasCustomRate) }
    var customRateText by rememberSaveable(member.uid) {
        mutableStateOf(
            (if (member.effectiveRateInr > 0) member.effectiveRateInr else (globalRates["1M"] ?: 1200)).toString()
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pickingDateTarget by remember { mutableStateOf<String?>(null) }

    val standardForSelected = globalRates[selectedPlan] ?: when (selectedPlan) {
        "6M" -> 5800
        "3M" -> 3200
        "1M" -> 1200
        else -> 0
    }
    val previewDaysRemaining = if (selectedPlan == "NONE") 0L else (expiryDay - todayDay)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateCard,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Owner Membership Control",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonLime
                )
                Text(
                    text = "${member.name} (${member.realMemberCode})",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Select Plan (Owner Only)",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf("1M", "3M", "6M", "NONE")) { plan ->
                        val selected = selectedPlan == plan
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedPlan = plan
                                errorMsg = null
                                if (plan == "NONE") {
                                    accessGranted = false
                                } else {
                                    accessGranted = true
                                    val days = planDurationDays(plan)
                                    expiryDay = startDay + days
                                    if (useStandardRate) {
                                        customRateText = (globalRates[plan] ?: when (plan) {
                                            "6M" -> 5800
                                            "3M" -> 3200
                                            else -> 1200
                                        }).toString()
                                    }
                                }
                            },
                            label = {
                                Text(
                                    text = if (plan == "NONE") "No Plan" else plan,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SlateElevated,
                                labelColor = TextSecondary,
                                selectedContainerColor = if (plan == "NONE") StatusCrimsonBg else NeonLimeContainer,
                                selectedLabelColor = if (plan == "NONE") StatusCrimson else NeonLime
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = selected,
                                borderColor = SlateBorder,
                                selectedBorderColor = if (plan == "NONE") StatusCrimson else NeonLime
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dialog_plan_${plan.lowercase()}")
                        )
                    }
                }

                if (selectedPlan != "NONE") {
                    Surface(
                        color = SlateElevated,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (accessGranted) StatusEmerald.copy(alpha = 0.5f) else StatusAmber.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (accessGranted) Icons.Rounded.VerifiedUser else Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = if (accessGranted) StatusEmerald else StatusAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = if (accessGranted) "Membership Access Active" else "Membership Access Paused",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary
                                    )
                                    Text(
                                        text = "Only Owner can grant or pause access",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                            Switch(
                                checked = accessGranted,
                                onCheckedChange = { accessGranted = it },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = OnNeonLime,
                                    checkedTrackColor = NeonLime,
                                    uncheckedThumbColor = TextSecondary,
                                    uncheckedTrackColor = SlateCard
                                ),
                                modifier = Modifier.testTag("dialog_access_switch")
                            )
                        }
                    }

                    Text(
                        text = "Select Plan Dates (Owner Only)",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickingDateTarget = "START" },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pick_start_date_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Pick start date",
                                tint = ElectricCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text("Start Date", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Text(formatUtcDay(startDay), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                            }
                        }

                        OutlinedButton(
                            onClick = { pickingDateTarget = "EXPIRY" },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("pick_expiry_date_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Pick expiry date",
                                tint = NeonLime,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column {
                                Text("Expiry Date", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                                Text(formatUtcDay(expiryDay), style = MaterialTheme.typography.labelMedium, color = NeonLime)
                            }
                        }
                    }

                    Surface(
                        color = if (previewDaysRemaining >= 0) StatusEmeraldBg else StatusCrimsonBg,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (previewDaysRemaining >= 0) {
                                "$previewDaysRemaining days remaining until expiry"
                            } else {
                                "Selected expiry is ${-previewDaysRemaining} days in the past (Expired)"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (previewDaysRemaining >= 0) StatusEmerald else StatusCrimson,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    Text(
                        text = "Quick Renewal Controls",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1 to "+1M", 3 to "+3M", 6 to "+6M").forEach { (months, label) ->
                            OutlinedButton(
                                onClick = {
                                    val base = maxOf(expiryDay, todayDay)
                                    val added = months * 30L
                                    expiryDay = base + added
                                    accessGranted = true
                                    errorMsg = null
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.55f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("dialog_renew_${months}m")
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = NeonLime,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Text(
                        text = "Rate Option",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = useStandardRate,
                            onClick = {
                                useStandardRate = true
                                errorMsg = null
                            },
                            label = { Text("Standard (₹$standardForSelected)") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SlateElevated,
                                labelColor = TextSecondary,
                                selectedContainerColor = NeonLimeContainer,
                                selectedLabelColor = NeonLime
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        FilterChip(
                            selected = !useStandardRate,
                            onClick = {
                                useStandardRate = false
                                errorMsg = null
                            },
                            label = { Text("Custom ₹") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SlateElevated,
                                labelColor = TextSecondary,
                                selectedContainerColor = NeonLimeContainer,
                                selectedLabelColor = NeonLime
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }

                    if (!useStandardRate) {
                        OutlinedTextField(
                            value = customRateText,
                            onValueChange = {
                                customRateText = it.filter { c -> c.isDigit() }.take(6)
                                errorMsg = null
                            },
                            label = { Text("Custom Member Rate (₹)") },
                            placeholder = { Text("e.g., 1000", color = TextMuted) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = SlateElevated,
                                unfocusedContainerColor = SlateElevated,
                                focusedBorderColor = NeonLime,
                                unfocusedBorderColor = SlateBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                } else {
                    Surface(
                        color = StatusCrimsonBg,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, StatusCrimson.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Saving with 'No Plan' will revoke this member's active gym access until you assign a plan again.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedPlan == "NONE") {
                        onSave("NONE", null, todayDay, todayDay - 1L, false)
                    } else if (expiryDay < startDay) {
                        errorMsg = "Expiry date cannot be before start date."
                    } else if (useStandardRate) {
                        onSave(selectedPlan, null, startDay, expiryDay, accessGranted)
                    } else {
                        val parsed = customRateText.toIntOrNull()
                        if (parsed == null || parsed < 100) {
                            errorMsg = "Enter a valid rate (minimum ₹100)."
                        } else {
                            onSave(selectedPlan, parsed, startDay, expiryDay, accessGranted)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonLime,
                    contentColor = OnNeonLime
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dialog_save_membership")
            ) {
                Text("Save Plan & Dates", fontWeight = FontWeight.Bold)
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

    pickingDateTarget?.let { target ->
        val initialMillis = TimeUnit.DAYS.toMillis(if (target == "START") startDay else expiryDay)
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { pickingDateTarget = null },
            colors = DatePickerDefaults.colors(containerColor = SlateCard),
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { selectedMillis ->
                            val pickedEpochDay = TimeUnit.MILLISECONDS.toDays(selectedMillis)
                            if (target == "START") {
                                startDay = pickedEpochDay
                                if (expiryDay < startDay) {
                                    expiryDay = startDay + planDurationDays(selectedPlan)
                                }
                            } else {
                                expiryDay = pickedEpochDay
                            }
                            errorMsg = null
                        }
                        pickingDateTarget = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Select Date", color = NeonLime, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { pickingDateTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        ) {
            DatePicker(
                state = pickerState,
                colors = DatePickerDefaults.colors(
                    containerColor = SlateCard,
                    titleContentColor = TextPrimary,
                    headlineContentColor = NeonLime,
                    weekdayContentColor = TextSecondary,
                    dayContentColor = TextPrimary,
                    selectedDayContainerColor = NeonLime,
                    selectedDayContentColor = OnNeonLime,
                    todayDateBorderColor = ElectricCyan,
                    todayContentColor = ElectricCyan
                )
            )
        }
    }
}

private fun planDurationDays(planType: String): Long = when (planType) {
    "6M" -> 180L
    "3M" -> 90L
    else -> 30L
}

private fun currentLocalEpochDay(): Long {
    val cal = Calendar.getInstance()
    val offsetMillis = cal.timeZone.getOffset(cal.timeInMillis)
    return TimeUnit.MILLISECONDS.toDays(cal.timeInMillis + offsetMillis)
}

private fun formatUtcDay(epochDay: Long): String {
    val formatter = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return formatter.format(Date(TimeUnit.DAYS.toMillis(epochDay)))
}
