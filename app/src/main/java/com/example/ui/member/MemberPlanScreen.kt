package com.example.ui.member

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DietMealUi
import com.example.data.model.DietPlanUi
import com.example.data.model.WorkoutExerciseUi
import com.example.ui.GymPulseUiState
import com.example.ui.components.AthleticImageBanner
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonLimeContainer
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun MemberPlanScreen(
    uiState: GymPulseUiState,
    onSelectWorkoutDay: (Int) -> Unit,
    onToggleSet: (WorkoutExerciseUi, Int) -> Unit,
    onOpenAiGenerator: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            uiState.activeMember?.let { member ->
                val summaryText = if (member.hasAssignedPlan) {
                    "My Membership: ${member.planType} Plan • ${member.clampedDaysRemaining} days remaining (Exp: ${member.formattedExpiry})"
                } else {
                    "My Membership: Pending Owner Plan • 0 days remaining"
                }
                Surface(
                    color = SlateElevated,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (member.isAccessActive) NeonLime else StatusAmber,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = SlateCard,
                contentColor = NeonLime,
                indicator = { tabPositions ->
                    if (selectedTabIndex < tabPositions.size) {
                        SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTabIndex]),
                            color = NeonLime
                        )
                    }
                }
            ) {
                Tab(
                    selected = selectedTabIndex == 0,
                    onClick = { selectedTabIndex = 0 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FitnessCenter,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Workout", style = MaterialTheme.typography.labelLarge)
                        }
                    },
                    modifier = Modifier.testTag("plan_tab_workout")
                )
                Tab(
                    selected = selectedTabIndex == 1,
                    onClick = { selectedTabIndex = 1 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restaurant,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Indian Diet", style = MaterialTheme.typography.labelLarge)
                        }
                    },
                    modifier = Modifier.testTag("plan_tab_diet")
                )
            }

            if (selectedTabIndex == 0) {
                WorkoutPlanContent(
                    exercises = uiState.activeMemberExercises,
                    selectedDayIndex = uiState.selectedWorkoutDay,
                    onSelectDay = onSelectWorkoutDay,
                    onToggleSet = onToggleSet,
                    onOpenAiGenerator = onOpenAiGenerator
                )
            } else {
                DietPlanContent(
                    dietPlan = uiState.activeMemberDietPlan,
                    onOpenAiGenerator = onOpenAiGenerator
                )
            }
        }
    }
}

