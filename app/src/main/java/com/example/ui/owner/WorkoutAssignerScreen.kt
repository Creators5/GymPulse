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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.GymPulseUiState
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonLimeContainer
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val QUICK_EXERCISE_PRESETS = listOf(
    "Barbell Back Squat",
    "Incline Dumbbell Press",
    "Lat Pulldown",
    "Romanian Deadlift",
    "Cable Lateral Raise",
    "Face Pulls"
)

private val DAY_OPTIONS = listOf(
    1 to "Day 1 • Push",
    2 to "Day 2 • Pull",
    3 to "Day 3 • Legs",
    4 to "Day 4 • Upper",
    5 to "Day 5 • Conditioning"
)

@Composable
fun WorkoutAssignerScreen(
    uiState: GymPulseUiState,
    onSelectMemberForPreview: (String) -> Unit,
    onAssignWorkout: (memberUid: String, dayIndex: Int, dayTitle: String, exerciseName: String, sets: Int, reps: String) -> Unit,
    onDeleteExercise: (memberUid: String, exerciseId: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeMemberUid = uiState.activeMember?.uid ?: uiState.allMembers.firstOrNull()?.uid.orEmpty()
    var selectedMemberUid by rememberSaveable { mutableStateOf(activeMemberUid) }

    LaunchedEffect(activeMemberUid, uiState.allMembers) {
        if (selectedMemberUid.isBlank() || uiState.allMembers.none { it.uid == selectedMemberUid }) {
            selectedMemberUid = activeMemberUid
        }
    }

    var selectedDayIndex by rememberSaveable { mutableIntStateOf(1) }
    var exerciseName by rememberSaveable { mutableStateOf("") }
    var sets by rememberSaveable { mutableIntStateOf(4) }
    var reps by rememberSaveable { mutableStateOf("10-12") }
    var validationError by remember { mutableStateOf<String?>(null) }

    val selectedDayTitle = DAY_OPTIONS.firstOrNull { it.first == selectedDayIndex }?.second
        ?: "Day $selectedDayIndex"

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "assign_header") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Trainer Workout Assigner",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Push custom exercises (sets × reps) directly to any real signed-up member.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }

            if (uiState.allMembers.isEmpty()) {
                item(key = "assign_no_members") {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(18.dp),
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
                                text = "No real members signed up yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "Once members sign in with Google and complete registration, you can assign workouts to their plans here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            } else {
                item(key = "member_selector") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "1. Select Real Member",
                            style = MaterialTheme.typography.titleSmall,
                            color = NeonLime
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(uiState.allMembers, key = { it.uid }) { member ->
                                val selected = member.uid == selectedMemberUid
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        selectedMemberUid = member.uid
                                        onSelectMemberForPreview(member.uid)
                                    },
                                    label = {
                                        Text(
                                            text = "${member.name} (${member.realMemberCode})",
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
                                        .testTag("assign_member_chip_${member.uid}")
                                )
                            }
                        }
                    }
                }

                item(key = "assign_form_card") {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(20.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = "2. Training Day & Exercise",
                                style = MaterialTheme.typography.titleSmall,
                                color = NeonLime
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(DAY_OPTIONS) { (idx, label) ->
                                    val selected = idx == selectedDayIndex
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedDayIndex = idx },
                                        label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            containerColor = SlateElevated,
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

                            OutlinedTextField(
                                value = exerciseName,
                                onValueChange = {
                                    exerciseName = it
                                    validationError = null
                                },
                                label = { Text("Exercise Name") },
                                placeholder = { Text("e.g., Barbell Bench Press", color = TextMuted) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.FitnessCenter,
                                        contentDescription = null,
                                        tint = NeonLime
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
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
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("assign_exercise_input")
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(QUICK_EXERCISE_PRESETS) { preset ->
                                    SuggestionChip(
                                        onClick = {
                                            exerciseName = preset
                                            validationError = null
                                        },
                                        label = {
                                            Text(preset, style = MaterialTheme.typography.bodySmall)
                                        },
                                        colors = SuggestionChipDefaults.suggestionChipColors(
                                            containerColor = SlateElevated,
                                            labelColor = TextSecondary
                                        ),
                                        border = BorderStroke(1.dp, SlateBorder),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Sets",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextSecondary
                                    )
                                    Surface(
                                        color = SlateElevated,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, SlateBorder)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = { if (sets > 1) sets-- },
                                                modifier = Modifier.testTag("assign_sets_minus")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Remove,
                                                    contentDescription = "Decrease sets",
                                                    tint = TextPrimary
                                                )
                                            }
                                            Text(
                                                text = sets.toString(),
                                                style = MaterialTheme.typography.titleLarge,
                                                color = NeonLime
                                            )
                                            IconButton(
                                                onClick = { if (sets < 10) sets++ },
                                                modifier = Modifier.testTag("assign_sets_plus")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Increase sets",
                                                    tint = TextPrimary
                                                )
                                            }
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = reps,
                                    onValueChange = {
                                        reps = it
                                        validationError = null
                                    },
                                    label = { Text("Reps / Target") },
                                    placeholder = { Text("10-12", color = TextMuted) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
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
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("assign_reps_input")
                                )
                            }

                            if (validationError != null) {
                                Text(
                                    text = validationError!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            Button(
                                onClick = {
                                    when {
                                        selectedMemberUid.isBlank() -> {
                                            validationError = "Select a member first."
                                        }
                                        exerciseName.isBlank() -> {
                                            validationError = "Enter an exercise name or tap a quick preset."
                                        }
                                        reps.isBlank() -> {
                                            validationError = "Enter a target rep range (e.g., 10-12)."
                                        }
                                        else -> {
                                            onAssignWorkout(
                                                selectedMemberUid,
                                                selectedDayIndex,
                                                selectedDayTitle,
                                                exerciseName,
                                                sets,
                                                reps
                                            )
                                            exerciseName = ""
                                            validationError = null
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NeonLime,
                                    contentColor = OnNeonLime
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .testTag("assign_workout_submit")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Assign Exercise ($sets × $reps)",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                item(key = "assigned_list_header") {
                    val memberName = uiState.allMembers.firstOrNull { it.uid == selectedMemberUid }?.name ?: "Member"
                    Text(
                        text = "Active Plan for $memberName",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }

                val dayExercises = uiState.activeMemberExercises.filter { it.dayIndex == selectedDayIndex }
                if (dayExercises.isEmpty()) {
                    item(key = "no_assigned_for_day") {
                        Surface(
                            color = SlateCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No exercises assigned yet for $selectedDayTitle. Use the form above to add one.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(dayExercises, key = { it.id }) { exercise ->
                        Surface(
                            color = SlateCard,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = exercise.exerciseName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${exercise.sets} sets × ${exercise.reps} reps • ${exercise.completedSets}/${exercise.sets} done",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (exercise.isFullyComplete) StatusEmerald else TextSecondary
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteExercise(selectedMemberUid, exercise.id) },
                                    modifier = Modifier.testTag("delete_assigned_exercise_${exercise.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Remove exercise",
                                        tint = TextMuted
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}
