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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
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
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.StatusEmeraldBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val DEFAULT_DAY_LABELS = listOf(
    1 to "Day 1 • Push",
    2 to "Day 2 • Pull",
    3 to "Day 3 • Legs",
    4 to "Day 4 • Upper",
    5 to "Day 5 • Conditioning"
)

private val MEAL_SLOT_PRESETS = listOf(
    "Breakfast",
    "Lunch",
    "Pre-Workout Snack",
    "Dinner",
    "Post-Workout"
)

@Composable
fun MemberPlanScreen(
    uiState: GymPulseUiState,
    onSelectWorkoutDay: (Int) -> Unit,
    onToggleSet: (WorkoutExerciseUi, Int) -> Unit,
    onSaveExercise: (
        exerciseId: String?,
        dayIndex: Int,
        dayTitle: String,
        exerciseName: String,
        sets: Int,
        reps: String,
        existingCompletedSets: Int
    ) -> Unit,
    onDeleteExercise: (String) -> Unit,
    onSaveMeal: (
        mealId: String?,
        mealSlot: String,
        foodItems: String,
        calories: Int,
        proteinGrams: Int,
        carbsGrams: Int,
        fatsGrams: Int
    ) -> Unit,
    onDeleteMeal: (String) -> Unit,
    onOpenAiGenerator: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var editingExercise by remember { mutableStateOf<WorkoutExerciseUi?>(null) }
    var isAddingExercise by remember { mutableStateOf(false) }
    var editingMeal by remember { mutableStateOf<DietMealUi?>(null) }
    var isAddingMeal by remember { mutableStateOf(false) }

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
                    "My Membership: ${member.planType} • ${member.clampedDaysRemaining}d left (Exp: ${member.formattedExpiry})"
                } else {
                    "My Membership: Pending Owner Plan • 0 days remaining"
                }
                Surface(
                    color = SlateElevated,
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(12.dp),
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
                    onAddExerciseClick = { isAddingExercise = true },
                    onEditExerciseClick = { editingExercise = it },
                    onDeleteExerciseClick = onDeleteExercise,
                    onOpenAiGenerator = onOpenAiGenerator
                )
            } else {
                DietPlanContent(
                    dietPlan = uiState.activeMemberDietPlan,
                    onAddMealClick = { isAddingMeal = true },
                    onEditMealClick = { editingMeal = it },
                    onDeleteMealClick = onDeleteMeal,
                    onOpenAiGenerator = onOpenAiGenerator
                )
            }
        }
    }

    if (isAddingExercise || editingExercise != null) {
        val current = editingExercise
        val defaultTitle = current?.dayTitle
            ?: uiState.activeMemberExercises.firstOrNull { it.dayIndex == uiState.selectedWorkoutDay }?.dayTitle
            ?: DEFAULT_DAY_LABELS.firstOrNull { it.first == uiState.selectedWorkoutDay }?.second
            ?: "Day ${uiState.selectedWorkoutDay}"

        WorkoutExerciseEditorDialog(
            initialExercise = current,
            defaultDayIndex = current?.dayIndex ?: uiState.selectedWorkoutDay,
            defaultDayTitle = defaultTitle,
            onDismiss = {
                isAddingExercise = false
                editingExercise = null
            },
            onSave = { dayIdx, dayTitle, name, sets, reps ->
                onSaveExercise(
                    current?.id,
                    dayIdx,
                    dayTitle,
                    name,
                    sets,
                    reps,
                    current?.completedSets ?: 0
                )
                isAddingExercise = false
                editingExercise = null
            }
        )
    }

    if (isAddingMeal || editingMeal != null) {
        val current = editingMeal
        MealEditorDialog(
            initialMeal = current,
            onDismiss = {
                isAddingMeal = false
                editingMeal = null
            },
            onSave = { slot, foods, calories, protein, carbs, fats ->
                onSaveMeal(current?.id, slot, foods, calories, protein, carbs, fats)
                isAddingMeal = false
                editingMeal = null
            }
        )
    }
}

