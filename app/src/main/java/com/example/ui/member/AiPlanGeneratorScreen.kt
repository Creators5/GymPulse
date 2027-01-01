package com.example.ui.member

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.AiBudgetTier
import com.example.data.model.AiCoachMessage
import com.example.data.model.AiDietPreference
import com.example.data.model.AiFitnessGoal
import com.example.data.model.AiPlanRequest
import com.example.data.model.GeneratedFitnessPlan
import com.example.ui.AiCoachUiState
import com.example.ui.AiGenerationUiState
import com.example.ui.GymPulseUiState
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonLime
import com.example.ui.theme.NeonLimeContainer
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.StatusCrimsonBg
import com.example.ui.theme.StatusEmerald
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

private val COACH_QUICK_PROMPTS = listOf(
    "Veg protein swap" to "Suggest 3 cheap Indian vegetarian protein swaps (soya/paneer/dal/curd) I can add to my meal planner.",
    "Pre-workout ₹50" to "Give me 3 Indian pre-workout snack ideas under ₹50 with calories & protein.",
    "Soreness recovery" to "My muscles are sore today. How should I adjust my workout volume, sleep, and hydration?",
    "Express 30m workout" to "Compress my current workout day into a high-efficiency 30-minute routine."
)

@Composable
fun AiPlanGeneratorScreen(
    uiState: GymPulseUiState,
    initialSubTabIndex: Int,
    onSubTabHandled: () -> Unit,
    onSendCoachMessage: (String) -> Unit,
    onClearCoachChat: () -> Unit,
    onGenerate: (AiPlanRequest) -> Unit,
    onSavePlan: () -> Unit,
    onClearPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by rememberSaveable { mutableIntStateOf(initialSubTabIndex) }

    LaunchedEffect(initialSubTabIndex) {
        if (initialSubTabIndex >= 0) {
            selectedSubTab = initialSubTabIndex
            onSubTabHandled()
        }
    }

    LaunchedEffect(uiState.aiGenerationState) {
        if (uiState.aiGenerationState !is AiGenerationUiState.Idle) {
            selectedSubTab = 1
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
        ) {
            TabRow(
                selectedTabIndex = selectedSubTab,
                containerColor = SlateCard,
                contentColor = NeonLime,
                indicator = { tabPositions ->
                    if (selectedSubTab < tabPositions.size) {
                        SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedSubTab]),
                            color = NeonLime
                        )
                    }
                }
            ) {
                Tab(
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubbleOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("AI Coach Chat", style = MaterialTheme.typography.labelLarge)
                        }
                    },
                    modifier = Modifier.testTag("ai_tab_chat")
                )
                Tab(
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 },
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("5-Day Plan Builder", style = MaterialTheme.typography.labelLarge)
                        }
                    },
                    modifier = Modifier.testTag("ai_tab_builder")
                )
            }

            if (selectedSubTab == 0) {
                AiCoachChatPane(
                    uiState = uiState,
                    coachState = uiState.aiCoachState,
                    onSendMessage = onSendCoachMessage,
                    onClearChat = onClearCoachChat,
                    onJumpToBuilder = { selectedSubTab = 1 }
                )
            } else {
                AiPlanBuilderPane(
                    aiState = uiState.aiGenerationState,
                    onGenerate = onGenerate,
                    onSavePlan = onSavePlan,
                    onClearPreview = onClearPreview
                )
            }
        }
    }
}

