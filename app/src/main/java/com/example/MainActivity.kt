package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.AiPlanGeneratorService
import com.example.ai.configureAppCheck
import com.example.data.local.PreferencesManager
import com.example.data.model.AUTHORIZED_OWNER_EMAIL
import com.example.data.model.UserRole
import com.example.data.model.UserSessionUi
import com.example.data.repository.GymRepository
import com.example.ui.GymPulseUiState
import com.example.ui.GymPulseViewModel
import com.example.ui.MemberRegistrationStage
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.MemberRegistrationScreen
import com.example.ui.auth.signOutWithCredentialManager
import com.example.ui.components.GymPulseMemberBottomBar
import com.example.ui.components.GymPulseOwnerBottomBar
import com.example.ui.components.GymPulseTopBar
import com.example.ui.components.MemberTab
import com.example.ui.components.OwnerTab
import com.example.ui.member.AiPlanGeneratorScreen
import com.example.ui.member.MemberCrowdScreen
import com.example.ui.member.MemberPlanScreen
import com.example.ui.owner.OwnerDashboardScreen
import com.example.ui.owner.OwnerPlansRatesScreen
import com.example.ui.owner.QrPosterDialog
import com.example.ui.owner.WorkoutAssignerScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GymPulseTheme
import com.example.ui.theme.NeonLime
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnNeonLime
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateCard
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StatusAmber
import com.example.ui.theme.StatusAmberBg
import com.example.ui.theme.StatusCrimson
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb())
        )

        val firestoreDbId = applicationContext.getString(R.string.firestore_database_id)
        val firestore = FirebaseFirestore.getInstance(firestoreDbId)
        val firebaseAuth = Firebase.auth
        val repository = GymRepository(
            firestore = firestore,
            firebaseAuth = firebaseAuth,
            preferencesManager = PreferencesManager(applicationContext),
            aiService = AiPlanGeneratorService()
        )

        val initialSession = firebaseAuth.currentUser?.toUserSessionUi()

        setContent {
            GymPulseTheme {
                GymPulseRoot(
                    repository = repository,
                    initialSession = initialSession
                )
            }
        }
    }
}

private fun FirebaseUser.toUserSessionUi(): UserSessionUi {
    val cleanEmail = email.orEmpty().trim().lowercase(Locale.ENGLISH)
    val ownerAuthorized = isEmailVerified && cleanEmail == AUTHORIZED_OWNER_EMAIL
    val display = displayName?.trim()?.takeIf { it.isNotEmpty() }
        ?: cleanEmail.substringBefore("@").replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString()
        }.ifBlank { "GymPulse Athlete" }
    return UserSessionUi(
        uid = uid,
        email = cleanEmail,
        fullName = display,
        canAccessOwner = ownerAuthorized
    )
}

@Composable
fun GymPulseRoot(
    repository: GymRepository,
    initialSession: UserSessionUi?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val session by repository.observeAuthSession()
        .collectAsStateWithLifecycle(initialValue = initialSession)

    val currentSession = session
    if (currentSession == null) {
        AuthScreen()
    } else {
        key(currentSession.uid) {
            val viewModel: GymPulseViewModel = viewModel(
                key = currentSession.uid,
                factory = GymPulseViewModel.Factory(repository, currentSession)
            )
            GymPulseSessionGate(
                session = currentSession,
                viewModel = viewModel,
                onSignOut = {
                    signOutWithCredentialManager(
                        credentialManager = credentialManager,
                        scope = scope
                    )
                }
            )
        }
    }
}

@Composable
private fun GymPulseSessionGate(
    session: UserSessionUi,
    viewModel: GymPulseViewModel,
    onSignOut: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    when (uiState.memberRegistrationStage) {
        MemberRegistrationStage.LOADING -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = NeonLime)
                    Text(
                        text = "Syncing your GymPulse profile...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        }

        MemberRegistrationStage.NEEDS_PROFILE -> {
            MemberRegistrationScreen(
                session = session,
                isSubmitting = uiState.isSubmittingRegistration,
                serverError = uiState.registrationError,
                onRegister = viewModel::registerSelfAsMember,
                onSignOut = onSignOut
            )
        }

        MemberRegistrationStage.REGISTERED -> {
            GymPulseAuthenticatedApp(
                session = session,
                uiState = uiState,
                viewModel = viewModel,
                snackbarHostState = snackbarHostState,
                onSignOut = onSignOut
            )
        }
    }
}

