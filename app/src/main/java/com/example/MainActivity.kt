package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.AiPlanGeneratorService
import com.example.ai.configureAppCheck
import com.example.data.local.GymDatabase
import com.example.data.local.PreferencesManager
import com.example.data.model.UserRole
import com.example.data.model.UserSessionUi
import com.example.data.repository.GymRepository
import com.example.ui.GymPulseUiState
import com.example.ui.GymPulseViewModel
import com.example.ui.auth.AuthScreen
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
import com.example.ui.theme.GymPulseTheme
import com.example.ui.theme.ObsidianBg

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(ObsidianBg.toArgb())
        )

        val database = GymDatabase.getInstance(applicationContext)
        val repository = GymRepository(
            gymDao = database.gymDao(),
            preferencesManager = PreferencesManager(applicationContext),
            aiService = AiPlanGeneratorService()
        )

        setContent {
            GymPulseTheme {
                val vm: GymPulseViewModel = viewModel(
                    factory = GymPulseViewModel.Factory(repository)
                )
                GymPulseRoot(viewModel = vm)
            }
        }
    }
}

@Composable
fun GymPulseRoot(viewModel: GymPulseViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val session = uiState.currentSession
    if (session == null) {
        Scaffold(
            containerColor = ObsidianBg,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            AuthScreen(
                authFormState = uiState.authFormState,
                onLogin = viewModel::login,
                onSignUpOwner = viewModel::signUpOwner,
                onSignUpMember = viewModel::signUpMember,
                onClearError = viewModel::clearAuthError,
                modifier = Modifier.padding(innerPadding)
            )
        }
    } else {
        key(session.userId) {
            GymPulseAuthenticatedApp(
                session = session,
                uiState = uiState,
                viewModel = viewModel,
                snackbarHostState = snackbarHostState
            )
        }
    }
}

@Composable
private fun GymPulseAuthenticatedApp(
    session: UserSessionUi,
    uiState: GymPulseUiState,
    viewModel: GymPulseViewModel,
    snackbarHostState: SnackbarHostState
) {
    var ownerTab by rememberSaveable { mutableStateOf(OwnerTab.DASHBOARD) }
    var memberTab by rememberSaveable { mutableStateOf(MemberTab.CROWD) }
    var showQrPosterModal by rememberSaveable { mutableStateOf(false) }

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
            GymPulseTopBar(
                activeRole = effectiveRole,
                canAccessOwner = session.canAccessOwner,
                gymName = uiState.gymStatus?.gymName ?: "IronForge Fitness Club",
                onRoleSelected = { role -> viewModel.switchRole(role) },
                onLogout = viewModel::logout
            )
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
                                onRenewMember = viewModel::renewMemberOneMonth,
                                onOpenQrPoster = { showQrPosterModal = true },
                                onToast = viewModel::emitToast
                            )

                            OwnerTab.PLANS_RATES -> OwnerPlansRatesScreen(
                                uiState = uiState,
                                onUpdateGlobalRatesForAllMembers = viewModel::updateGlobalRatesForAllMembers,
                                onUpdateMemberMembership = viewModel::updateMemberMembership,
                                onRenewMemberByMonths = viewModel::renewMemberByDuration
                            )

                            OwnerTab.ASSIGN_WORKOUT -> WorkoutAssignerScreen(
                                uiState = uiState,
                                onSelectMemberForPreview = viewModel::selectActiveMember,
                                onAssignWorkout = viewModel::assignWorkout,
                                onDeleteExercise = viewModel::deleteExercise
                            )
                        }
                    }

                    UserRole.MEMBER -> {
                        when (memberTab) {
                            MemberTab.CROWD -> MemberCrowdScreen(
                                uiState = uiState,
                                canSwitchDemoMembers = session.canAccessOwner,
                                onSimulateCheckIn = viewModel::simulateQrCheckIn,
                                onSelectActiveMember = viewModel::selectActiveMember,
                                onNavigateToPlan = { memberTab = MemberTab.MY_PLAN },
                                onNavigateToAiCoach = { memberTab = MemberTab.AI_COACH }
                            )

                            MemberTab.MY_PLAN -> MemberPlanScreen(
                                uiState = uiState,
                                onSelectWorkoutDay = viewModel::selectWorkoutDay,
                                onToggleSet = viewModel::toggleSet,
                                onOpenAiGenerator = { memberTab = MemberTab.AI_COACH }
                            )

                            MemberTab.AI_COACH -> AiPlanGeneratorScreen(
                                aiState = uiState.aiGenerationState,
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
}