@Composable
private fun WorkoutPlanContent(
    exercises: List<WorkoutExerciseUi>,
    selectedDayIndex: Int,
    onSelectDay: (Int) -> Unit,
    onToggleSet: (WorkoutExerciseUi, Int) -> Unit,
    onOpenAiGenerator: () -> Unit
) {
    val availableDays = exercises
        .map { it.dayIndex to it.dayTitle }
        .distinctBy { it.first }
        .sortedBy { it.first }

    val dayExercises = exercises.filter { it.dayIndex == selectedDayIndex }
    val totalSets = dayExercises.sumOf { it.sets }
    val completedSets = dayExercises.sumOf { it.completedSets }
    val progress by animateFloatAsState(
        targetValue = if (totalSets > 0) completedSets.toFloat() / totalSets else 0f,
        label = "workoutProgress"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (availableDays.isNotEmpty()) {
            item(key = "day_chips") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableDays, key = { it.first }) { (dayIdx, dayTitle) ->
                        val selected = dayIdx == selectedDayIndex
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectDay(dayIdx) },
                            label = {
                                Text(
                                    text = dayTitle,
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
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }

            item(key = "day_progress_card") {
                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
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
                            Text(
                                text = "Today's Set Progress",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = "$completedSets / $totalSets sets",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (completedSets == totalSets && totalSets > 0) StatusEmerald else NeonLime
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progress },
                            color = if (completedSets == totalSets && totalSets > 0) StatusEmerald else NeonLime,
                            trackColor = SlateElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }

            items(dayExercises, key = { it.id }) { exercise ->
                WorkoutChecklistCard(
                    exercise = exercise,
                    onToggleSet = { setIndex -> onToggleSet(exercise, setIndex) }
                )
            }
        } else {
            item(key = "empty_workout") {
                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FitnessCenter,
                            contentDescription = null,
                            tint = NeonLime,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "No workouts assigned yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Ask your trainer to assign exercises or generate a 5-day split with Gemini AI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Button(
                            onClick = onOpenAiGenerator,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonLime,
                                contentColor = OnNeonLime
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Generate AI Plan", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun WorkoutChecklistCard(
    exercise: WorkoutExerciseUi,
    onToggleSet: (Int) -> Unit
) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (exercise.isFullyComplete) StatusEmerald.copy(alpha = 0.6f) else SlateBorder
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("workout_card_${exercise.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = exercise.exerciseName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${exercise.sets} sets × ${exercise.reps} reps",
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonLime
                        )
                        Surface(
                            color = SlateElevated,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (exercise.isAiGenerated) "AI Split" else "Trainer",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (exercise.isAiGenerated) ElectricCyan else TextSecondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (exercise.isFullyComplete) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Exercise completed",
                        tint = StatusEmerald,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Individual tappable set checkboxes (>= 48.dp touch target!)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(exercise.sets) { setIdx ->
                    val checked = setIdx < exercise.completedSets
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (checked) StatusEmeraldBg else SlateElevated)
                            .border(
                                width = 1.dp,
                                color = if (checked) StatusEmerald else SlateBorder,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onToggleSet(setIdx) }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("set_checkbox_${exercise.id}_$setIdx"),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (checked) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Set ${setIdx + 1} done",
                                    tint = StatusEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = "Set ${setIdx + 1}",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (checked) StatusEmerald else TextSecondary,
                                fontWeight = if (checked) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DietPlanContent(
    dietPlan: DietPlanUi?,
    onOpenAiGenerator: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "diet_hero") {
            AthleticImageBanner(
                drawableRes = R.drawable.img_indian_meal_hero,
                contentDescription = "Indian high-protein fitness meal prep",
                badgeText = dietPlan?.let { "${it.dietPreference.uppercase()} • ${it.budgetTier.uppercase()}" }
                    ?: "INDIAN NUTRITION",
                title = dietPlan?.planTitle ?: "Daily Indian Meal Targets",
                subtitle = dietPlan?.let {
                    "${it.totalCalories} kcal/day • ${it.totalProteinGrams}g Protein (${it.goal})"
                } ?: "Generate a personalized Indian diet chart with Gemini"
            )
        }

        if (dietPlan != null) {
            item(key = "macro_totals") {
                val totalCarbs = dietPlan.meals.sumOf { it.carbsGrams }
                val totalFats = dietPlan.meals.sumOf { it.fatsGrams }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MacroPillCard("Calories", "${dietPlan.totalCalories}", "kcal", NeonLime, Modifier.weight(1f))
                    MacroPillCard("Protein", "${dietPlan.totalProteinGrams}g", "target", StatusEmerald, Modifier.weight(1f))
                    MacroPillCard("Carbs", "${totalCarbs}g", "daily", ElectricCyan, Modifier.weight(1f))
                    MacroPillCard("Fats", "${totalFats}g", "daily", StatusAmber, Modifier.weight(1f))
                }
            }

            items(dietPlan.meals, key = { it.id }) { meal ->
                IndianMealCard(meal = meal)
            }
        }

        item(key = "regenerate_cta") {
            Button(
                onClick = onOpenAiGenerator,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonLime,
                    contentColor = OnNeonLime
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("diet_open_ai_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Customize Diet & Split with AI Coach",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun MacroPillCard(
    label: String,
    value: String,
    unit: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = accent,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "$label ($unit)",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun IndianMealCard(meal: DietMealUi) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = NeonLimeContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = meal.mealSlot.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonLime,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                Text(
                    text = "${meal.calories} kcal • ${meal.proteinGrams}g Protein",
                    style = MaterialTheme.typography.labelMedium,
                    color = StatusEmerald
                )
            }
            Text(
                text = meal.foodItems,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
            Text(
                text = "Carbs ${meal.carbsGrams}g • Fats ${meal.fatsGrams}g",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
        }
    }
}
