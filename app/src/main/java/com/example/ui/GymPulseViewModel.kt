package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AiPlanRequest
import com.example.data.model.AuthPortal
import com.example.data.model.DietPlanUi
import com.example.data.model.GeneratedFitnessPlan
import com.example.data.model.GymMemberUi
import com.example.data.model.GymStatusUi
import com.example.data.model.MemberFilter
import com.example.data.model.MembershipPlanRateUi
import com.example.data.model.MembershipStatus
import com.example.data.model.UserRole
import com.example.data.model.UserSessionUi
import com.example.data.model.WorkoutExerciseUi
import com.example.data.repository.GymRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "GymPulseViewModel"

sealed interface AiGenerationUiState {
    data object Idle : AiGenerationUiState
    data class Loading(val streamedChars: Int = 0) : AiGenerationUiState
    data class Preview(val plan: GeneratedFitnessPlan) : AiGenerationUiState
    data class Error(val message: String) : AiGenerationUiState
}

data class OwnerDashboardStats(
    val totalActiveMembers: Int = 0,
    val todayCheckIns: Int = 0,
    val expiringSoonCount: Int = 0,
    val expiredCount: Int = 0,
    val pendingAccessCount: Int = 0
)

data class AuthFormState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val ownerAccountExists: Boolean = false
)

