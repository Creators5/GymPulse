package com.example.data.repository

import com.example.ai.AiPlanGeneratorService
import com.example.data.local.DietMealEntity
import com.example.data.local.DietPlanEntity
import com.example.data.local.GymDao
import com.example.data.local.GymStatusEntity
import com.example.data.local.MemberEntity
import com.example.data.local.MembershipRateEntity
import com.example.data.local.PreferencesManager
import com.example.data.local.UserAccountEntity
import com.example.data.local.WorkoutExerciseEntity
import com.example.data.model.AUTHORIZED_OWNER_EMAIL
import com.example.data.model.AiPlanRequest
import com.example.data.model.AuthPortal
import com.example.data.model.CrowdLevel
import com.example.data.model.DietMealUi
import com.example.data.model.DietPlanUi
import com.example.data.model.GeneratedFitnessPlan
import com.example.data.model.GymMemberUi
import com.example.data.model.GymStatusUi
import com.example.data.model.MembershipPlanRateUi
import com.example.data.model.MembershipStatus
import com.example.data.model.UserRole
import com.example.data.model.UserSessionUi
import com.example.data.model.WorkoutExerciseUi
import com.example.util.PasswordHasher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

class GymRepository(
    private val gymDao: GymDao,
    private val preferencesManager: PreferencesManager,
    private val aiService: AiPlanGeneratorService
) {
    private val seedMutex = Mutex()
    private val dateFormatter = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    val activeRoleFlow: Flow<UserRole> = preferencesManager.activeRoleFlow
    val activeMemberIdFlow: Flow<Long> = preferencesManager.activeMemberIdFlow

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observeCurrentSession(): Flow<UserSessionUi?> =
        preferencesManager.loggedInUserIdFlow.flatMapLatest { userId ->
            if (userId <= 0L) {
                flowOf(null)
            } else {
                gymDao.observeUserAccountById(userId).map { account ->
                    account?.toSessionUi()
                }
            }
        }

    fun observeOwnerAccountExists(): Flow<Boolean> = gymDao.observeOwnerAccountExists()

    fun observeMembershipRates(): Flow<List<MembershipPlanRateUi>> =
        gymDao.observeMembershipRates().map { rates ->
            val source = if (rates.isEmpty()) defaultMembershipRates() else rates
            source.map {
                MembershipPlanRateUi(
                    planType = it.planType,
                    label = it.label,
                    priceInr = it.priceInr
                )
            }
        }

    fun observeMembers(): Flow<List<GymMemberUi>> =
        combine(
            gymDao.observeAllMembers(),
            observeMembershipRates()
        ) { entities, rates ->
            val todayEpochDay = currentEpochDay()
            val rateMap = rates.associate { it.planType to it.priceInr }
            entities.map { entity ->
                val globalRate = rateMap[entity.planType] ?: defaultPriceForPlan(entity.planType)
                entity.toUi(todayEpochDay, globalRate)
            }
        }

    fun observeGymStatus(): Flow<GymStatusUi> =
        gymDao.observeGymStatus().map { entity ->
            val status = entity ?: defaultGymStatus()
            val ratio = status.activeOccupancy.toFloat() / status.maxCapacity.coerceAtLeast(1)
            val crowdLevel = when {
                ratio < 0.35f -> CrowdLevel.LOW
                ratio < 0.75f -> CrowdLevel.MODERATE
                else -> CrowdLevel.HIGH
            }
            GymStatusUi(
                gymName = status.gymName,
                gymBranch = status.gymBranch,
                qrPayload = status.qrPayload,
                activeOccupancy = status.activeOccupancy,
                maxCapacity = status.maxCapacity,
                todayCheckIns = status.todayCheckIns,
                crowdLevel = crowdLevel
            )
        }

    fun observeExercisesForMember(memberId: Long): Flow<List<WorkoutExerciseUi>> =
        gymDao.observeExercisesForMember(memberId).map { list ->
            list.map {
                WorkoutExerciseUi(
                    id = it.id,
                    memberId = it.memberId,
                    dayIndex = it.dayIndex,
                    dayTitle = it.dayTitle,
                    exerciseName = it.exerciseName,
                    sets = it.sets,
                    reps = it.reps,
                    completedSets = it.completedSets,
                    isAiGenerated = it.isAiGenerated
                )
            }
        }

    fun observeDietPlanForMember(memberId: Long): Flow<DietPlanUi?> =
        combine(
            gymDao.observeDietPlanForMember(memberId),
            gymDao.observeMealsForMember(memberId)
        ) { plan, meals ->
            plan?.let {
                DietPlanUi(
                    memberId = it.memberId,
                    planTitle = it.planTitle,
                    goal = it.goal,
                    dietPreference = it.dietPreference,
                    budgetTier = it.budgetTier,
                    totalCalories = it.totalCalories,
                    totalProteinGrams = it.totalProteinGrams,
                    meals = meals.map { m ->
                        DietMealUi(
                            id = m.id,
                            mealOrder = m.mealOrder,
                            mealSlot = m.mealSlot,
                            foodItems = m.foodItems,
                            calories = m.calories,
                            proteinGrams = m.proteinGrams,
                            carbsGrams = m.carbsGrams,
                            fatsGrams = m.fatsGrams
                        )
                    }
                )
            }
        }

    suspend fun ensureSeeded() {
        seedMutex.withLock {
            withContext(Dispatchers.IO) {
                if (gymDao.getGymStatus() == null) {
                    gymDao.upsertGymStatus(defaultGymStatus())
                }
                if (gymDao.getMembershipRateCount() == 0) {
                    gymDao.upsertMembershipRates(defaultMembershipRates())
                }
                if (gymDao.getMemberCount() == 0) {
                    val today = currentEpochDay()
                    val seededMembers = listOf(
                        MemberEntity(1, "Aarav Sharma", "+91 98765 43210", "3M", null, (today + 42) - 90, today + 42, true),
                        MemberEntity(2, "Priya Nair", "+91 98450 11223", "1M", null, (today + 2) - 30, today + 2, true),
                        MemberEntity(3, "Rohan Kulkarni", "+91 97654 88990", "6M", null, (today + 115) - 180, today + 115, true),
                        MemberEntity(4, "Sneha Verma", "+91 99102 33445", "1M", null, (today - 4) - 30, today - 4, true),
                        MemberEntity(5, "Vikram Singh", "+91 98201 77665", "3M", null, (today + 3) - 90, today + 3, true),
                        MemberEntity(6, "Ananya Iyer", "+91 98860 55443", "6M", null, (today + 78) - 180, today + 78, true),
                        MemberEntity(7, "Kabir Patel", "+91 98980 22334", "1M", null, (today - 1) - 30, today - 1, true),
                        MemberEntity(8, "Neha Gupta", "+91 98111 66778", "3M", null, (today + 19) - 90, today + 19, true),
                        MemberEntity(9, "Siddharth Rao", "+91 99001 44556", "1M", null, (today + 1) - 30, today + 1, true),
                        MemberEntity(10, "Meera Joshi", "+91 97400 99881", "6M", null, (today + 140) - 180, today + 140, true)
                    )
                    gymDao.insertMembers(seededMembers)

                    gymDao.insertExercises(starterExercises(memberId = 1L))
                    gymDao.upsertDietPlan(starterDietPlan(memberId = 1L))
                    gymDao.insertMeals(starterMeals(memberId = 1L))
                }
            }
        }
    }

    suspend fun signUpOwner(
        fullName: String,
        email: String,
        password: String
    ): Result<UserSessionUi> = withContext(Dispatchers.IO) {
        ensureSeeded()
        val normalizedEmail = email.trim().lowercase(Locale.ENGLISH)
        val trimmedName = fullName.trim()

        if (trimmedName.length < 2) {
            return@withContext Result.failure(IllegalArgumentException("Enter your full name."))
        }
        if (!EMAIL_REGEX.matches(normalizedEmail)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        if (normalizedEmail != AUTHORIZED_OWNER_EMAIL) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    "Only $AUTHORIZED_OWNER_EMAIL can register for Owner Console access. Use the Member Portal for other emails."
                )
            )
        }
        if (password.length < 6) {
            return@withContext Result.failure(
                IllegalArgumentException("Password must be at least 6 characters.")
            )
        }
        if (gymDao.getUserAccountByEmail(normalizedEmail) != null) {
            return@withContext Result.failure(
                IllegalArgumentException("Owner account already exists. Please use Owner Login.")
            )
        }

        val hashed = PasswordHasher.hashPassword(password)
        val entity = UserAccountEntity(
            email = normalizedEmail,
            fullName = trimmedName,
            passwordHash = hashed.hashBase64,
            passwordSalt = hashed.saltBase64,
            isOwnerAccount = true,
            linkedMemberId = 1L
        )
        val userId = gymDao.insertUserAccount(entity)
        val session = entity.copy(id = userId).toSessionUi()
        preferencesManager.setLoggedInUserId(userId)
        preferencesManager.setActiveMemberId(1L)
        preferencesManager.setActiveRole(UserRole.OWNER)
        Result.success(session)
    }

    suspend fun signUpMember(
        fullName: String,
        phoneDigits: String,
        email: String,
        password: String
    ): Result<UserSessionUi> = withContext(Dispatchers.IO) {
        ensureSeeded()
        val normalizedEmail = email.trim().lowercase(Locale.ENGLISH)
        val trimmedName = fullName.trim()
        val digits = phoneDigits.filter { it.isDigit() }

        if (trimmedName.length < 2) {
            return@withContext Result.failure(IllegalArgumentException("Enter your full name."))
        }
        if (digits.length < 10) {
            return@withContext Result.failure(
                IllegalArgumentException("Enter a valid 10-digit mobile number.")
            )
        }
        if (!EMAIL_REGEX.matches(normalizedEmail)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        if (password.length < 6) {
            return@withContext Result.failure(
                IllegalArgumentException("Password must be at least 6 characters.")
            )
        }
        if (gymDao.getUserAccountByEmail(normalizedEmail) != null) {
            return@withContext Result.failure(
                IllegalArgumentException("An account with this email already exists. Please log in.")
            )
        }

        val isOwnerEmail = normalizedEmail == AUTHORIZED_OWNER_EMAIL
        val hashed = PasswordHasher.hashPassword(password)

        val formattedPhone = when {
            digits.length == 10 -> "+91 ${digits.substring(0, 5)} ${digits.substring(5)}"
            digits.startsWith("91") && digits.length == 12 ->
                "+91 ${digits.substring(2, 7)} ${digits.substring(7)}"
            else -> "+$digits"
        }

        // Only the Gym Owner can assign membership plans, dates, and active gym access.
        val today = currentEpochDay()
        val newMember = MemberEntity(
            name = trimmedName,
            phone = formattedPhone,
            planType = "NONE",
            customRateInr = null,
            startEpochDay = today,
            expiryEpochDay = today - 1L,
            hasMembershipAccess = false
        )

        val userId = gymDao.registerMemberWithStarterPlan(
            member = newMember,
            starterExercises = starterExercises(memberId = 0L),
            starterDiet = starterDietPlan(memberId = 0L),
            starterMeals = starterMeals(memberId = 0L)
        ) { assignedMemberId ->
            UserAccountEntity(
                email = normalizedEmail,
                fullName = trimmedName,
                passwordHash = hashed.hashBase64,
                passwordSalt = hashed.saltBase64,
                isOwnerAccount = isOwnerEmail,
                linkedMemberId = assignedMemberId
            )
        }

        val createdAccount = gymDao.getUserAccountByEmail(normalizedEmail)
            ?: return@withContext Result.failure(IllegalStateException("Account creation failed."))
        val session = createdAccount.toSessionUi()
        preferencesManager.setLoggedInUserId(userId)
        preferencesManager.setActiveMemberId(createdAccount.linkedMemberId)
        preferencesManager.setActiveRole(if (session.canAccessOwner) UserRole.OWNER else UserRole.MEMBER)
        Result.success(session)
    }

    suspend fun login(
        portal: AuthPortal,
        email: String,
        password: String
    ): Result<UserSessionUi> = withContext(Dispatchers.IO) {
        ensureSeeded()
        val normalizedEmail = email.trim().lowercase(Locale.ENGLISH)
        if (!EMAIL_REGEX.matches(normalizedEmail)) {
            return@withContext Result.failure(IllegalArgumentException("Enter a valid email address."))
        }
        if (password.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Enter your password."))
        }

        if (portal == AuthPortal.OWNER && normalizedEmail != AUTHORIZED_OWNER_EMAIL) {
            return@withContext Result.failure(
                IllegalArgumentException(
                    "Owner Console is restricted to $AUTHORIZED_OWNER_EMAIL. Switch to Member Portal for member accounts."
                )
            )
        }

        val account = gymDao.getUserAccountByEmail(normalizedEmail)
            ?: return@withContext Result.failure(
                IllegalArgumentException(
                    if (portal == AuthPortal.OWNER && normalizedEmail == AUTHORIZED_OWNER_EMAIL) {
                        "Owner account is not set up yet. Tap Owner Sign Up to create your password."
                    } else {
                        "No account found for $normalizedEmail. Please sign up first."
                    }
                )
            )

        val valid = PasswordHasher.verifyPassword(
            password = password,
            expectedHashBase64 = account.passwordHash,
            saltBase64 = account.passwordSalt
        )
        if (!valid) {
            return@withContext Result.failure(IllegalArgumentException("Incorrect email or password."))
        }

        val session = account.toSessionUi()
        if (portal == AuthPortal.OWNER && !session.canAccessOwner) {
            return@withContext Result.failure(
                IllegalArgumentException("This email is registered as Member only.")
            )
        }

        preferencesManager.setLoggedInUserId(account.id)
        preferencesManager.setActiveMemberId(account.linkedMemberId)
        val initialRole = if (portal == AuthPortal.OWNER && session.canAccessOwner) {
            UserRole.OWNER
        } else {
            UserRole.MEMBER
        }
        preferencesManager.setActiveRole(initialRole)
        Result.success(session)
    }

    suspend fun logout() {
        preferencesManager.setLoggedInUserId(null)
    }

    suspend fun setActiveRole(role: UserRole) {
        preferencesManager.setActiveRole(role)
    }

    suspend fun setActiveMemberId(memberId: Long) {
        preferencesManager.setActiveMemberId(memberId)
    }

    suspend fun renewMemberOneMonth(memberId: Long) {
        renewMemberByDuration(memberId = memberId, months = 1)
    }

    suspend fun renewMemberByDuration(memberId: Long, months: Int) {
        withContext(Dispatchers.IO) {
            val member = gymDao.getMemberById(memberId) ?: return@withContext
            val today = currentEpochDay()
            val addedDays = when (months) {
                6 -> 180L
                3 -> 90L
                else -> 30L
            }
            val wasUnassignedOrExpired = member.planType == "NONE" || member.expiryEpochDay < today
            val newStart = if (wasUnassignedOrExpired) today else member.startEpochDay
            val baseExpiry = if (wasUnassignedOrExpired) today else member.expiryEpochDay
            val targetPlan = when {
                months == 6 -> "6M"
                months == 3 -> "3M"
                member.planType == "NONE" -> "1M"
                else -> member.planType
            }
            gymDao.updateMemberRenewal(
                memberId = memberId,
                planType = targetPlan,
                startEpochDay = newStart,
                newExpiryEpochDay = baseExpiry + addedDays,
                hasMembershipAccess = true
            )
        }
    }

    suspend fun simulateMemberCheckIn(memberId: Long): Result<Unit> {
        return withContext(Dispatchers.IO) {
            val member = gymDao.getMemberById(memberId)
            val today = currentEpochDay()
            val isAuthorized = member != null &&
                member.hasMembershipAccess &&
                member.planType != "NONE" &&
                member.expiryEpochDay >= today
            if (!isAuthorized) {
                return@withContext Result.failure(
                    IllegalStateException("Active owner-granted membership required to check in.")
                )
            }
            gymDao.incrementCheckIn()
            gymDao.updateMemberLastCheckIn(memberId, System.currentTimeMillis())
            Result.success(Unit)
        }
    }

    suspend fun assignWorkoutToMember(
        memberId: Long,
        dayIndex: Int,
        dayTitle: String,
        exerciseName: String,
        sets: Int,
        reps: String
    ) {
        withContext(Dispatchers.IO) {
            gymDao.insertExercise(
                WorkoutExerciseEntity(
                    memberId = memberId,
                    dayIndex = dayIndex,
                    dayTitle = dayTitle,
                    exerciseName = exerciseName.trim(),
                    sets = sets.coerceIn(1, 10),
                    reps = reps.trim(),
                    completedSets = 0,
                    isAiGenerated = false
                )
            )
        }
    }

    suspend fun toggleExerciseSet(exercise: WorkoutExerciseUi, setIndex: Int) {
        withContext(Dispatchers.IO) {
            val targetCompleted = if (setIndex < exercise.completedSets) {
                setIndex
            } else {
                setIndex + 1
            }.coerceIn(0, exercise.sets)
            gymDao.updateCompletedSets(exercise.id, targetCompleted)
        }
    }

    suspend fun updateGlobalRatesForAllMembers(
        rate1M: Int,
        rate3M: Int,
        rate6M: Int
    ) {
        withContext(Dispatchers.IO) {
            val updatedRates = listOf(
                MembershipRateEntity("1M", "1 Month", rate1M.coerceAtLeast(100)),
                MembershipRateEntity("3M", "3 Months", rate3M.coerceAtLeast(100)),
                MembershipRateEntity("6M", "6 Months", rate6M.coerceAtLeast(100))
            )
            gymDao.updateGlobalRatesForAllMembers(updatedRates)
        }
    }

    suspend fun updateMemberMembership(
        memberId: Long,
        planType: String,
        customRateInr: Int?,
        startEpochDay: Long,
        expiryEpochDay: Long,
        hasMembershipAccess: Boolean
    ) {
        withContext(Dispatchers.IO) {
            if (planType == "NONE") {
                val today = currentEpochDay()
                gymDao.updateMemberMembership(
                    memberId = memberId,
                    planType = "NONE",
                    customRateInr = null,
                    startEpochDay = today,
                    expiryEpochDay = today - 1L,
                    hasMembershipAccess = false
                )
            } else {
                val normalizedExpiry = maxOf(startEpochDay, expiryEpochDay)
                gymDao.updateMemberMembership(
                    memberId = memberId,
                    planType = planType,
                    customRateInr = customRateInr,
                    startEpochDay = startEpochDay,
                    expiryEpochDay = normalizedExpiry,
                    hasMembershipAccess = hasMembershipAccess
                )
            }
        }
    }

    suspend fun deleteExercise(exerciseId: Long) {
        withContext(Dispatchers.IO) {
            gymDao.deleteExerciseById(exerciseId)
        }
    }

    suspend fun generateAiFitnessPlan(
        request: AiPlanRequest,
        onPartialProgress: (Int) -> Unit = {}
    ): GeneratedFitnessPlan {
        return aiService.generatePlan(request, onPartialProgress)
    }

    suspend fun saveGeneratedPlanToMember(
        memberId: Long,
        plan: GeneratedFitnessPlan
    ) {
        withContext(Dispatchers.IO) {
            val exercises = plan.weeklySplit.flatMap { day ->
                val title = "Day ${day.dayNumber} • ${day.dayTitle}"
                day.exercises.map { ex ->
                    WorkoutExerciseEntity(
                        memberId = memberId,
                        dayIndex = day.dayNumber,
                        dayTitle = title,
                        exerciseName = ex.name,
                        sets = ex.sets,
                        reps = ex.reps,
                        completedSets = 0,
                        isAiGenerated = true
                    )
                }
            }
            val dietEntity = DietPlanEntity(
                memberId = memberId,
                planTitle = plan.splitTitle,
                goal = plan.goal.label,
                dietPreference = plan.dietPreference.label,
                budgetTier = plan.budgetTier.label,
                totalCalories = plan.totalCalories,
                totalProteinGrams = plan.totalProteinGrams,
                updatedAtMillis = System.currentTimeMillis()
            )
            val mealEntities = plan.meals.mapIndexed { index, meal ->
                DietMealEntity(
                    memberId = memberId,
                    mealOrder = index + 1,
                    mealSlot = meal.mealSlot,
                    foodItems = meal.foodItems,
                    calories = meal.calories,
                    proteinGrams = meal.proteinGrams,
                    carbsGrams = meal.carbsGrams,
                    fatsGrams = meal.fatsGrams
                )
            }
            gymDao.replaceActiveAiPlan(
                memberId = memberId,
                newExercises = exercises,
                dietPlan = dietEntity,
                meals = mealEntities
            )
        }
    }

    private fun UserAccountEntity.toSessionUi(): UserSessionUi {
        val ownerAuthorized = isOwnerAccount || email.equals(AUTHORIZED_OWNER_EMAIL, ignoreCase = true)
        return UserSessionUi(
            userId = id,
            email = email,
            fullName = fullName,
            canAccessOwner = ownerAuthorized,
            linkedMemberId = linkedMemberId
        )
    }

    private fun MemberEntity.toUi(todayEpochDay: Long, globalRateInr: Int): GymMemberUi {
        val hasPlan = planType != "NONE"
        val diff = expiryEpochDay - todayEpochDay
        val status = when {
            !hasPlan -> MembershipStatus.NO_PLAN
            !hasMembershipAccess -> MembershipStatus.PAUSED
            diff < 0 -> MembershipStatus.EXPIRED
            diff <= 3 -> MembershipStatus.EXPIRING_SOON
            else -> MembershipStatus.ACTIVE
        }
        val formattedStart = if (!hasPlan) "Not assigned" else formatEpochDay(startEpochDay)
        val formattedExpiry = if (!hasPlan) "Pending Owner" else formatEpochDay(expiryEpochDay)
        return GymMemberUi(
            id = id,
            name = name,
            phone = phone,
            planType = planType,
            effectiveRateInr = if (!hasPlan) 0 else (customRateInr ?: globalRateInr),
            hasCustomRate = hasPlan && customRateInr != null,
            startEpochDay = startEpochDay,
            expiryEpochDay = expiryEpochDay,
            hasMembershipAccess = hasMembershipAccess && hasPlan,
            daysRemaining = if (!hasPlan) 0L else diff,
            status = status,
            formattedStartDate = formattedStart,
            formattedExpiry = formattedExpiry
        )
    }

    private fun formatEpochDay(epochDay: Long): String {
        val millis = TimeUnit.DAYS.toMillis(epochDay)
        return synchronized(dateFormatter) {
            dateFormatter.format(Date(millis))
        }
    }

    private fun currentEpochDay(): Long {
        val cal = Calendar.getInstance()
        val offsetMillis = cal.timeZone.getOffset(cal.timeInMillis)
        return TimeUnit.MILLISECONDS.toDays(cal.timeInMillis + offsetMillis)
    }

    private fun defaultGymStatus() = GymStatusEntity(
        id = 1,
        gymName = "IronForge Fitness Club",
        gymBranch = "Indiranagar, Bengaluru",
        qrPayload = "GYMPULSE://CHECKIN/IRONFORGE-BLR-01",
        activeOccupancy = 14,
        maxCapacity = 35,
        todayCheckIns = 42
    )

    private fun defaultMembershipRates() = listOf(
        MembershipRateEntity("1M", "1 Month", 1200),
        MembershipRateEntity("3M", "3 Months", 3200),
        MembershipRateEntity("6M", "6 Months", 5800)
    )

    private fun defaultPriceForPlan(planType: String): Int = when (planType) {
        "6M" -> 5800
        "3M" -> 3200
        "1M" -> 1200
        else -> 0
    }

    private fun starterExercises(memberId: Long) = listOf(
        WorkoutExerciseEntity(
            memberId = memberId,
            dayIndex = 1,
            dayTitle = "Day 1 • Push (Chest & Shoulders)",
            exerciseName = "Flat Barbell Bench Press",
            sets = 4,
            reps = "8-10",
            completedSets = if (memberId == 1L) 2 else 0
        ),
        WorkoutExerciseEntity(
            memberId = memberId,
            dayIndex = 1,
            dayTitle = "Day 1 • Push (Chest & Shoulders)",
            exerciseName = "Incline Dumbbell Press",
            sets = 3,
            reps = "10-12",
            completedSets = 0
        ),
        WorkoutExerciseEntity(
            memberId = memberId,
            dayIndex = 1,
            dayTitle = "Day 1 • Push (Chest & Shoulders)",
            exerciseName = "Overhead Dumbbell Shoulder Press",
            sets = 3,
            reps = "10-12",
            completedSets = 0
        ),
        WorkoutExerciseEntity(
            memberId = memberId,
            dayIndex = 1,
            dayTitle = "Day 1 • Push (Chest & Shoulders)",
            exerciseName = "Cable Rope Tricep Pushdown",
            sets = 3,
            reps = "12-15",
            completedSets = 0
        ),
        WorkoutExerciseEntity(
            memberId = memberId,
            dayIndex = 2,
            dayTitle = "Day 2 • Pull (Back & Biceps)",
            exerciseName = "Lat Pulldown (Wide Grip)",
            sets = 4,
            reps = "10-12",
            completedSets = 0
        ),
        WorkoutExerciseEntity(
            memberId = memberId,
            dayIndex = 2,
            dayTitle = "Day 2 • Pull (Back & Biceps)",
            exerciseName = "Seated Cable Row",
            sets = 3,
            reps = "10-12",
            completedSets = 0
        ),
        WorkoutExerciseEntity(
            memberId = memberId,
            dayIndex = 2,
            dayTitle = "Day 2 • Pull (Back & Biceps)",
            exerciseName = "EZ-Bar Bicep Curls",
            sets = 3,
            reps = "12",
            completedSets = 0
        )
    )

    private fun starterDietPlan(memberId: Long) = DietPlanEntity(
        memberId = memberId,
        planTitle = "Indian Lean Recomp Plan",
        goal = "Recomp",
        dietPreference = "Eggetarian",
        budgetTier = "Student Budget",
        totalCalories = 2280,
        totalProteinGrams = 132,
        updatedAtMillis = System.currentTimeMillis()
    )

    private fun starterMeals(memberId: Long) = listOf(
        DietMealEntity(
            memberId = memberId,
            mealOrder = 1,
            mealSlot = "Breakfast",
            foodItems = "1 bowl Kanda Poha with peanuts + 3 Boiled Eggs + 1 cup Masala Chai (low sugar)",
            calories = 510,
            proteinGrams = 28,
            carbsGrams = 54,
            fatsGrams = 19
        ),
        DietMealEntity(
            memberId = memberId,
            mealOrder = 2,
            mealSlot = "Lunch",
            foodItems = "2 Whole Wheat Rotis + 1 katori Toor Dal Tadka + 100g Paneer Bhurji + Cucumber Salad",
            calories = 690,
            proteinGrams = 38,
            carbsGrams = 72,
            fatsGrams = 25
        ),
        DietMealEntity(
            memberId = memberId,
            mealOrder = 3,
            mealSlot = "Pre-Workout Snack",
            foodItems = "50g Boiled Soya Chunks Stir-Fry with lemon & chaat masala + 1 Banana + Black Coffee",
            calories = 410,
            proteinGrams = 31,
            carbsGrams = 56,
            fatsGrams = 4
        ),
        DietMealEntity(
            memberId = memberId,
            mealOrder = 4,
            mealSlot = "Dinner",
            foodItems = "150g Boiled/Scrambled Egg Whites (4 whites + 1 whole) + 1.5 katori Moong Dal + 1 Roti + Curd",
            calories = 670,
            proteinGrams = 35,
            carbsGrams = 68,
            fatsGrams = 16
        )
    )
}