@Composable
private fun GymPulseAuthenticatedApp(
    session: UserSessionUi,
    uiState: GymPulseUiState,
    viewModel: GymPulseViewModel,
    snackbarHostState: SnackbarHostState,
    onSignOut: () -> Unit
) {
    var ownerTab by rememberSaveable { mutableStateOf(OwnerTab.DASHBOARD) }
    var memberTab by rememberSaveable { mutableStateOf(MemberTab.CROWD) }
    var requestedAiSubTab by rememberSaveable { mutableIntStateOf(-1) }
    var showQrPosterModal by rememberSaveable { mutableStateOf(false) }
    var showOwnerSelfEnrollDialog by rememberSaveable { mutableStateOf(false) }

    val effectiveRole = if (session.canAccessOwner) uiState.activeRole else UserRole.MEMBER

    if (effectiveRole == UserRole.OWNER && ownerTab != OwnerTab.DASHBOARD) {
        BackHandler { ownerTab = OwnerTab.DASHBOARD }
    } else if (effectiveRole == UserRole.MEMBER && memberTab != MemberTab.CROWD) {
        BackHandler { memberTab = MemberTab.CROWD }
    }

    Scaffold(
        containerColor = ObsidianBg,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                GymPulseTopBar(
                    activeRole = effectiveRole,
                    canAccessOwner = session.canAccessOwner,
                    gymName = uiState.gymStatus?.gymName ?: "IronForge Fitness Club",
                    onRoleSelected = { role -> viewModel.switchRole(role) },
                    onLogout = onSignOut
                )
                val syncErr = uiState.firestoreErrorMessage
                if (syncErr != null) {
                    Surface(
                        color = StatusAmberBg,
                        border = BorderStroke(1.dp, StatusAmber.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = "Sync warning",
                                    tint = StatusAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = syncErr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextPrimary
                                )
                            }
                            TextButton(onClick = viewModel::dismissFirestoreError) {
                                Text("Dismiss", color = StatusAmber)
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (effectiveRole == UserRole.OWNER) {
                GymPulseOwnerBottomBar(
                    currentTab = ownerTab,
                    onTabSelected = { ownerTab = it }
                )
            } else {
                GymPulseMemberBottomBar(
                    currentTab = memberTab,
                    onTabSelected = { memberTab = it }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Crossfade(
                targetState = effectiveRole,
                label = "roleCrossfade"
            ) { role ->
                when (role) {
                    UserRole.OWNER -> {
                        when (ownerTab) {
                            OwnerTab.DASHBOARD -> OwnerDashboardScreen(
                                uiState = uiState,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onFilterSelected = viewModel::updateFilter,
                                onQuickAssignPlan = viewModel::ownerQuickAssignPlan,
                                onDeskToggleFloor = viewModel::ownerDeskToggleFloor,
                                onToggleMemberAccess = viewModel::ownerToggleMemberAccess,
                                onOpenDeskMemberFromQr = viewModel::openDeskMemberFromQr,
                                onDismissDeskMemberSheet = viewModel::dismissDeskMemberSheet,
                                onCheckOutAllOnFloor = viewModel::ownerCheckOutAllOnFloor,
                                onMarkMemberReminded = viewModel::markMemberReminded,
                                onRemoveMember = viewModel::removeMember,
                                onOpenQrPoster = { showQrPosterModal = true },
                                onToast = viewModel::emitToast
                            )

                            OwnerTab.PLANS_RATES -> OwnerPlansRatesScreen(
                                uiState = uiState,
                                onUpdateGlobalRatesForAllMembers = viewModel::updateGlobalRatesForAllMembers,
                                onUpdateMemberMembership = viewModel::updateMemberMembership,
                                onRenewMemberByMonths = viewModel::renewMemberByDuration,
                                onRemoveMember = viewModel::removeMember
                            )

                            OwnerTab.ASSIGN_WORKOUT -> WorkoutAssignerScreen(
                                uiState = uiState,
                                onSelectMemberForPreview = viewModel::selectActiveMember,
                                onAssignWorkout = { memberUid, dayIdx, dayTitle, name, sets, reps ->
                                    viewModel.saveWorkoutExercise(
                                        exerciseId = null,
                                        dayIndex = dayIdx,
                                        dayTitle = dayTitle,
                                        exerciseName = name,
                                        sets = sets,
                                        reps = reps,
                                        targetMemberUid = memberUid
                                    )
                                },
                                onDeleteExercise = { memberUid, exId ->
                                    viewModel.deleteWorkoutExercise(
                                        exerciseId = exId,
                                        targetMemberUid = memberUid
                                    )
                                }
                            )
                        }
                    }

                    UserRole.MEMBER -> {
                        when (memberTab) {
                            MemberTab.CROWD -> MemberCrowdScreen(
                                uiState = uiState,
                                canSwitchMembers = session.canAccessOwner,
                                onScanFloorQr = viewModel::verifyAndToggleFloorFromQr,
                                onCheckOutDirect = viewModel::checkOutActiveMemberDirect,
                                onSelectActiveMember = viewModel::selectActiveMember,
                                onEnrollOwnerSelf = { showOwnerSelfEnrollDialog = true },
                                onNavigateToPlan = { memberTab = MemberTab.MY_PLAN },
                                onNavigateToAiCoach = { prompt ->
                                    requestedAiSubTab = 0
                                    memberTab = MemberTab.AI_COACH
                                    if (!prompt.isNullOrBlank()) {
                                        viewModel.sendAiCoachMessage(prompt)
                                    }
                                }
                            )

                            MemberTab.MY_PLAN -> MemberPlanScreen(
                                uiState = uiState,
                                onSelectWorkoutDay = viewModel::selectWorkoutDay,
                                onToggleSet = viewModel::toggleSet,
                                onSaveExercise = { id, dayIdx, dayTitle, name, sets, reps, doneSets ->
                                    viewModel.saveWorkoutExercise(
                                        exerciseId = id,
                                        dayIndex = dayIdx,
                                        dayTitle = dayTitle,
                                        exerciseName = name,
                                        sets = sets,
                                        reps = reps,
                                        existingCompletedSets = doneSets
                                    )
                                },
                                onDeleteExercise = { exId ->
                                    viewModel.deleteWorkoutExercise(exId)
                                },
                                onSaveMeal = viewModel::saveDietMeal,
                                onDeleteMeal = viewModel::deleteDietMeal,
                                onOpenAiGenerator = { prompt ->
                                    if (!prompt.isNullOrBlank()) {
                                        requestedAiSubTab = 0
                                        memberTab = MemberTab.AI_COACH
                                        viewModel.sendAiCoachMessage(prompt)
                                    } else {
                                        requestedAiSubTab = 1
                                        memberTab = MemberTab.AI_COACH
                                    }
                                }
                            )

                            MemberTab.AI_COACH -> AiPlanGeneratorScreen(
                                uiState = uiState,
                                initialSubTabIndex = requestedAiSubTab,
                                onSubTabHandled = { requestedAiSubTab = -1 },
                                onSendCoachMessage = viewModel::sendAiCoachMessage,
                                onClearCoachChat = viewModel::clearCoachChat,
                                onGenerate = viewModel::generateAiPlan,
                                onSavePlan = {
                                    viewModel.saveGeneratedPlanToActiveMember()
                                    memberTab = MemberTab.MY_PLAN
                                },
                                onClearPreview = viewModel::clearAiPreview
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQrPosterModal && effectiveRole == UserRole.OWNER) {
        val status = uiState.gymStatus
        QrPosterDialog(
            gymName = status?.gymName ?: "IronForge Fitness Club",
            gymBranch = status?.gymBranch ?: "Indiranagar, Bengaluru",
            qrPayload = status?.qrPayload ?: "GYMPULSE://CHECKIN/IRONFORGE-BLR-01",
            onDismiss = { showQrPosterModal = false },
            onFeedback = { msg -> viewModel.emitToast(msg) }
        )
    }

    if (showOwnerSelfEnrollDialog && session.canAccessOwner) {
        OwnerSelfEnrollDialog(
            defaultName = session.fullName,
            onDismiss = { showOwnerSelfEnrollDialog = false },
            onConfirm = { fullName, phoneDigits ->
                showOwnerSelfEnrollDialog = false
                viewModel.registerSelfAsMember(fullName, phoneDigits)
            }
        )
    }
}

@Composable
private fun OwnerSelfEnrollDialog(
    defaultName: String,
    onDismiss: () -> Unit,
    onConfirm: (fullName: String, phoneDigits: String) -> Unit
) {
    var nameText by remember { mutableStateOf(defaultName) }
    var phoneText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateCard,
        title = {
            Text(
                text = "Enroll Your Account as Member",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Adds your real Google UID to the member roster so you can test floor check-ins and personal workout/meal planners.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = nameText,
                    onValueChange = {
                        nameText = it
                        errorMsg = null
                    },
                    label = { Text("Display Name") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = ElectricCyan) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SlateElevated,
                        unfocusedContainerColor = SlateElevated,
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phoneText,
                    onValueChange = { input ->
                        phoneText = input.filter { it.isDigit() }.take(10)
                        errorMsg = null
                    },
                    label = { Text("Mobile Number (+91)") },
                    placeholder = { Text("10-digit WhatsApp number", color = TextMuted) },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null, tint = ElectricCyan) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = SlateElevated,
                        unfocusedContainerColor = SlateElevated,
                        focusedBorderColor = ElectricCyan,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusCrimson
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = nameText.trim()
                    val cleanDigits = phoneText.filter { it.isDigit() }
                    when {
                        cleanName.length < 2 -> errorMsg = "Enter a valid name."
                        cleanDigits.length < 10 -> errorMsg = "Enter a valid 10-digit phone number."
                        else -> onConfirm(cleanName, cleanDigits)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonLime,
                    contentColor = OnNeonLime
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Enroll Now", fontWeight = FontWeight.Bold)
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