@Composable
private fun AiCoachChatPane(
    uiState: GymPulseUiState,
    coachState: AiCoachUiState,
    onSendMessage: (String) -> Unit,
    onClearChat: () -> Unit,
    onJumpToBuilder: () -> Unit
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(coachState.messages.size, coachState.streamingReply) {
        val total = coachState.messages.size + if (coachState.isStreaming) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Context-aware header
        Surface(
            color = SlateElevated,
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.4f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Live Gemini Gym & Indian Diet Coach",
                        style = MaterialTheme.typography.labelLarge,
                        color = ElectricCyan
                    )
                    val gym = uiState.gymStatus
                    val diet = uiState.activeMemberDietPlan
                    Text(
                        text = "Day ${uiState.selectedWorkoutDay} (${uiState.activeMemberExercises.count { it.dayIndex == uiState.selectedWorkoutDay }} ex) • ${diet?.totalCalories ?: 0} kcal • ${gym?.activeOccupancy ?: 0}/${gym?.maxCapacity ?: 35} on floor",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
                if (coachState.messages.isNotEmpty() && !coachState.isStreaming) {
                    IconButton(onClick = onClearChat) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear AI chat",
                            tint = TextSecondary
                        )
                    }
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(key = "coach_intro") {
                Surface(
                    color = SlateCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Ask me anytime for exercise swaps, form fixes, meal macro estimates, or crowd-aware quick sessions — I use your current workout & Indian meal plan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(COACH_QUICK_PROMPTS) { (label, prompt) ->
                                SuggestionChip(
                                    onClick = { onSendMessage(prompt) },
                                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                    colors = SuggestionChipDefaults.suggestionChipColors(
                                        containerColor = SlateElevated,
                                        labelColor = NeonLime
                                    ),
                                    border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.45f)),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                        if (uiState.activeMemberExercises.isEmpty()) {
                            OutlinedButton(
                                onClick = onJumpToBuilder,
                                border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.6f)),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = NeonLime,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Build Full 5-Day Split + Diet First", color = NeonLime)
                            }
                        }
                    }
                }
            }

            items(coachState.messages, key = { it.id }) { msg ->
                CoachMessageBubble(message = msg)
            }

            if (coachState.isStreaming) {
                item(key = "streaming_reply") {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = ElectricCyan,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "AI Coach",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                text = coachState.streamingReply.ifBlank { "Thinking based on your plan..." },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }

            if (coachState.errorMessage != null) {
                item(key = "coach_error") {
                    Surface(
                        color = StatusCrimsonBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, StatusCrimson),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = coachState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Chat composer bar
        Surface(
            color = SlateCard,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask for swaps, calories, or form...", color = TextMuted) },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SlateElevated,
                        unfocusedContainerColor = SlateElevated,
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        cursorColor = ElectricCyan
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_coach_chat_input")
                )
                Button(
                    onClick = {
                        val toSend = inputText.trim()
                        if (toSend.isNotEmpty()) {
                            inputText = ""
                            onSendMessage(toSend)
                        }
                    },
                    enabled = inputText.isNotBlank() && !coachState.isStreaming,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricCyan,
                        contentColor = OnNeonLime,
                        disabledContainerColor = SlateElevated,
                        disabledContentColor = TextMuted
                    ),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("ai_coach_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send question to AI Coach",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun CoachMessageBubble(message: AiCoachMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isFromUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = if (message.isFromUser) NeonLimeContainer else SlateCard,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(
                1.dp,
                if (message.isFromUser) NeonLime.copy(alpha = 0.6f) else SlateBorder
            ),
            modifier = Modifier.widthIn(max = 460.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (message.isFromUser) "You" else "AI Coach",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.isFromUser) NeonLime else ElectricCyan,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiPlanBuilderPane(
    aiState: AiGenerationUiState,
    onGenerate: (AiPlanRequest) -> Unit,
    onSavePlan: () -> Unit,
    onClearPreview: () -> Unit
) {
    var weightText by rememberSaveable { mutableStateOf("72") }
    var selectedGoal by rememberSaveable { mutableStateOf(AiFitnessGoal.MUSCLE_GAIN) }
    var selectedDiet by rememberSaveable { mutableStateOf(AiDietPreference.EGGETARIAN) }
    var selectedBudget by rememberSaveable { mutableStateOf(AiBudgetTier.STUDENT) }
    var customNotes by rememberSaveable { mutableStateOf("") }
    var weightError by remember { mutableStateOf<String?>(null) }

    fun submitGeneration() {
        val parsedWeight = weightText.trim().toIntOrNull()
        if (parsedWeight == null || parsedWeight !in 30..200) {
            weightError = "Enter a valid body weight between 30 and 200 kg."
            return
        }
        weightError = null
        onGenerate(
            AiPlanRequest(
                weightKg = parsedWeight,
                goal = selectedGoal,
                dietPreference = selectedDiet,
                budgetTier = selectedBudget,
                customNotes = customNotes.trim()
            )
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(key = "ai_header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = NeonLime,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "5-Day Split & Indian Diet",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                }
                Text(
                    text = "Generates a structured 5-day gym split and 4-meal Indian nutrition chart tailored to your goals & preferences.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }

        item(key = "ai_form") {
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
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { input ->
                            weightText = input.filter { it.isDigit() }.take(3)
                            weightError = null
                        },
                        label = { Text("Current Weight (kg)") },
                        placeholder = { Text("e.g., 72", color = TextMuted) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.MonitorWeight,
                                contentDescription = null,
                                tint = NeonLime
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = weightError != null,
                        supportingText = weightError?.let { msg -> { Text(msg) } },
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
                            .testTag("ai_weight_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Fitness Goal",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AiFitnessGoal.entries.forEach { goal ->
                                val selected = selectedGoal == goal
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedGoal = goal },
                                    label = { Text(goal.label, style = MaterialTheme.typography.labelLarge) },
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
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("ai_goal_${goal.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Indian Diet Preference",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AiDietPreference.entries.forEach { pref ->
                                val selected = selectedDiet == pref
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedDiet = pref },
                                    label = { Text(pref.label, style = MaterialTheme.typography.labelLarge) },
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
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("ai_diet_${pref.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Monthly Food Budget",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextPrimary
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AiBudgetTier.entries.forEach { tier ->
                                val selected = selectedBudget == tier
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedBudget = tier },
                                    label = { Text(tier.label, style = MaterialTheme.typography.labelLarge) },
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
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("ai_budget_${tier.name.lowercase()}")
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = customNotes,
                        onValueChange = { customNotes = it.take(180) },
                        label = { Text("Focus, Injuries or Preferences (Optional)") },
                        placeholder = { Text("e.g., avoid heavy squats, focus on arms, hostel kitchen", color = TextMuted) },
                        maxLines = 2,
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
                            .testTag("ai_custom_notes_input")
                    )

                    val isLoading = aiState is AiGenerationUiState.Loading
                    Button(
                        onClick = { submitGeneration() },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonLime,
                            contentColor = OnNeonLime,
                            disabledContainerColor = NeonLimeContainer,
                            disabledContentColor = NeonLime
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("ai_generate_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                color = NeonLime,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Building your Indian plan...",
                                style = MaterialTheme.typography.labelLarge
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Generate 5-Day Split & Diet",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        when (aiState) {
            is AiGenerationUiState.Idle -> {
                item(key = "ai_hint") {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Includes practical Indian staples like soya chunks, paneer, moong dal, eggs, chicken, poha, and roti with exact protein & calorie totals. You can freely edit any meal or exercise after saving.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }

            is AiGenerationUiState.Loading -> {
                item(key = "ai_loading") {
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, NeonLime.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = NeonLime)
                            Text(
                                text = "Generating 5-Day Split & 4-Meal Indian Diet...",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextPrimary
                            )
                            if (aiState.streamedChars > 0) {
                                Text(
                                    text = "Streaming structured plan (${aiState.streamedChars} chars)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonLime
                                )
                            }
                        }
                    }
                }
            }

            is AiGenerationUiState.Error -> {
                item(key = "ai_error") {
                    Surface(
                        color = StatusCrimsonBg,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, StatusCrimson),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = "Error",
                                    tint = StatusCrimson
                                )
                                Text(
                                    text = "Could not generate AI plan",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StatusCrimson
                                )
                            }
                            Text(
                                text = aiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary
                            )
                            OutlinedButton(
                                onClick = { submitGeneration() },
                                border = BorderStroke(1.dp, StatusCrimson),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    tint = StatusCrimson,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Try Again", color = StatusCrimson)
                            }
                        }
                    }
                }
            }

            is AiGenerationUiState.Preview -> {
                val plan = aiState.plan
                item(key = "ai_preview_summary") {
                    AiPlanPreviewHeader(
                        plan = plan,
                        onSavePlan = onSavePlan,
                        onDiscard = onClearPreview
                    )
                }

                item(key = "ai_preview_diet_title") {
                    Text(
                        text = "4-Meal Indian Diet Chart",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonLime
                    )
                }

                items(plan.meals, key = { "meal_${it.mealSlot}" }) { meal ->
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = meal.mealSlot,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NeonLime
                                )
                                Text(
                                    text = "${meal.calories} kcal • ${meal.proteinGrams}g P",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusEmerald
                                )
                            }
                            Text(
                                text = meal.foodItems,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextPrimary
                            )
                        }
                    }
                }

                item(key = "ai_preview_split_title") {
                    Text(
                        text = "5-Day Workout Split",
                        style = MaterialTheme.typography.titleLarge,
                        color = ElectricCyan
                    )
                }

                items(plan.weeklySplit, key = { "day_${it.dayNumber}" }) { day ->
                    Surface(
                        color = SlateCard,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Day ${day.dayNumber} • ${day.dayTitle}",
                                style = MaterialTheme.typography.titleSmall,
                                color = ElectricCyan
                            )
                            day.exercises.forEach { ex ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "• ${ex.name}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextPrimary,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${ex.sets} × ${ex.reps}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = NeonLime
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(8.dp)) }
    }
}

@Composable
private fun AiPlanPreviewHeader(
    plan: GeneratedFitnessPlan,
    onSavePlan: () -> Unit,
    onDiscard: () -> Unit
) {
    Surface(
        color = NeonLimeContainer,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.5.dp, NeonLime),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = plan.splitTitle,
                style = MaterialTheme.typography.titleLarge,
                color = NeonLime
            )
            Text(
                text = "${plan.totalCalories} kcal/day • ${plan.totalProteinGrams}g Protein • ${plan.dietPreference.label} (${plan.budgetTier.label})",
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary
            )
            Text(
                text = plan.dietSummary,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSavePlan,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonLime,
                        contentColor = OnNeonLime
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("ai_save_to_plan_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdded,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Save to Active Plan",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onDiscard,
                    border = BorderStroke(1.dp, SlateBorder),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Reset", color = TextPrimary)
                }
            }
        }
    }
}
