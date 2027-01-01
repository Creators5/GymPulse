package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.AiCoachMessage
import com.example.data.model.AiPlanRequest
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
import com.example.util.QrScannerHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "GymPulseViewModel"

sealed interface AiGenerationUiState {
    data object Idle : AiGenerationUiState
    data class Loading(val streamedChars: Int = 0) : AiGenerationUiState
    data class Preview(val plan: GeneratedFitnessPlan) : AiGenerationUiState
    data class Error(val message: String) : AiGenerationUiState
}

enum class MemberRegistrationStage {
    LOADING,
    NEEDS_PROFILE,
    REGISTERED
}

data class AiCoachUiState(
    val messages: List<AiCoachMessage> = emptyList(),
    val isStreaming: Boolean = false,
    val streamingReply: String = "",
    val errorMessage: String? = null
)

data class OwnerDashboardStats(
    val totalActiveMembers: Int = 0,
    val todayCheckIns: Int = 0,
    val expiringSoonCount: Int = 0,
    val expiredCount: Int = 0,
    val pendingAccessCount: Int = 0,
    val currentlyOnFloorCount: Int = 0
)

data class GymPulseUiState(
    val currentSession: UserSessionUi,
    val activeRole: UserRole = UserRole.MEMBER,
    val memberRegistrationStage: MemberRegistrationStage = MemberRegistrationStage.LOADING,
    val isSubmittingRegistration: Boolean = false,
    val registrationError: String? = null,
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
    val aiCoachState: AiCoachUiState = AiCoachUiState(),
    val deskScannedMemberUid: String? = null,
    val remindedMemberUidsToday: Set<String> = emptySet(),
    val todayEpochDay: Long = 0L,
    val firestoreErrorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class GymPulseViewModel(
    private val repository: GymRepository,
    private val session: UserSessionUi
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(MemberFilter.ALL)
    private val selectedWorkoutDay = MutableStateFlow(1)
    private val aiGenerationState = MutableStateFlow<AiGenerationUiState>(AiGenerationUiState.Idle)
    private val aiCoachMessages = MutableStateFlow<List<AiCoachMessage>>(emptyList())
    private val isCoachStreaming = MutableStateFlow(false)
    private val coachStreamingReply = MutableStateFlow("")
    private val coachErrorMessage = MutableStateFlow<String?>(null)
    private val isSubmittingRegistration = MutableStateFlow(false)
    private val registrationError = MutableStateFlow<String?>(null)
    private val deskScannedMemberUid = MutableStateFlow<String?>(null)
    private val remindedMemberUidsToday = MutableStateFlow<Set<String>>(emptySet())
    private val firestoreErrorMessage = MutableStateFlow<String?>(null)

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private val safeGymStatusFlow = repository.observeGymStatus()
        .catch { e ->
            if (e is CancellationException) throw e
            Log.e(TAG, "Gym status listener error", e)
            firestoreErrorMessage.value = "Sync warning: ${e.localizedMessage ?: "Unable to read gym status"}"
        }

    private val safeRatesFlow = repository.observeMembershipRates()
        .catch { e ->
            if (e is CancellationException) throw e
            Log.e(TAG, "Rates listener error", e)
        }

    private val safeOwnerMembersFlow = if (session.canAccessOwner) {
        repository.observeAllMembersForOwner()
            .catch { e ->
                if (e is CancellationException) throw e
                Log.e(TAG, "Owner members listener error", e)
                firestoreErrorMessage.value = "Could not load member list: ${e.localizedMessage ?: "Permission denied"}"
                emit(emptyList())
            }
    } else {
        flowOf(emptyList())
    }

    private val safeSelfMemberStateFlow = repository.observeSingleMemberLoadState(session.uid)
        .catch { e ->
            if (e is CancellationException) throw e
            Log.e(TAG, "Self member listener error", e)
            firestoreErrorMessage.value = "Could not load your profile: ${e.localizedMessage ?: "Network error"}"
            emit(GymRepository.MemberProfileLoadState.NotRegistered)
        }

    private val targetMemberUidFlow = combine(
        safeOwnerMembersFlow,
        repository.selectedTargetMemberUidFlow,
        safeSelfMemberStateFlow
    ) { ownerMembers, storedTargetUid, selfState ->
        if (session.canAccessOwner) {
            when {
                storedTargetUid.isNotBlank() && ownerMembers.any { it.uid == storedTargetUid } -> storedTargetUid
                ownerMembers.isNotEmpty() -> ownerMembers.first().uid
                selfState is GymRepository.MemberProfileLoadState.Registered -> session.uid
                else -> ""
            }
        } else {
            session.uid
        }
    }

    private val activeExercisesFlow = targetMemberUidFlow.flatMapLatest { memberUid ->
        if (memberUid.isBlank()) {
            flowOf(emptyList())
        } else {
            repository.observeExercisesForMember(memberUid)
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.e(TAG, "Exercises listener error for $memberUid", e)
                    emit(emptyList())
                }
        }
    }

    private val activeDietPlanFlow = targetMemberUidFlow.flatMapLatest { memberUid ->
        if (memberUid.isBlank()) {
            flowOf(null)
        } else {
            repository.observeDietPlanForMember(memberUid)
                .catch { e ->
                    if (e is CancellationException) throw e
                    Log.e(TAG, "Diet plan listener error for $memberUid", e)
                    emit(null)
                }
        }
    }

    private val aiCoachStateFlow = combine(
        aiCoachMessages,
        isCoachStreaming,
        coachStreamingReply,
        coachErrorMessage
    ) { messages, streaming, reply, err ->
        AiCoachUiState(
            messages = messages,
            isStreaming = streaming,
            streamingReply = reply,
            errorMessage = err
        )
    }

    private val registrationUiFlow = combine(
        safeSelfMemberStateFlow,
        isSubmittingRegistration,
        registrationError
    ) { selfState, submitting, err ->
        Triple(selfState, submitting, err)
    }

    private val deskUiFlow = combine(
        deskScannedMemberUid,
        remindedMemberUidsToday,
        firestoreErrorMessage
    ) { scannedUid, remindedSet, syncErr ->
        Triple(scannedUid, remindedSet, syncErr)
    }

    private val ownerSyncDataFlow = combine(
        safeGymStatusFlow,
        safeRatesFlow,
        safeOwnerMembersFlow,
        registrationUiFlow
    ) { gymStatus, rates, ownerMembers, regTriple ->
        listOf(gymStatus, rates, ownerMembers, regTriple)
    }

    val uiState: StateFlow<GymPulseUiState> = combine(
        ownerSyncDataFlow,
        repository.activeRoleFlow,
        searchQuery,
        selectedFilter,
        activeExercisesFlow,
        selectedWorkoutDay,
        activeDietPlanFlow,
        aiGenerationState,
        aiCoachStateFlow,
        targetMemberUidFlow,
        deskUiFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val bundle = values[0] as List<Any?>
        val gymStatus = bundle[0] as GymStatusUi
        @Suppress("UNCHECKED_CAST")
        val rates = bundle[1] as List<MembershipPlanRateUi>
        @Suppress("UNCHECKED_CAST")
        val ownerMembers = bundle[2] as List<GymMemberUi>
        @Suppress("UNCHECKED_CAST")
        val regTriple = bundle[3] as Triple<GymRepository.MemberProfileLoadState, Boolean, String?>

        val storedRole = values[1] as UserRole
        val query = values[2] as String
        val filter = values[3] as MemberFilter
        @Suppress("UNCHECKED_CAST")
        val exercises = values[4] as List<WorkoutExerciseUi>
        val day = values[5] as Int
        val dietPlan = values[6] as DietPlanUi?
        val aiGenState = values[7] as AiGenerationUiState
        val coachState = values[8] as AiCoachUiState
        val targetUid = values[9] as String
        @Suppress("UNCHECKED_CAST")
        val deskTriple = values[10] as Triple<String?, Set<String>, String?>
        val scannedUid = deskTriple.first
        val remindedUids = deskTriple.second
        val syncError = deskTriple.third

        val isOwner = session.canAccessOwner
        val effectiveRole = if (isOwner) storedRole else UserRole.MEMBER

        val selfState = regTriple.first
        val regStage = when {
            isOwner -> MemberRegistrationStage.REGISTERED
            selfState is GymRepository.MemberProfileLoadState.Loading -> MemberRegistrationStage.LOADING
            selfState is GymRepository.MemberProfileLoadState.NotRegistered -> MemberRegistrationStage.NEEDS_PROFILE
            else -> MemberRegistrationStage.REGISTERED
        }
        val selfMember = (selfState as? GymRepository.MemberProfileLoadState.Registered)?.member

        val activeMember = if (isOwner) {
            ownerMembers.firstOrNull { it.uid == targetUid } ?: selfMember
        } else {
            selfMember
        }

        val visibleMembers = if (isOwner) ownerMembers else emptyList()
        val filtered = if (!isOwner) {
            emptyList()
        } else {
            ownerMembers.filter { member ->
                val matchesQuery = query.isBlank() ||
                    member.name.contains(query, ignoreCase = true) ||
                    member.email.contains(query, ignoreCase = true) ||
                    member.realMemberCode.contains(query, ignoreCase = true) ||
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

        val todayEpoch = repository.currentEpochDay()
        val stats = if (!isOwner) {
            OwnerDashboardStats()
        } else {
            val activeCount = ownerMembers.count {
                it.status == MembershipStatus.ACTIVE || it.status == MembershipStatus.EXPIRING_SOON
            }
            val expiringSoonCount = ownerMembers.count { it.status == MembershipStatus.EXPIRING_SOON }
            val expiredCount = ownerMembers.count { it.status == MembershipStatus.EXPIRED }
            val pendingAccessCount = ownerMembers.count {
                it.status == MembershipStatus.NO_PLAN || it.status == MembershipStatus.PAUSED
            }
            val realOnFloorCount = ownerMembers.count { it.isCheckedInForDay(todayEpoch) }
            val realTodayScans = ownerMembers.sumOf { it.checkInCountToday }
            OwnerDashboardStats(
                totalActiveMembers = activeCount,
                todayCheckIns = maxOf(realTodayScans, gymStatus.todayCheckIns),
                expiringSoonCount = expiringSoonCount,
                expiredCount = expiredCount,
                pendingAccessCount = pendingAccessCount,
                currentlyOnFloorCount = realOnFloorCount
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
            activeRole = effectiveRole,
            memberRegistrationStage = regStage,
            isSubmittingRegistration = regTriple.second,
            registrationError = regTriple.third,
            gymStatus = gymStatus,
            membershipRates = rates,
            allMembers = visibleMembers,
            filteredMembers = filtered,
            searchQuery = query,
            selectedFilter = filter,
            ownerStats = stats,
            activeMember = activeMember,
            activeMemberExercises = exercises,
            selectedWorkoutDay = resolvedDay,
            activeMemberDietPlan = dietPlan,
            aiGenerationState = aiGenState,
            aiCoachState = coachState,
            deskScannedMemberUid = if (isOwner) scannedUid else null,
            remindedMemberUidsToday = if (isOwner) remindedUids else emptySet(),
            todayEpochDay = todayEpoch,
            firestoreErrorMessage = syncError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GymPulseUiState(
            currentSession = session,
            activeRole = if (session.canAccessOwner) UserRole.OWNER else UserRole.MEMBER,
            memberRegistrationStage = if (session.canAccessOwner) {
                MemberRegistrationStage.REGISTERED
            } else {
                MemberRegistrationStage.LOADING
            },
            todayEpochDay = repository.currentEpochDay()
        )
    )

    init {
        if (session.canAccessOwner) {
            viewModelScope.launch {
                repository.ensureOwnerGymConfigInitialized()
            }
            viewModelScope.launch {
                safeOwnerMembersFlow.collectLatest { realMembers ->
                    repository.syncGymActivityFromRealMembers(realMembers)
                }
            }
        }
    }

    fun registerSelfAsMember(fullName: String, phoneDigits: String) {
        viewModelScope.launch {
            isSubmittingRegistration.value = true
            registrationError.value = null
            repository.registerMemberProfile(
                uid = session.uid,
                email = session.email,
                fullName = fullName,
                phoneDigits = phoneDigits
            ).onSuccess {
                _toastEvents.tryEmit(
                    if (session.canAccessOwner) {
                        "Your member pass is ready!"
                    } else {
                        "Profile saved! Ask the Gym Owner to assign your membership plan."
                    }
                )
            }.onFailure { err ->
                registrationError.value = err.message ?: "Could not complete registration."
            }
            isSubmittingRegistration.value = false
        }
    }

    fun switchRole(role: UserRole) {
        if (!session.canAccessOwner && role == UserRole.OWNER) return
        viewModelScope.launch {
            repository.setActiveRole(role)
        }
    }

    fun selectActiveMember(memberUid: String) {
        if (!session.canAccessOwner) return
        viewModelScope.launch {
            repository.setSelectedTargetMemberUid(memberUid)
            val memberName = uiState.value.allMembers.firstOrNull { it.uid == memberUid }?.name
            if (memberName != null) {
                _toastEvents.tryEmit("Switched companion view to $memberName")
            }
        }
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun updateFilter(filter: MemberFilter) {
        selectedFilter.value = filter
    }

    fun renewMemberOneMonth(memberUid: String) {
        renewMemberByDuration(memberUid, 1)
    }

    fun renewMemberByDuration(memberUid: String, months: Int) {
        if (!session.canAccessOwner) {
            _toastEvents.tryEmit("Only the Gym Owner can renew memberships.")
            return
        }
        viewModelScope.launch {
            repository.renewMemberByDuration(memberUid, months)
                .onSuccess {
                    val name = uiState.value.allMembers.firstOrNull { it.uid == memberUid }?.name ?: "Member"
                    _toastEvents.tryEmit("Renewed $name's membership by +${months}M")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Failed to renew membership.")
                }
        }
    }

    fun updateGlobalRatesForAllMembers(rate1M: Int, rate3M: Int, rate6M: Int) {
        if (!session.canAccessOwner) {
            _toastEvents.tryEmit("Only the Gym Owner can set membership rates.")
            return
        }
        viewModelScope.launch {
            repository.updateGlobalRatesForAllMembers(rate1M, rate3M, rate6M)
                .onSuccess {
                    _toastEvents.tryEmit("Updated 1M / 3M / 6M rates for all members")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not update rates.")
                }
        }
    }

    fun updateMemberMembership(
        memberUid: String,
        planType: String,
        customRateInr: Int?,
        startEpochDay: Long,
        expiryEpochDay: Long,
        hasMembershipAccess: Boolean
    ) {
        if (!session.canAccessOwner) {
            _toastEvents.tryEmit("Only the Gym Owner can assign plans, dates, or access.")
            return
        }
        viewModelScope.launch {
            repository.updateMemberMembership(
                memberUid = memberUid,
                planType = planType,
                customRateInr = customRateInr,
                startEpochDay = startEpochDay,
                expiryEpochDay = expiryEpochDay,
                hasMembershipAccess = hasMembershipAccess
            ).onSuccess {
                val name = uiState.value.allMembers.firstOrNull { it.uid == memberUid }?.name ?: "Member"
                val summary = when {
                    planType == "NONE" -> "Removed membership plan for $name"
                    !hasMembershipAccess -> "Updated $name ($planType • Access Paused)"
                    else -> "Assigned $planType plan & access to $name"
                }
                _toastEvents.tryEmit(summary)
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Failed to update membership.")
            }
        }
    }

    fun removeMember(memberUid: String) {
        if (!session.canAccessOwner) {
            _toastEvents.tryEmit("Only the Gym Owner can remove members.")
            return
        }
        val memberName = uiState.value.allMembers.firstOrNull { it.uid == memberUid }?.name ?: "Member"
        viewModelScope.launch {
            repository.removeMemberCompletely(memberUid)
                .onSuccess {
                    _toastEvents.tryEmit("Removed $memberName from membership list.")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Failed to remove member.")
                }
        }
    }

    fun toggleQrCheckInOut() {
        val memberUid = uiState.value.activeMember?.uid ?: return
        viewModelScope.launch {
            repository.toggleRealMemberCheckInOut(memberUid, isOwnerOverride = false)
                .onSuccess { checkedIn ->
                    _toastEvents.tryEmit(
                        if (checkedIn) {
                            "Checked IN on floor! Remember to check out when you leave."
                        } else {
                            "Checked OUT from floor. Live occupancy updated."
                        }
                    )
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(
                        err.message ?: "Active owner-approved membership required to check in."
                    )
                }
        }
    }

    fun verifyAndToggleFloorFromQr(rawScannedPayload: String) {
        val expectedPayload = uiState.value.gymStatus?.qrPayload ?: "GYMPULSE://CHECKIN/IRONFORGE-BLR-01"
        if (!QrScannerHelper.matchesGymEntranceQr(rawScannedPayload, expectedPayload)) {
            _toastEvents.tryEmit("Wrong QR code. Scan the IronForge entrance/exit poster.")
            return
        }
        toggleQrCheckInOut()
    }

    fun checkOutActiveMemberDirect() {
        val memberUid = uiState.value.activeMember?.uid ?: return
        viewModelScope.launch {
            repository.checkOutMemberDirect(memberUid, isOwnerOverride = false)
                .onSuccess { changed ->
                    _toastEvents.tryEmit(
                        if (changed) {
                            "Checked OUT from floor! Safe trip home."
                        } else {
                            "You are already checked out."
                        }
                    )
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.message ?: "Could not check out right now.")
                }
        }
    }

    fun openDeskMemberFromQr(rawScannedPayload: String) {
        if (!session.canAccessOwner) return
        val members = uiState.value.allMembers
        val parsedUid = QrScannerHelper.parseMemberPassUid(rawScannedPayload)
        val trimmed = rawScannedPayload.trim()
        val matched = when {
            parsedUid != null -> members.firstOrNull { it.uid.equals(parsedUid, ignoreCase = true) }
            else -> members.firstOrNull {
                it.uid.equals(trimmed, ignoreCase = true) ||
                    it.realMemberCode.equals(trimmed, ignoreCase = true) ||
                    it.email.equals(trimmed, ignoreCase = true)
            }
        }
        if (matched != null) {
            deskScannedMemberUid.value = matched.uid
        } else {
            _toastEvents.tryEmit("No signed-up member matched that QR pass or ID.")
        }
    }

    fun dismissDeskMemberSheet() {
        deskScannedMemberUid.value = null
    }

    fun ownerDeskToggleFloor(memberUid: String) {
        if (!session.canAccessOwner) return
        val memberName = uiState.value.allMembers.firstOrNull { it.uid == memberUid }?.name ?: "Member"
        viewModelScope.launch {
            repository.toggleRealMemberCheckInOut(memberUid, isOwnerOverride = true)
                .onSuccess { checkedIn ->
                    _toastEvents.tryEmit(
                        if (checkedIn) {
                            "Desk Override: Checked $memberName IN on floor."
                        } else {
                            "Desk Override: Checked $memberName OUT from floor."
                        }
                    )
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Desk floor update failed.")
                }
        }
    }

    fun ownerQuickAssignPlan(memberUid: String, planType: String) {
        if (!session.canAccessOwner) return
        val memberName = uiState.value.allMembers.firstOrNull { it.uid == memberUid }?.name ?: "Member"
        viewModelScope.launch {
            repository.quickAssignMemberPlan(memberUid, planType)
                .onSuccess {
                    _toastEvents.tryEmit("Activated $planType plan & floor access for $memberName")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not assign $planType plan.")
                }
        }
    }

    fun ownerToggleMemberAccess(memberUid: String) {
        if (!session.canAccessOwner) return
        val member = uiState.value.allMembers.firstOrNull { it.uid == memberUid } ?: return
        val nextAccess = !member.hasMembershipAccess
        viewModelScope.launch {
            repository.updateMemberMembership(
                memberUid = member.uid,
                planType = if (member.hasAssignedPlan) member.planType else "1M",
                customRateInr = if (member.hasCustomRate) member.effectiveRateInr else null,
                startEpochDay = member.startEpochDay,
                expiryEpochDay = member.expiryEpochDay,
                hasMembershipAccess = nextAccess
            ).onSuccess {
                _toastEvents.tryEmit(
                    if (nextAccess) "Enabled access for ${member.name}" else "Paused access for ${member.name}"
                )
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Could not update member access.")
            }
        }
    }

    fun ownerCheckOutAllOnFloor() {
        if (!session.canAccessOwner) return
        viewModelScope.launch {
            repository.checkOutAllMembersOnFloor()
                .onSuccess { count ->
                    _toastEvents.tryEmit(
                        if (count > 0) {
                            "Checked out $count member(s). Gym floor is now clear (0 active)."
                        } else {
                            "Gym floor is already clear (0 active)."
                        }
                    )
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not clear floor check-ins.")
                }
        }
    }

    fun markMemberReminded(memberUid: String) {
        remindedMemberUidsToday.value = remindedMemberUidsToday.value + memberUid
    }

    fun selectWorkoutDay(dayIndex: Int) {
        selectedWorkoutDay.value = dayIndex
    }

    fun toggleSet(exercise: WorkoutExerciseUi, setIndex: Int) {
        viewModelScope.launch {
            repository.toggleExerciseSet(exercise, setIndex)
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not update set.")
                }
        }
    }

    fun saveWorkoutExercise(
        exerciseId: String?,
        dayIndex: Int,
        dayTitle: String,
        exerciseName: String,
        sets: Int,
        reps: String,
        targetMemberUid: String? = null,
        existingCompletedSets: Int = 0
    ) {
        val resolvedUid = if (targetMemberUid != null && session.canAccessOwner) {
            targetMemberUid
        } else {
            uiState.value.activeMember?.uid ?: session.uid
        }
        if (resolvedUid.isBlank()) return

        viewModelScope.launch {
            repository.upsertExercise(
                memberUid = resolvedUid,
                exerciseId = exerciseId,
                dayIndex = dayIndex,
                dayTitle = dayTitle,
                exerciseName = exerciseName,
                sets = sets,
                reps = reps,
                aiGenerated = false,
                existingCompletedSets = existingCompletedSets
            ).onSuccess {
                selectedWorkoutDay.value = dayIndex
                val action = if (exerciseId == null) "Added" else "Updated"
                _toastEvents.tryEmit("$action $exerciseName ($sets × $reps)")
            }.onFailure { err ->
                _toastEvents.tryEmit(err.message ?: "Could not save exercise.")
            }
        }
    }

    fun deleteWorkoutExercise(exerciseId: String, targetMemberUid: String? = null) {
        val resolvedUid = if (targetMemberUid != null && session.canAccessOwner) {
            targetMemberUid
        } else {
            uiState.value.activeMember?.uid ?: session.uid
        }
        if (resolvedUid.isBlank()) return

        viewModelScope.launch {
            repository.deleteExercise(resolvedUid, exerciseId)
                .onSuccess {
                    _toastEvents.tryEmit("Removed exercise from workout plan")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Could not remove exercise.")
                }
        }
    }

    fun saveDietMeal(
        mealId: String?,
        mealSlot: String,
        foodItems: String,
        calories: Int,
        proteinGrams: Int,
        carbsGrams: Int,
        fatsGrams: Int
    ) {
        val memberUid = uiState.value.activeMember?.uid ?: session.uid
        if (memberUid.isBlank()) return
        val existingPlan = uiState.value.activeMemberDietPlan

        viewModelScope.launch {
            repository.upsertMeal(
                memberUid = memberUid,
                mealId = mealId,
                mealSlot = mealSlot,
                foodItems = foodItems,
                calories = calories,
                proteinGrams = proteinGrams,
                carbsGrams = carbsGrams,
                fatsGrams = fatsGrams,
                existingDietPlan = existingPlan
            ).onSuccess {
                val verb = if (mealId == null) "Added" else "Updated"
                _toastEvents.tryEmit("$verb $mealSlot in your meal planner")
            }.onFailure { err ->
                _toastEvents.tryEmit(err.message ?: "Could not save meal.")
            }
        }
    }

    fun deleteDietMeal(mealId: String) {
        val memberUid = uiState.value.activeMember?.uid ?: session.uid
        if (memberUid.isBlank()) return
        val existingPlan = uiState.value.activeMemberDietPlan

        viewModelScope.launch {
            repository.deleteMeal(
                memberUid = memberUid,
                mealId = mealId,
                existingDietPlan = existingPlan
            ).onSuccess {
                _toastEvents.tryEmit("Removed meal from diet planner")
            }.onFailure { err ->
                _toastEvents.tryEmit(err.localizedMessage ?: "Could not delete meal.")
            }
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
        val memberUid = uiState.value.activeMember?.uid ?: session.uid
        if (memberUid.isBlank()) {
            _toastEvents.tryEmit("Register a member profile before saving an AI plan.")
            return
        }
        viewModelScope.launch {
            repository.saveGeneratedPlanToMember(memberUid, currentPreview.plan)
                .onSuccess {
                    selectedWorkoutDay.value = 1
                    aiGenerationState.value = AiGenerationUiState.Idle
                    _toastEvents.tryEmit("Saved AI 5-day split & Indian diet to your planner!")
                }
                .onFailure { err ->
                    _toastEvents.tryEmit(err.localizedMessage ?: "Failed to save AI plan.")
                }
        }
    }

    fun clearAiPreview() {
        aiGenerationState.value = AiGenerationUiState.Idle
    }

    fun sendAiCoachMessage(rawMessage: String) {
        val trimmed = rawMessage.trim()
        if (trimmed.isEmpty() || isCoachStreaming.value) return

        val historySnapshot = aiCoachMessages.value
        val userMsg = AiCoachMessage(
            id = UUID.randomUUID().toString(),
            isFromUser = true,
            text = trimmed
        )
        aiCoachMessages.value = historySnapshot + userMsg
        coachErrorMessage.value = null
        coachStreamingReply.value = ""
        isCoachStreaming.value = true

        val stateSnapshot = uiState.value
        val contextSummary = buildMemberContextSummary(stateSnapshot)

        viewModelScope.launch {
            try {
                val reply = repository.streamAiCoachReply(
                    userMessage = trimmed,
                    memberContextSummary = contextSummary,
                    history = historySnapshot
                ) { partial ->
                    coachStreamingReply.value = partial
                }
                val botMsg = AiCoachMessage(
                    id = UUID.randomUUID().toString(),
                    isFromUser = false,
                    text = reply
                )
                aiCoachMessages.value = aiCoachMessages.value + botMsg
                coachStreamingReply.value = ""
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Coach timed out", e)
                coachErrorMessage.value = "AI Coach timed out. Tap send to try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Coach failed", e)
                coachErrorMessage.value = e.localizedMessage ?: "AI Coach could not respond right now."
            } finally {
                isCoachStreaming.value = false
            }
        }
    }

    fun clearCoachChat() {
        if (isCoachStreaming.value) return
        aiCoachMessages.value = emptyList()
        coachStreamingReply.value = ""
        coachErrorMessage.value = null
    }

    fun dismissFirestoreError() {
        firestoreErrorMessage.value = null
    }

    fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    private fun buildMemberContextSummary(state: GymPulseUiState): String {
        val member = state.activeMember
        val gym = state.gymStatus
        val dayExercises = state.activeMemberExercises.filter { it.dayIndex == state.selectedWorkoutDay }
        val diet = state.activeMemberDietPlan

        return buildString {
            appendLine("Member: ${member?.name ?: session.fullName} (Plan: ${member?.planType ?: "NONE"})")
            if (gym != null) {
                appendLine("Live Gym Floor: ${gym.activeOccupancy}/${gym.maxCapacity} active (${gym.crowdLevel.label}), Today QR scans: ${gym.todayCheckIns}")
            }
            if (dayExercises.isNotEmpty()) {
                val exSummary = dayExercises.joinToString("; ") { "${it.exerciseName} ${it.sets}x${it.reps}" }
                appendLine("Day ${state.selectedWorkoutDay} Exercises: $exSummary")
            } else {
                appendLine("Workouts: No exercises added yet for Day ${state.selectedWorkoutDay}.")
            }
            if (diet != null && diet.meals.isNotEmpty()) {
                val mealSummary = diet.meals.joinToString("; ") {
                    "${it.mealSlot}: ${it.foodItems} (${it.calories}kcal, ${it.proteinGrams}g P)"
                }
                appendLine("Diet (${diet.dietPreference}, ${diet.budgetTier}, ${diet.totalCalories} kcal, ${diet.totalProteinGrams}g P): $mealSummary")
            } else {
                appendLine("Diet: Empty meal planner.")
            }
        }
    }

    class Factory(
        private val repository: GymRepository,
        private val session: UserSessionUi
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(GymPulseViewModel::class.java)) {
                return GymPulseViewModel(repository, session) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