@Composable
private fun WorkoutPlanContent(
    exercises: List<WorkoutExerciseUi>,
    selectedDayIndex: Int,
    onSelectDay: (Int) -> Unit,
    onToggleSet: (WorkoutExerciseUi, Int) -> Unit,
    onAddExerciseClick: () -> Unit,
    onEditExerciseClick: (WorkoutExerciseUi) -> Unit,
    onDeleteExerciseClick: (String) -> Unit,
    onOpenAiGenerator: (String?) -> Unit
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
        item(key = "workout_editor_toolbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onAddExerciseClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonLime,
                        contentColor = OnNeonLime
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("member_add_exercise_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add workout exercise",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add Exercise",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        onOpenAiGenerator(
                            "Suggest 2 smart exercise swaps or improvements with exact sets x reps for my Day $selectedDayIndex workout."
                        )
                    },
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("workout_ask_ai_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Ask AI Coach",
                        tint = ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ask AI Swap", color = ElectricCyan)
                }
            }
        }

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
                    onToggleSet = { setIndex -> onToggleSet(exercise, setIndex) },
                    onEditClick = { onEditExerciseClick(exercise) },
                    onDeleteClick = { onDeleteExerciseClick(exercise.id) }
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
                            text = "No workouts in your planner yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Tap 'Add Exercise' above to build your own split, or generate a 5-day workout & diet plan with Gemini AI.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Button(
                            onClick = { onOpenAiGenerator(null) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ElectricCyan,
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
                            Text("Generate AI Split & Diet", fontWeight = FontWeight.Bold)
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
    onToggleSet: (Int) -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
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
                                text = if (exercise.isFullyComplete) {
                                    "Done"
                                } else if (exercise.aiGenerated) {
                                    "AI Split"
                                } else {
                                    "Custom"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    exercise.isFullyComplete -> StatusEmerald
                                    exercise.aiGenerated -> ElectricCyan
                                    else -> TextSecondary
                                },
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (exercise.isFullyComplete) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Exercise completed",
                            tint = StatusEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.testTag("edit_exercise_${exercise.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${exercise.exerciseName}",
                            tint = ElectricCyan
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_exercise_${exercise.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${exercise.exerciseName}",
                            tint = StatusCrimson
                        )
                    }
                }
            }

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
    onAddMealClick: () -> Unit,
    onEditMealClick: (DietMealUi) -> Unit,
    onDeleteMealClick: (String) -> Unit,
    onOpenAiGenerator: (String?) -> Unit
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
                title = dietPlan?.planTitle ?: "Daily Indian Meal Planner",
                subtitle = dietPlan?.let {
                    "${it.totalCalories} kcal/day • ${it.totalProteinGrams}g Protein (${it.goal})"
                } ?: "Add meals manually or generate with Gemini"
            )
        }

        item(key = "diet_editor_toolbar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onAddMealClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonLime,
                        contentColor = OnNeonLime
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("member_add_meal_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Add meal",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Add Meal",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = {
                        onOpenAiGenerator(
                            "Suggest a budget-friendly high-protein Indian meal swap with exact calories, protein, carbs, and fats."
                        )
                    },
                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("diet_ask_ai_swap_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = "Ask AI Coach for meal swap",
                        tint = ElectricCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("AI Meal Swap", color = ElectricCyan)
                }
            }
        }

        if (dietPlan != null && dietPlan.meals.isNotEmpty()) {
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
                IndianMealCard(
                    meal = meal,
                    onEditClick = { onEditMealClick(meal) },
                    onDeleteClick = { onDeleteMealClick(meal.id) }
                )
            }
        } else {
            item(key = "empty_diet_meals") {
                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restaurant,
                            contentDescription = null,
                            tint = NeonLime,
                            modifier = Modifier.size(34.dp)
                        )
                        Text(
                            text = "No meals added yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Tap 'Add Meal' to enter your Indian meals & macros, or let Gemini build a complete 4-meal plan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        item(key = "regenerate_cta") {
            OutlinedButton(
                onClick = { onOpenAiGenerator(null) },
                border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.7f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("diet_open_ai_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = NeonLime,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Build Full 5-Day Split & Diet with AI",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonLime,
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
    accent: Color,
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
private fun IndianMealCard(
    meal: DietMealUi,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Surface(
        color = SlateCard,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("meal_card_${meal.id}")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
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
                        text = "${meal.calories} kcal • ${meal.proteinGrams}g P",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusEmerald
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEditClick,
                        modifier = Modifier.testTag("edit_meal_${meal.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit ${meal.mealSlot}",
                            tint = ElectricCyan
                        )
                    }
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier.testTag("delete_meal_${meal.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete ${meal.mealSlot}",
                            tint = StatusCrimson
                        )
                    }
                }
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

@Composable
private fun WorkoutExerciseEditorDialog(
    initialExercise: WorkoutExerciseUi?,
    defaultDayIndex: Int,
    defaultDayTitle: String,
    onDismiss: () -> Unit,
    onSave: (dayIndex: Int, dayTitle: String, exerciseName: String, sets: Int, reps: String) -> Unit
) {
    var dayIndex by remember { mutableIntStateOf(defaultDayIndex.coerceIn(1, 7)) }
    var dayTitle by remember { mutableStateOf(defaultDayTitle) }
    var exerciseName by remember { mutableStateOf(initialExercise?.exerciseName ?: "") }
    var sets by remember { mutableIntStateOf(initialExercise?.sets ?: 3) }
    var reps by remember { mutableStateOf(initialExercise?.reps ?: "10-12") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateCard,
        title = {
            Text(
                text = if (initialExercise == null) "Add Workout Exercise" else "Edit Workout Exercise",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Training Day",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(DEFAULT_DAY_LABELS) { (idx, label) ->
                        val selected = dayIndex == idx
                        FilterChip(
                            selected = selected,
                            onClick = {
                                dayIndex = idx
                                dayTitle = label
                            },
                            label = { Text("Day $idx") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SlateElevated,
                                labelColor = TextSecondary,
                                selectedContainerColor = NeonLimeContainer,
                                selectedLabelColor = NeonLime
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = dayTitle,
                    onValueChange = {
                        dayTitle = it
                        errorMsg = null
                    },
                    label = { Text("Day Focus Title") },
                    singleLine = true,
                    colors = editorTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = exerciseName,
                    onValueChange = {
                        exerciseName = it
                        errorMsg = null
                    },
                    label = { Text("Exercise Name") },
                    placeholder = { Text("e.g., Incline Dumbbell Press", color = TextMuted) },
                    singleLine = true,
                    colors = editorTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_exercise_name")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = SlateElevated,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = { if (sets > 1) sets-- }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Decrease sets", tint = TextPrimary)
                            }
                            Text("$sets sets", style = MaterialTheme.typography.titleSmall, color = NeonLime)
                            IconButton(onClick = { if (sets < 10) sets++ }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Increase sets", tint = TextPrimary)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = reps,
                        onValueChange = {
                            reps = it
                            errorMsg = null
                        },
                        label = { Text("Reps") },
                        singleLine = true,
                        colors = editorTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusCrimson)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when {
                        exerciseName.trim().length < 2 -> errorMsg = "Enter a valid exercise name."
                        dayTitle.trim().length < 2 -> errorMsg = "Enter a day title."
                        reps.trim().isEmpty() -> errorMsg = "Enter target reps."
                        else -> onSave(dayIndex, dayTitle.trim(), exerciseName.trim(), sets, reps.trim())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dialog_save_exercise_button")
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun MealEditorDialog(
    initialMeal: DietMealUi?,
    onDismiss: () -> Unit,
    onSave: (
        mealSlot: String,
        foodItems: String,
        calories: Int,
        proteinGrams: Int,
        carbsGrams: Int,
        fatsGrams: Int
    ) -> Unit
) {
    var mealSlot by remember { mutableStateOf(initialMeal?.mealSlot ?: "Breakfast") }
    var foodItems by remember { mutableStateOf(initialMeal?.foodItems ?: "") }
    var caloriesText by remember { mutableStateOf((initialMeal?.calories ?: 450).toString()) }
    var proteinText by remember { mutableStateOf((initialMeal?.proteinGrams ?: 28).toString()) }
    var carbsText by remember { mutableStateOf((initialMeal?.carbsGrams ?: 45).toString()) }
    var fatsText by remember { mutableStateOf((initialMeal?.fatsGrams ?: 14).toString()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateCard,
        title = {
            Text(
                text = if (initialMeal == null) "Add Meal to Planner" else "Edit Meal",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(MEAL_SLOT_PRESETS) { preset ->
                        val selected = mealSlot.equals(preset, ignoreCase = true)
                        FilterChip(
                            selected = selected,
                            onClick = { mealSlot = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = SlateElevated,
                                labelColor = TextSecondary,
                                selectedContainerColor = NeonLimeContainer,
                                selectedLabelColor = NeonLime
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = mealSlot,
                    onValueChange = {
                        mealSlot = it
                        errorMsg = null
                    },
                    label = { Text("Meal Slot") },
                    singleLine = true,
                    colors = editorTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = foodItems,
                    onValueChange = {
                        foodItems = it
                        errorMsg = null
                    },
                    label = { Text("Foods & Portions") },
                    placeholder = { Text("e.g., 150g Paneer Bhurji + 2 Rotis + Salad", color = TextMuted) },
                    minLines = 2,
                    maxLines = 4,
                    colors = editorTextFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dialog_meal_foods")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = caloriesText,
                        onValueChange = { caloriesText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("kcal") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = editorTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = proteinText,
                        onValueChange = { proteinText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Prot(g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = editorTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = carbsText,
                        onValueChange = { carbsText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Carbs(g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = editorTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = fatsText,
                        onValueChange = { fatsText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Fats(g)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        colors = editorTextFieldColors(),
                        modifier = Modifier.weight(1f)
                    )
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = StatusCrimson)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cal = caloriesText.toIntOrNull()
                    val prot = proteinText.toIntOrNull()
                    val carbs = carbsText.toIntOrNull() ?: 0
                    val fats = fatsText.toIntOrNull() ?: 0
                    when {
                        mealSlot.trim().length < 2 -> errorMsg = "Enter a valid meal slot."
                        foodItems.trim().length < 2 -> errorMsg = "Describe your foods & portions."
                        cal == null || prot == null -> errorMsg = "Enter valid numeric calories and protein."
                        else -> onSave(mealSlot.trim(), foodItems.trim(), cal, prot, carbs, fats)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = NeonLime, contentColor = OnNeonLime),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("dialog_save_meal_button")
            ) {
                Text("Save Meal", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
private fun editorTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = SlateElevated,
    unfocusedContainerColor = SlateElevated,
    focusedBorderColor = NeonLime,
    unfocusedBorderColor = SlateBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = NeonLime,
    unfocusedLabelColor = TextSecondary,
    cursorColor = NeonLime
)
