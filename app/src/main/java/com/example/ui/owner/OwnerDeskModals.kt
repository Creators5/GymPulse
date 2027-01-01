package com.example.ui.owner

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.data.model.GymMemberUi
import com.example.data.model.MembershipPlanRateUi
import com.example.data.model.MembershipStatus
import com.example.ui.components.MembershipStatusBadge
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun DeskMemberActionDialog(
    member: GymMemberUi,
    todayEpochDay: Long,
    rates: List<MembershipPlanRateUi>,
    onDismiss: () -> Unit,
    onDeskToggleFloor: (String) -> Unit,
    onQuickAssignPlan: (String, String) -> Unit,
    onToggleMemberAccess: (String) -> Unit,
    onWhatsAppReminder: (GymMemberUi) -> Unit
) {
    val isOnFloor = member.isCheckedInForDay(todayEpochDay)
    val rateMap = remember(rates) { rates.associate { it.planType to it.priceInr } }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBg,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, ElectricCyan),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("desk_member_action_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = ElectricCyan,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "FRONT DESK PASS VERIFIED",
                            style = MaterialTheme.typography.labelSmall,
                            color = OnNeonLime,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Desk Pass Sheet",
                            tint = TextSecondary
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${member.realMemberCode} • ${member.email}",
                        style = MaterialTheme.typography.labelMedium,
                        color = ElectricCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = member.phone,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MembershipStatusBadge(
                                status = member.status,
                                daysRemaining = member.daysRemaining
                            )
                            Surface(
                                color = if (isOnFloor) StatusEmeraldBg else SlateElevated,
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    if (isOnFloor) StatusEmerald.copy(alpha = 0.6f) else SlateBorder
                                )
                            ) {
                                Text(
                                    text = if (isOnFloor) "● On Floor" else "Off Floor",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isOnFloor) StatusEmerald else TextSecondary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text(
                            text = if (member.hasAssignedPlan) {
                                "${member.planType} Plan (₹${member.effectiveRateInr}) • ${member.formattedStartDate} → ${member.formattedExpiry}"
                            } else {
                                "No membership plan assigned yet"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                    }
                }

                Button(
                    onClick = { onDeskToggleFloor(member.uid) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isOnFloor) ElectricCyan else NeonLime,
                        contentColor = OnNeonLime
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("desk_override_floor_button")
                ) {
                    Icon(
                        imageVector = if (isOnFloor) Icons.AutoMirrored.Rounded.ExitToApp else Icons.Rounded.QrCodeScanner,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isOnFloor) "Check Out (Desk Override)" else "Check In (Desk Override)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Instant Plan Assign / Renew",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("1M", "3M", "6M").forEach { planType ->
                            val rate = rateMap[planType]
                            OutlinedButton(
                                onClick = { onQuickAssignPlan(member.uid, planType) },
                                border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.65f)),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("desk_assign_${planType.lowercase()}")
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "+$planType",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = NeonLime,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (rate != null) {
                                        Text(
                                            text = "₹$rate",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onToggleMemberAccess(member.uid) },
                        border = BorderStroke(
                            1.dp,
                            if (member.hasMembershipAccess) StatusAmber.copy(alpha = 0.6f) else StatusEmerald.copy(alpha = 0.6f)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("desk_toggle_access_button")
                    ) {
                        Icon(
                            imageVector = if (member.hasMembershipAccess) Icons.Rounded.Lock else Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = if (member.hasMembershipAccess) StatusAmber else StatusEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (member.hasMembershipAccess) "Pause Access" else "Enable Access",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (member.hasMembershipAccess) StatusAmber else StatusEmerald
                        )
                    }

                    OutlinedButton(
                        onClick = { onWhatsAppReminder(member) },
                        border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("desk_whatsapp_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Chat,
                            contentDescription = null,
                            tint = StatusEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "WhatsApp",
                            style = MaterialTheme.typography.labelMedium,
                            color = StatusEmerald
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CurrentlyOnFloorDialog(
    onFloorMembers: List<GymMemberUi>,
    onDismiss: () -> Unit,
    onCheckOutSingle: (String) -> Unit,
    onCheckOutAll: () -> Unit
) {
    var confirmCloseAll by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBg,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, StatusEmerald.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("currently_on_floor_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "On Floor Right Now (${onFloorMembers.size})",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Tap Check Out if a member forgot to scan on exit",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close On Floor Roster",
                            tint = TextSecondary
                        )
                    }
                }

                if (onFloorMembers.isEmpty()) {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = TextMuted,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "Floor is currently clear (0 active)",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(onFloorMembers, key = { it.uid }) { member ->
                            Surface(
                                color = SlateCard,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SlateBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${member.realMemberCode} • ${member.planType} • ${member.checkInCountToday} QR today",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    OutlinedButton(
                                        onClick = { onCheckOutSingle(member.uid) },
                                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("floor_roster_checkout_${member.uid}")
                                    ) {
                                        Text(
                                            text = "Check Out",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ElectricCyan,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!confirmCloseAll) {
                        Button(
                            onClick = { confirmCloseAll = true },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StatusAmber,
                                contentColor = OnNeonLime
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("checkout_all_close_gym_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Check Out All (Close Gym)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Surface(
                            color = StatusAmberBg,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.6f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Check out all ${onFloorMembers.size} member(s) and reset live occupancy to 0?",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusAmber
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    TextButton(
                                        onClick = { confirmCloseAll = false },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                    ) {
                                        Text("Cancel", color = TextSecondary)
                                    }
                                    Button(
                                        onClick = {
                                            confirmCloseAll = false
                                            onCheckOutAll()
                                            onDismiss()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StatusCrimson,
                                            contentColor = TextPrimary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("confirm_checkout_all_button")
                                    ) {
                                        Text("Confirm All", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BatchWhatsAppQueueDialog(
    dueMembers: List<GymMemberUi>,
    remindedUidsToday: Set<String>,
    onDismiss: () -> Unit,
    onSendWhatsAppAndMark: (GymMemberUi) -> Unit
) {
    var selectedUids by remember(dueMembers) {
        mutableStateOf(
            dueMembers
                .filter { it.uid !in remindedUidsToday }
                .map { it.uid }
                .toSet()
        )
    }

    val pendingQueue = dueMembers.filter { it.uid in selectedUids && it.uid !in remindedUidsToday }
    val nextMember = pendingQueue.firstOrNull()

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            color = ObsidianBg,
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.5.dp, StatusEmerald.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("batch_whatsapp_queue_dialog")
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Renewal Reminder Queue",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "${dueMembers.size} member(s) due, expired, or awaiting plan",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close Reminder Queue",
                            tint = TextSecondary
                        )
                    }
                }

                if (dueMembers.isEmpty()) {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = StatusEmerald,
                                modifier = Modifier.size(30.dp)
                            )
                            Text(
                                text = "All members have active plans!",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(dueMembers, key = { it.uid }) { member ->
                            val isSent = member.uid in remindedUidsToday
                            val isChecked = member.uid in selectedUids
                            Surface(
                                color = SlateCard,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (member == nextMember) StatusEmerald else SlateBorder
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        enabled = !isSent,
                                        onCheckedChange = { checked ->
                                            selectedUids = if (checked) {
                                                selectedUids + member.uid
                                            } else {
                                                selectedUids - member.uid
                                            }
                                        },
                                        colors = CheckboxDefaults.colors(
                                            checkedColor = StatusEmerald,
                                            uncheckedColor = TextSecondary
                                        ),
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(end = 6.dp)
                                    ) {
                                        Text(
                                            text = member.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val detail = when (member.status) {
                                            MembershipStatus.NO_PLAN -> "No Plan Assigned"
                                            MembershipStatus.EXPIRED -> "Expired ${-member.daysRemaining}d ago"
                                            MembershipStatus.EXPIRING_SOON ->
                                                if (member.daysRemaining == 0L) "Expires today" else "${member.daysRemaining}d left"
                                            else -> member.planType
                                        }
                                        Text(
                                            text = "${member.phone} • $detail",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (isSent) {
                                        Surface(
                                            color = StatusEmeraldBg,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.5f))
                                        ) {
                                            Text(
                                                text = "Sent today",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = StatusEmerald,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    } else if (member == nextMember) {
                                        Surface(
                                            color = SlateElevated,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "Up Next",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = NeonLime,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { nextMember?.let(onSendWhatsAppAndMark) },
                        enabled = nextMember != null,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusEmerald,
                            contentColor = OnNeonLime,
                            disabledContainerColor = SlateElevated,
                            disabledContentColor = TextSecondary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("send_next_whatsapp_queue_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (nextMember != null) {
                                "Send Next: ${nextMember.name.substringBefore(" ")} (${pendingQueue.size} left)"
                            } else {
                                "Queue Completed for Today"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ManualMemberLookupDialog(
    scannerNotice: String?,
    onDismiss: () -> Unit,
    onLookup: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateCard,
        title = {
            Text(
                text = "Desk Member Pass Lookup",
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
                            text = "Camera scanner unavailable ($scannerNotice). Enter the member's UID code, email, or QR text.",
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusAmber,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                } else {
                    Text(
                        text = "Enter the member's code (e.g. UID-XXXXXX), email address, or GYMPULSE://MEMBER/... string.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Member ID or Email") },
                    placeholder = { Text("UID-ABC123 or email", color = TextMuted) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SlateElevated,
                        unfocusedContainerColor = SlateElevated,
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_member_lookup_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onLookup(query) },
                enabled = query.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ElectricCyan,
                    contentColor = OnNeonLime
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("submit_manual_member_lookup_button")
            ) {
                Text("Open Desk Sheet", fontWeight = FontWeight.Bold)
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
