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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.GymMemberUi
import com.example.data.model.MemberFilter
import com.example.ui.GymPulseUiState
import com.example.ui.components.AthleticImageBanner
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
import com.example.util.openWhatsAppReminder

@Composable
fun OwnerDashboardScreen(
    uiState: GymPulseUiState,
    onSearchQueryChange: (String) -> Unit,
    onFilterSelected: (MemberFilter) -> Unit,
    onRenewMember: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onOpenQrPoster: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val gymStatus = uiState.gymStatus
    val gymName = gymStatus?.gymName ?: "IronForge Fitness Club"
    var memberToRemove by remember { mutableStateOf<GymMemberUi?>(null) }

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
            item(key = "owner_banner") {
                AthleticImageBanner(
                    drawableRes = R.drawable.img_gym_hero,
                    contentDescription = "IronForge Fitness Club floor",
                    badgeText = "OWNER CONSOLE",
                    title = gymName,
                    subtitle = "${gymStatus?.gymBranch ?: "Indiranagar"} • ${uiState.ownerStats.currentlyOnFloorCount} on floor now",
                    trailingAction = {
                        Button(
                            onClick = onOpenQrPoster,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonLime,
                                contentColor = OnNeonLime
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("open_qr_poster_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = "Open QR Poster",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "QR Poster",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                )
            }

            item(key = "kpi_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OwnerKpiCard(
                        title = "Active",
                        value = uiState.ownerStats.totalActiveMembers.toString(),
                        icon = Icons.Rounded.Group,
                        accentColor = NeonLime,
                        modifier = Modifier.weight(1f)
                    )
                    OwnerKpiCard(
                        title = "Today's QR",
                        value = uiState.ownerStats.todayCheckIns.toString(),
                        icon = Icons.Rounded.QrCodeScanner,
                        accentColor = ElectricCyan,
                        modifier = Modifier.weight(1f)
                    )
                    OwnerKpiCard(
                        title = "Expiring",
                        value = uiState.ownerStats.expiringSoonCount.toString(),
                        icon = Icons.Rounded.WarningAmber,
                        accentColor = StatusAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item(key = "tracker_header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Real Member Tracker",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary
                        )
                        Text(
                            text = "${uiState.filteredMembers.size} of ${uiState.allMembers.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }

                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = {
                            Text(
                                text = "Search name, email, ID, or +91",
                                color = TextMuted
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "Search members",
                                tint = TextSecondary
                            )
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("clear_member_search")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = TextSecondary
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SlateCard,
                            unfocusedContainerColor = SlateCard,
                            focusedBorderColor = NeonLime,
                            unfocusedBorderColor = SlateBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = NeonLime
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("member_search_input")
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(MemberFilter.entries) { filter ->
                            val selected = uiState.selectedFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { onFilterSelected(filter) },
                                label = {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelLarge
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
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("member_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (uiState.filteredMembers.isEmpty()) {
                item(key = "empty_members") {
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
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = if (uiState.allMembers.isEmpty()) {
                                    "No real members signed up yet"
                                } else {
                                    "No matching members found"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = if (uiState.allMembers.isEmpty()) {
                                    "All sample data is removed. Real users appear here as soon as they sign in with Google."
                                } else {
                                    "Try clearing the search query or switching status filter."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            if (uiState.allMembers.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = {
                                        onSearchQueryChange("")
                                        onFilterSelected(MemberFilter.ALL)
                                    },
                                    border = BorderStroke(1.dp, NeonLime),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Reset Filters", color = NeonLime)
                                }
                            }
                        }
                    }
                }
            } else {
                items(
                    items = uiState.filteredMembers,
                    key = { it.uid }
                ) { member ->
                    MemberTrackerRowCard(
                        member = member,
                        isOnFloorToday = member.isCheckedInForDay(uiState.todayEpochDay),
                        onWhatsAppReminder = {
                            val opened = openWhatsAppReminder(context, member, gymName)
                            if (!opened) {
                                onToast("Could not open WhatsApp or browser for ${member.phone}")
                            }
                        },
                        onRenewOneMonth = { onRenewMember(member.uid) },
                        onRequestRemove = { memberToRemove = member }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    memberToRemove?.let { target ->
        AlertDialog(
            onDismissRequest = { memberToRemove = null },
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
                    text = "This removes ${target.name} (${target.realMemberCode}, ${target.email}) from your gym membership list, clears their workouts/diet, and updates live occupancy.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveMember(target.uid)
                        memberToRemove = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StatusCrimson,
                        contentColor = TextPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_remove_member_button")
                ) {
                    Text("Remove Member", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { memberToRemove = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun OwnerKpiCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = accentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary,
                maxLines = 1
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MemberTrackerRowCard(
    member: GymMemberUi,
    isOnFloorToday: Boolean,
    onWhatsAppReminder: () -> Unit,
    onRenewOneMonth: () -> Unit,
    onRequestRemove: () -> Unit
) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("member_card_${member.uid}")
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
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = member.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            color = SlateElevated,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(1.dp, SlateBorder)
                        ) {
                            Text(
                                text = if (member.hasAssignedPlan) {
                                    "${member.planType} • ₹${member.effectiveRateInr}"
                                } else {
                                    "No Plan"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (member.hasAssignedPlan) NeonLime else StatusAmber,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${member.realMemberCode} • ${member.email}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ElectricCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (member.hasAssignedPlan) {
                            "${member.phone} • ${member.clampedDaysRemaining}d left (Exp: ${member.formattedExpiry})"
                        } else {
                            "${member.phone} • Pending Owner plan & dates"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    MembershipStatusBadge(
                        status = member.status,
                        daysRemaining = member.daysRemaining
                    )
                    if (isOnFloorToday) {
                        Surface(
                            color = StatusEmeraldBg,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.5f))
                        ) {
                            Text(
                                text = "On Floor • ${member.checkInCountToday} QR",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusEmerald,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onWhatsAppReminder,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StatusEmerald.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("whatsapp_reminder_${member.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Chat,
                        contentDescription = "Send WhatsApp Reminder",
                        tint = StatusEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "WhatsApp",
                        style = MaterialTheme.typography.labelLarge,
                        color = StatusEmerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onRenewOneMonth,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonLime,
                        contentColor = OnNeonLime
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("renew_member_${member.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Autorenew,
                        contentDescription = "Renew membership by 1 month",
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
                        modifier = Modifier.testTag("remove_member_${member.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Remove ${member.name} from membership list",
                            tint = StatusCrimson
                        )
                    }
                }
            }
        }
    }
}