data class GymPulseUiState(
    val currentSession: UserSessionUi? = null,
    val authFormState: AuthFormState = AuthFormState(),
    val activeRole: UserRole = UserRole.MEMBER,
    val gymStatus: GymStatusUi? = null,
    val membershipRates: List<MembershipPlanRateUi> = emptyList(),
    val allMembers: List<GymMemberUi> = emptyList(),
    val filteredMembers: List<GymMemberUi> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: MemberFilter = MemberFilter.ALL,
    val ownerStats: OwnerDashboardStats = OwnerDashboardStats(),
    val activeMember: GymMemberUi? = null,
    val activeMemberExercises: List<WorkoutExerciseUi> = emptyList(),
    val selectedWorkoutDay: Int = 1,
    val activeMemberDietPlan: DietPlanUi? = null,
    val aiGenerationState: AiGenerationUiState = AiGenerationUiState.Idle,
    val isSeeded: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class GymPulseViewModel(
    private val repository: GymRepository
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(MemberFilter.ALL)
    private val selectedWorkoutDay = MutableStateFlow(1)
    private val aiGenerationState = MutableStateFlow<AiGenerationUiState>(AiGenerationUiState.Idle)
    private val isSeeded = MutableStateFlow(false)
    private val authLoading = MutableStateFlow(false)
    private val authError = MutableStateFlow<String?>(null)

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents = _toastEvents.asSharedFlow()

    private val effectiveMemberId = combine(
        repository.observeCurrentSession(),
        repository.activeMemberIdFlow
    ) { session, storedMemberId ->
        when {
            session == null -> 0L
            session.canAccessOwner -> storedMemberId
            else -> session.linkedMemberId
        }
    }

    private val activeExercisesFlow = effectiveMemberId.flatMapLatest { memberId ->
        repository.observeExercisesForMember(memberId)
    }

    private val activeDietPlanFlow = effectiveMemberId.flatMapLatest { memberId ->
        repository.observeDietPlanForMember(memberId)
    }

    private val authStateFlow = combine(
        repository.observeCurrentSession(),
        authLoading,
        authError,
        repository.observeOwnerAccountExists()
    ) { session, loading, error, ownerExists ->
        session to AuthFormState(
            isLoading = loading,
            errorMessage = error,
            ownerAccountExists = ownerExists
        )
    }

    private val gymRatesAndMembersFlow = combine(
        repository.observeMembershipRates(),
        repository.observeMembers()
    ) { rates, members -> rates to members }

    val uiState: StateFlow<GymPulseUiState> = combine(
        authStateFlow,
        repository.activeRoleFlow,
        repository.observeGymStatus(),
        gymRatesAndMembersFlow,
        effectiveMemberId,
        searchQuery,
        selectedFilter,
        activeExercisesFlow,
        selectedWorkoutDay,
        activeDietPlanFlow,
        aiGenerationState,
        isSeeded
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val authPair = values[0] as Pair<UserSessionUi?, AuthFormState>
        val session = authPair.first
        val authFormState = authPair.second
        val storedRole = values[1] as UserRole
        val gymStatus = values[2] as GymStatusUi
        @Suppress("UNCHECKED_CAST")
        val ratesAndMembers = values[3] as Pair<List<MembershipPlanRateUi>, List<GymMemberUi>>
        val membershipRates = ratesAndMembers.first
        val allMembers = ratesAndMembers.second
        val memberId = values[4] as Long
        val query = values[5] as String
        val filter = values[6] as MemberFilter
        @Suppress("UNCHECKED_CAST")
        val exercises = values[7] as List<WorkoutExerciseUi>
        val day = values[8] as Int
        val dietPlan = values[9] as DietPlanUi?
        val aiState = values[10] as AiGenerationUiState
        val seeded = values[11] as Boolean

        // Only the authorized Owner can enter OWNER mode or see everyone's membership plans/days.
        val isOwner = session?.canAccessOwner == true
        val effectiveRole = if (isOwner) storedRole else UserRole.MEMBER

        val activeMember = when {
            session == null -> null
            isOwner -> allMembers.firstOrNull { it.id == memberId } ?: allMembers.firstOrNull()
            else -> allMembers.firstOrNull { it.id == session.linkedMemberId }
        }

        val visibleMembers = if (isOwner) allMembers else emptyList()

        val filtered = if (!isOwner) {
            emptyList()
        } else {
            allMembers.filter { member ->
                val matchesQuery = query.isBlank() ||
                    member.name.contains(query, ignoreCase = true) ||
                    member.phone.replace(" ", "").contains(query.replace(" ", ""))
                val matchesFilter = when (filter) {
                    MemberFilter.ALL -> true
                    MemberFilter.ACTIVE -> member.status == MembershipStatus.ACTIVE
                    MemberFilter.EXPIRING -> member.status == MembershipStatus.EXPIRING_SOON
                    MemberFilter.EXPIRED -> member.status == MembershipStatus.EXPIRED
                    MemberFilter.PENDING -> member.status == MembershipStatus.NO_PLAN || member.status == MembershipStatus.PAUSED
                }
                matchesQuery && matchesFilter
            }
        }

        val stats = if (!isOwner) {
            OwnerDashboardStats()
        } else {
            val activeCount = allMembers.count {
                it.status == MembershipStatus.ACTIVE || it.status == MembershipStatus.EXPIRING_SOON
            }
            val expiringSoonCount = allMembers.count { it.status == MembershipStatus.EXPIRING_SOON }
            val expiredCount = allMembers.count { it.status == MembershipStatus.EXPIRED }
            val pendingAccessCount = allMembers.count {
                it.status == MembershipStatus.NO_PLAN || it.status == MembershipStatus.PAUSED
            }
            OwnerDashboardStats(
                totalActiveMembers = activeCount,
                todayCheckIns = gymStatus.todayCheckIns,
                expiringSoonCount = expiringSoonCount,
                expiredCount = expiredCount,
                pendingAccessCount = pendingAccessCount
            )
        }

        val availableDays = exercises.map { it.dayIndex }.distinct().sorted()
        val resolvedDay = if (availableDays.isNotEmpty() && day !in availableDays) {
            availableDays.first()
        } else {
            day
        }

        GymPulseUiState(
            currentSession = session,
            authFormState = authFormState,
            activeRole = effectiveRole,
            gymStatus = gymStatus,
            membershipRates = membershipRates,
            allMembers = visibleMembers,
            filteredMembers = filtered,
            searchQuery = query,
            selectedFilter = filter,
            ownerStats = stats,
            activeMember = activeMember,
            activeMemberExercises = exercises,
            selectedWorkoutDay = resolvedDay,
            activeMemberDietPlan = dietPlan,
            aiGenerationState = aiState,
            isSeeded = seeded
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GymPulseUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            isSeeded.value = true
        }
    }

    fun clearAuthError() {
        authError.value = null
    }

    fun login(portal: AuthPortal, email: String, password: String) {
        viewModelScope.launch {
            authLoading.value = true
            authError.value = null
            repository.login(portal, email, password)
                .onSuccess { session ->
                    val modeText = if (session.canAccessOwner) {
                        "Welcome ${session.fullName} (Owner & Member access unlocked)"
                    } else {
                        "Welcome ${session.fullName} (Member view)"
                    }
                    _toastEvents.tryEmit(modeText)
                }
                .onFailure { err ->
                    authError.value = err.message ?: "Login failed."
                }
            authLoading.value = false
        }
    }

    fun signUpOwner(fullName: String, email: String, password: String) {
        viewModelScope.launch {
            authLoading.value = true
            authError.value = null
            repository.signUpOwner(fullName, email, password)
                .onSuccess { session ->
                    _toastEvents.tryEmit("Owner Console unlocked for ${session.email}")
                }
                .onFailure { err ->
                    authError.value = err.message ?: "Owner registration failed."
                }
            authLoading.value = false
        }
    }

    fun signUpMember(
        fullName: String,
        phone: String,
        email: String,
        password: String
    ) {
        viewModelScope.launch {
            authLoading.value = true
            authError.value = null
            repository.signUpMember(fullName, phone, email, password)
                .onSuccess { session ->
                    val msg = if (session.canAccessOwner) {
                        "Welcome ${session.fullName} (Owner & Member access unlocked)"
                    } else {
                        "Account created! Ask the Gym Owner to assign your membership plan."
                    }
                    _toastEvents.tryEmit(msg)
                }
                .onFailure { err ->
                    authError.value = err.message ?: "Member sign up failed."
                }
            authLoading.value = false
        }
    }

    fun logout() {
        viewModelScope.launch {
            authError.value = null
            aiGenerationState.value = AiGenerationUiState.Idle
            repository.logout()
        }
    }

    fun switchRole(role: UserRole) {
        val canAccessOwner = uiState.value.currentSession?.canAccessOwner == true
        if (!canAccessOwner && role == UserRole.OWNER) {
            return
        }
        viewModelScope.launch {
            repository.setActiveRole(role)
        }
    }

    fun selectActiveMember(memberId: Long) {
        if (!isOwnerSession()) return
        viewModelScope.launch {
            repository.setActiveMemberId(memberId)
            val memberName = uiState.value.allMembers.firstOrNull { it.id == memberId }?.name
            if (memberName != null) {
                _toastEvents.tryEmit("Switched member companion to $memberName")
            }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun updateFilter(filter: MemberFilter) {
        selectedFilter.value = filter
    }

    private fun isOwnerSession(): Boolean {
        return uiState.value.currentSession?.canAccessOwner == true
    }

    fun renewMemberOneMonth(memberId: Long) {
        if (!isOwnerSession()) {
            _toastEvents.tryEmit("Only the Gym Owner can renew memberships.")
            return
        }
        viewModelScope.launch {
            repository.renewMemberOneMonth(memberId)
            val name = uiState.value.allMembers.firstOrNull { it.id == memberId }?.name ?: "Member"
            _toastEvents.tryEmit("Renewed $name's membership by +1 Month")
        }
    }

    fun renewMemberByDuration(memberId: Long, months: Int) {
        if (!isOwnerSession()) {
            _toastEvents.tryEmit("Only the Gym Owner can renew memberships.")
            return
        }
        viewModelScope.launch {
            repository.renewMemberByDuration(memberId, months)
            val name = uiState.value.allMembers.firstOrNull { it.id == memberId }?.name ?: "Member"
            _toastEvents.tryEmit("Renewed $name's membership by +${months}M")
        }
    }

    fun updateGlobalRatesForAllMembers(rate1M: Int, rate3M: Int, rate6M: Int) {
        if (!isOwnerSession()) {
            _toastEvents.tryEmit("Only the Gym Owner can set membership rates.")
            return
        }
        viewModelScope.launch {
            repository.updateGlobalRatesForAllMembers(rate1M, rate3M, rate6M)
            _toastEvents.tryEmit("Updated 1M/3M/6M rates for all members")
        }
    }

    fun updateMemberMembership(
        memberId: Long,
        planType: String,
        customRateInr: Int?,
        startEpochDay: Long,
        expiryEpochDay: Long,
        hasMembershipAccess: Boolean
    ) {
        if (!isOwnerSession()) {
            _toastEvents.tryEmit("Only the Gym Owner can assign plans, dates, or access.")
            return
        }
        viewModelScope.launch {
            repository.updateMemberMembership(
                memberId = memberId,
                planType = planType,
                customRateInr = customRateInr,
                startEpochDay = startEpochDay,
                expiryEpochDay = expiryEpochDay,
                hasMembershipAccess = hasMembershipAccess
            )
            val name = uiState.value.allMembers.firstOrNull { it.id == memberId }?.name ?: "Member"
            val summary = if (planType == "NONE") {
                "Removed membership plan for $name"
            } else if (!hasMembershipAccess) {
                "Updated $name ($planType • Access Paused)"
            } else {
                "Assigned $planType plan & access to $name"
            }
            _toastEvents.tryEmit(summary)
        }
    }

    fun assignWorkout(
        memberId: Long,
        dayIndex: Int,
        dayTitle: String,
        exerciseName: String,
        sets: Int,
        reps: String
    ) {
        if (!isOwnerSession()) return
        viewModelScope.launch {
            repository.assignWorkoutToMember(
                memberId = memberId,
                dayIndex = dayIndex,
                dayTitle = dayTitle,
                exerciseName = exerciseName,
                sets = sets,
                reps = reps
            )
            val memberName = uiState.value.allMembers.firstOrNull { it.id == memberId }?.name ?: "Member"
            _toastEvents.tryEmit("Assigned $exerciseName ($sets × $reps) to $memberName")
        }
    }

    fun simulateQrCheckIn() {
        val memberId = uiState.value.activeMember?.id ?: return
        viewModelScope.launch {
            repository.simulateMemberCheckIn(memberId)
                .onSuccess {
                    _toastEvents.tryEmit("QR Check-In recorded! Live crowd updated.")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(
                        err.message ?: "Active owner-approved membership required to check in."
                    )
                }
        }
    }

    fun selectWorkoutDay(dayIndex: Int) {
        selectedWorkoutDay.value = dayIndex
    }

    fun toggleSet(exercise: WorkoutExerciseUi, setIndex: Int) {
        viewModelScope.launch {
            repository.toggleExerciseSet(exercise, setIndex)
        }
    }

    fun deleteExercise(exerciseId: Long) {
        if (!isOwnerSession()) return
        viewModelScope.launch {
            repository.deleteExercise(exerciseId)
        }
    }

    fun generateAiPlan(request: AiPlanRequest) {
        viewModelScope.launch {
            aiGenerationState.value = AiGenerationUiState.Loading(0)
            try {
                val plan = repository.generateAiFitnessPlan(request) { chars ->
                    aiGenerationState.value = AiGenerationUiState.Loading(chars)
                }
                aiGenerationState.value = AiGenerationUiState.Preview(plan)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI plan generation timed out", e)
                aiGenerationState.value = AiGenerationUiState.Error(
                    "Gemini timed out while building your plan. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI plan generation failed", e)
                aiGenerationState.value = AiGenerationUiState.Error(
                    e.localizedMessage ?: "Failed to generate workout & diet plan."
                )
            }
        }
    }

    fun saveGeneratedPlanToActiveMember() {
        val currentPreview = aiGenerationState.value as? AiGenerationUiState.Preview ?: return
        val memberId = uiState.value.activeMember?.id ?: return
        viewModelScope.launch {
            repository.saveGeneratedPlanToMember(memberId, currentPreview.plan)
            selectedWorkoutDay.value = 1
            aiGenerationState.value = AiGenerationUiState.Idle
            _toastEvents.tryEmit("Saved AI 5-day split & Indian diet to your active plan!")
        }
    }

    fun clearAiPreview() {
        aiGenerationState.value = AiGenerationUiState.Idle
    }

    fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    class Factory(
        private val repository: GymRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(GymPulseViewModel::class.java)) {
                return GymPulseViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
