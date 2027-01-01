package com.example.data.repository

import com.example.ai.AiPlanGeneratorService
import com.example.data.local.PreferencesManager
import com.example.data.model.AUTHORIZED_OWNER_EMAIL
import com.example.data.model.AiCoachMessage
import com.example.data.model.AiPlanRequest
import com.example.data.model.CrowdLevel
import com.example.data.model.DietMealUi
import com.example.data.model.DietPlanUi
import com.example.data.model.FirestoreDietMealDoc
import com.example.data.model.FirestoreDietMetaDoc
import com.example.data.model.FirestoreExerciseDoc
import com.example.data.model.FirestoreGymConfig
import com.example.data.model.FirestoreMemberDoc
import com.example.data.model.GeneratedFitnessPlan
import com.example.data.model.GymMemberUi
import com.example.data.model.GymStatusUi
import com.example.data.model.MembershipPlanRateUi
import com.example.data.model.MembershipStatus
import com.example.data.model.UserRole
import com.example.data.model.UserSessionUi
import com.example.data.model.WorkoutExerciseUi
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

private const val COLLECTION_GYM_CONFIG = "gym_config"
private const val DOC_GYM_CONFIG_MAIN = "main"
private const val COLLECTION_MEMBERS = "members"
private const val SUBCOLLECTION_EXERCISES = "exercises"
private const val SUBCOLLECTION_DIET_META = "dietMeta"
private const val DOC_DIET_META_CURRENT = "current"
private const val SUBCOLLECTION_DIET_MEALS = "dietMeals"

class GymRepository(
    private val firestore: FirebaseFirestore,
    private val firebaseAuth: FirebaseAuth,
    private val preferencesManager: PreferencesManager,
    private val aiService: AiPlanGeneratorService
) {
    private val dateFormatter = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    val activeRoleFlow: Flow<UserRole> = preferencesManager.activeRoleFlow
    val selectedTargetMemberUidFlow: Flow<String> = preferencesManager.selectedTargetMemberUidFlow

    fun observeAuthSession(): Flow<UserSessionUi?> = callbackFlow {
        fun emitUser(user: FirebaseUser?) {
            if (user == null) {
                trySend(null)
            } else {
                val email = user.email.orEmpty().trim().lowercase(Locale.ENGLISH)
                val ownerAuthorized = user.isEmailVerified && email == AUTHORIZED_OWNER_EMAIL
                val displayName = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: email.substringBefore("@").replaceFirstChar {
                        if (it.isLowerCase()) it.titlecase(Locale.ENGLISH) else it.toString()
                    }.ifBlank { "GymPulse Athlete" }
                trySend(
                    UserSessionUi(
                        uid = user.uid,
                        email = email,
                        fullName = displayName,
                        canAccessOwner = ownerAuthorized
                    )
                )
            }
        }

        emitUser(firebaseAuth.currentUser)
        val listener = FirebaseAuth.AuthStateListener { auth ->
            emitUser(auth.currentUser)
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }

    private fun observeGymConfigDoc(): Flow<FirestoreGymConfig> = callbackFlow {
        if (firebaseAuth.currentUser == null) {
            trySend(FirestoreGymConfig())
            close()
            return@callbackFlow
        }
        val docRef = firestore.collection(COLLECTION_GYM_CONFIG).document(DOC_GYM_CONFIG_MAIN)
        val registration: ListenerRegistration = docRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(
                    error,
                    OperationType.GET,
                    "$COLLECTION_GYM_CONFIG/$DOC_GYM_CONFIG_MAIN"
                )
                trySend(FirestoreGymConfig())
                return@addSnapshotListener
            }
            val parsed = snapshot?.toObject(FirestoreGymConfig::class.java) ?: FirestoreGymConfig()
            trySend(parsed)
        }
        awaitClose { registration.remove() }
    }

    fun observeGymStatus(): Flow<GymStatusUi> = observeGymConfigDoc().map { cfg ->
        val today = currentEpochDay()
        val isSameDay = cfg.activityEpochDay == today
        val occupancy = if (isSameDay) cfg.activeOccupancy.toInt().coerceAtLeast(0) else 0
        val todayScans = if (isSameDay) cfg.todayCheckIns.toInt().coerceAtLeast(0) else 0
        val maxCap = cfg.maxCapacity.toInt().coerceAtLeast(1)
        val ratio = occupancy.toFloat() / maxCap
        val crowdLevel = when {
            ratio < 0.35f -> CrowdLevel.LOW
            ratio < 0.75f -> CrowdLevel.MODERATE
            else -> CrowdLevel.HIGH
        }
        GymStatusUi(
            gymName = cfg.gymName,
            gymBranch = cfg.gymBranch,
            qrPayload = cfg.qrPayload,
            activeOccupancy = occupancy,
            maxCapacity = maxCap,
            todayCheckIns = todayScans,
            activityEpochDay = if (isSameDay) cfg.activityEpochDay else today,
            crowdLevel = crowdLevel
        )
    }

    fun observeMembershipRates(): Flow<List<MembershipPlanRateUi>> = observeGymConfigDoc().map { cfg ->
        listOf(
            MembershipPlanRateUi("1M", "1 Month", cfg.rate1M.toInt().coerceAtLeast(100)),
            MembershipPlanRateUi("3M", "3 Months", cfg.rate3M.toInt().coerceAtLeast(100)),
            MembershipPlanRateUi("6M", "6 Months", cfg.rate6M.toInt().coerceAtLeast(100))
        )
    }

    fun observeAllMembersForOwner(): Flow<List<GymMemberUi>> {
        val rawMembersFlow = callbackFlow<List<FirestoreMemberDoc>> {
            val user = firebaseAuth.currentUser
            val isOwner = user != null &&
                user.isEmailVerified &&
                user.email.orEmpty().trim().lowercase(Locale.ENGLISH) == AUTHORIZED_OWNER_EMAIL
            if (!isOwner) {
                trySend(emptyList())
                close()
                return@callbackFlow
            }
            val registration = firestore.collection(COLLECTION_MEMBERS)
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, COLLECTION_MEMBERS)
                        close(error)
                        return@addSnapshotListener
                    }
                    val docs = snapshot?.documents.orEmpty()
                        .mapNotNull { doc ->
                            doc.toObject(FirestoreMemberDoc::class.java)?.copy(id = doc.id)
                        }
                    trySend(docs)
                }
            awaitClose { registration.remove() }
        }

        return combine(rawMembersFlow, observeMembershipRates()) { docs, rates ->
            val today = currentEpochDay()
            val rateMap = rates.associate { it.planType to it.priceInr }
            docs.map { doc ->
                val globalRate = rateMap[doc.planType] ?: defaultPriceForPlan(doc.planType)
                doc.toUi(today, globalRate)
            }
        }
    }

    sealed interface MemberProfileLoadState {
        data object Loading : MemberProfileLoadState
        data object NotRegistered : MemberProfileLoadState
        data class Registered(val member: GymMemberUi) : MemberProfileLoadState
    }

    fun observeSingleMemberLoadState(uid: String): Flow<MemberProfileLoadState> {
        if (uid.isBlank() || firebaseAuth.currentUser == null) {
            return flowOf(MemberProfileLoadState.NotRegistered)
        }
        val rawMemberFlow = callbackFlow<Pair<Boolean, FirestoreMemberDoc?>> {
            val registration = firestore.collection(COLLECTION_MEMBERS)
                .document(uid)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.GET, "$COLLECTION_MEMBERS/$uid")
                        close(error)
                        return@addSnapshotListener
                    }
                    val parsed = if (snapshot != null && snapshot.exists()) {
                        snapshot.toObject(FirestoreMemberDoc::class.java)?.copy(id = snapshot.id)
                    } else {
                        null
                    }
                    trySend(true to parsed)
                }
            awaitClose { registration.remove() }
        }

        return combine(rawMemberFlow, observeMembershipRates()) { (loaded, doc), rates ->
            if (!loaded) {
                MemberProfileLoadState.Loading
            } else if (doc == null) {
                MemberProfileLoadState.NotRegistered
            } else {
                val today = currentEpochDay()
                val rateMap = rates.associate { it.planType to it.priceInr }
                val globalRate = rateMap[doc.planType] ?: defaultPriceForPlan(doc.planType)
                MemberProfileLoadState.Registered(doc.toUi(today, globalRate))
            }
        }
    }

    fun observeExercisesForMember(memberUid: String): Flow<List<WorkoutExerciseUi>> {
        if (memberUid.isBlank() || firebaseAuth.currentUser == null) {
            return flowOf(emptyList())
        }
        return callbackFlow {
            val path = "$COLLECTION_MEMBERS/$memberUid/$SUBCOLLECTION_EXERCISES"
            val registration = firestore.collection(COLLECTION_MEMBERS)
                .document(memberUid)
                .collection(SUBCOLLECTION_EXERCISES)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        close(error)
                        return@addSnapshotListener
                    }
                    val list = snapshot?.documents.orEmpty().mapNotNull { doc ->
                        val parsed = doc.toObject(FirestoreExerciseDoc::class.java)
                        parsed?.let {
                            WorkoutExerciseUi(
                                id = doc.id,
                                memberUid = memberUid,
                                dayIndex = it.dayIndex.toInt().coerceIn(1, 7),
                                dayTitle = it.dayTitle,
                                exerciseName = it.exerciseName,
                                sets = it.sets.toInt().coerceIn(1, 10),
                                reps = it.reps,
                                completedSets = it.completedSets.toInt().coerceIn(0, it.sets.toInt().coerceIn(1, 10)),
                                aiGenerated = it.aiGenerated
                            )
                        }
                    }.sortedWith(compareBy({ it.dayIndex }, { it.exerciseName }))
                    trySend(list)
                }
            awaitClose { registration.remove() }
        }
    }

    fun observeDietPlanForMember(memberUid: String): Flow<DietPlanUi?> {
        if (memberUid.isBlank() || firebaseAuth.currentUser == null) {
            return flowOf(null)
        }
        val metaFlow = callbackFlow<FirestoreDietMetaDoc?> {
            val path = "$COLLECTION_MEMBERS/$memberUid/$SUBCOLLECTION_DIET_META/$DOC_DIET_META_CURRENT"
            val registration = firestore.collection(COLLECTION_MEMBERS)
                .document(memberUid)
                .collection(SUBCOLLECTION_DIET_META)
                .document(DOC_DIET_META_CURRENT)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.GET, path)
                        close(error)
                        return@addSnapshotListener
                    }
                    val parsed = if (snapshot != null && snapshot.exists()) {
                        snapshot.toObject(FirestoreDietMetaDoc::class.java)
                    } else {
                        null
                    }
                    trySend(parsed)
                }
            awaitClose { registration.remove() }
        }

        val mealsFlow = callbackFlow<List<DietMealUi>> {
            val path = "$COLLECTION_MEMBERS/$memberUid/$SUBCOLLECTION_DIET_MEALS"
            val registration = firestore.collection(COLLECTION_MEMBERS)
                .document(memberUid)
                .collection(SUBCOLLECTION_DIET_MEALS)
                .orderBy("mealOrder", Query.Direction.ASCENDING)
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, path)
                        close(error)
                        return@addSnapshotListener
                    }
                    val meals = snapshot?.documents.orEmpty().mapNotNull { doc ->
                        val parsed = doc.toObject(FirestoreDietMealDoc::class.java)
                        parsed?.let {
                            DietMealUi(
                                id = doc.id,
                                mealOrder = it.mealOrder.toInt(),
                                mealSlot = it.mealSlot,
                                foodItems = it.foodItems,
                                calories = it.calories.toInt(),
                                proteinGrams = it.proteinGrams.toInt(),
                                carbsGrams = it.carbsGrams.toInt(),
                                fatsGrams = it.fatsGrams.toInt()
                            )
                        }
                    }
                    trySend(meals)
                }
            awaitClose { registration.remove() }
        }

        return combine(metaFlow, mealsFlow) { meta, meals ->
            if (meta == null && meals.isEmpty()) {
                null
            } else {
                val computedCalories = meals.sumOf { it.calories }
                val computedProtein = meals.sumOf { it.proteinGrams }
                DietPlanUi(
                    memberUid = memberUid,
                    planTitle = meta?.planTitle ?: "My Indian Diet Plan",
                    goal = meta?.goal ?: "Recomp",
                    dietPreference = meta?.dietPreference ?: "Eggetarian",
                    budgetTier = meta?.budgetTier ?: "Student Budget",
                    totalCalories = computedCalories.takeIf { meals.isNotEmpty() } ?: (meta?.totalCalories?.toInt() ?: 0),
                    totalProteinGrams = computedProtein.takeIf { meals.isNotEmpty() } ?: (meta?.totalProteinGrams?.toInt() ?: 0),
                    meals = meals
                )
            }
        }
    }

    suspend fun ensureOwnerGymConfigInitialized() {
        val user = firebaseAuth.currentUser ?: return
        val email = user.email.orEmpty().trim().lowercase(Locale.ENGLISH)
        if (!user.isEmailVerified || email != AUTHORIZED_OWNER_EMAIL) return

        val docRef = firestore.collection(COLLECTION_GYM_CONFIG).document(DOC_GYM_CONFIG_MAIN)
        try {
            val snapshot = docRef.get().await()
            val today = currentEpochDay()
            if (!snapshot.exists()) {
                val payload = mapOf<String, Any>(
                    "gymName" to "IronForge Fitness Club",
                    "gymBranch" to "Indiranagar, Bengaluru",
                    "qrPayload" to "GYMPULSE://CHECKIN/IRONFORGE-BLR-01",
                    "maxCapacity" to 35L,
                    "rate1M" to 1200L,
                    "rate3M" to 3200L,
                    "rate6M" to 5800L,
                    "activeOccupancy" to 0L,
                    "todayCheckIns" to 0L,
                    "activityEpochDay" to today,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val storedDay = snapshot.getLong("activityEpochDay") ?: 0L
                if (storedDay != today) {
                    docRef.update(
                        mapOf(
                            "activeOccupancy" to 0L,
                            "todayCheckIns" to 0L,
                            "activityEpochDay" to today,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_GYM_CONFIG/$DOC_GYM_CONFIG_MAIN")
        }
    }

    suspend fun syncGymActivityFromRealMembers(members: List<GymMemberUi>) {
        val user = firebaseAuth.currentUser ?: return
        val email = user.email.orEmpty().trim().lowercase(Locale.ENGLISH)
        if (!user.isEmailVerified || email != AUTHORIZED_OWNER_EMAIL) return

        val docRef = firestore.collection(COLLECTION_GYM_CONFIG).document(DOC_GYM_CONFIG_MAIN)
        try {
            val snapshot = docRef.get().await()
            if (!snapshot.exists()) return
            val today = currentEpochDay()
            val maxCap = snapshot.getLong("maxCapacity") ?: 35L
            val realOccupancy = members.count { it.isCheckedInForDay(today) }.toLong().coerceIn(0L, maxCap)
            val realTodayScans = members.sumOf {
                if (it.lastCheckInEpochDay == today) it.checkInCountToday.toLong() else 0L
            }.coerceIn(0L, 10_000L)

            val currentOccupancy = snapshot.getLong("activeOccupancy") ?: -1L
            val currentScans = snapshot.getLong("todayCheckIns") ?: -1L
            val currentDay = snapshot.getLong("activityEpochDay") ?: -1L

            if (currentOccupancy != realOccupancy || currentScans != realTodayScans || currentDay != today) {
                docRef.update(
                    mapOf(
                        "activeOccupancy" to realOccupancy,
                        "todayCheckIns" to realTodayScans,
                        "activityEpochDay" to today,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_GYM_CONFIG/$DOC_GYM_CONFIG_MAIN")
        }
    }

    suspend fun registerMemberProfile(
        uid: String,
        email: String,
        fullName: String,
        phoneDigits: String
    ): Result<Unit> {
        val trimmedName = fullName.trim()
        val digits = phoneDigits.filter { it.isDigit() }
        if (trimmedName.length < 2) {
            return Result.failure(IllegalArgumentException("Enter your full name (at least 2 characters)."))
        }
        if (digits.length < 10) {
            return Result.failure(IllegalArgumentException("Enter a valid 10-digit mobile number."))
        }
        val normalizedEmail = email.trim().lowercase(Locale.ENGLISH)
        if (normalizedEmail.length < 5) {
            return Result.failure(IllegalArgumentException("Verified Google email is required."))
        }

        val formattedPhone = when {
            digits.length == 10 -> "+91 ${digits.substring(0, 5)} ${digits.substring(5)}"
            digits.startsWith("91") && digits.length == 12 ->
                "+91 ${digits.substring(2, 7)} ${digits.substring(7)}"
            else -> "+$digits"
        }.take(24)

        val today = currentEpochDay()
        val memberPayload = mapOf<String, Any>(
            "userId" to uid,
            "email" to normalizedEmail.take(120),
            "name" to trimmedName.take(60),
            "phone" to formattedPhone,
            "planType" to "NONE",
            "startEpochDay" to today,
            "expiryEpochDay" to (today - 1L).coerceAtLeast(0L),
            "hasMembershipAccess" to false,
            "checkedInFloor" to false,
            "lastCheckInMillis" to 0L,
            "lastCheckInEpochDay" to 0L,
            "checkInCountToday" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        return try {
            val memberRef = firestore.collection(COLLECTION_MEMBERS).document(uid)
            val existing = memberRef.get().await()
            if (!existing.exists()) {
                val batch = firestore.batch()
                batch.set(memberRef, memberPayload)

                val metaRef = memberRef.collection(SUBCOLLECTION_DIET_META).document(DOC_DIET_META_CURRENT)
                batch.set(
                    metaRef,
                    mapOf<String, Any>(
                        "userId" to uid,
                        "planTitle" to "My Indian Diet Plan",
                        "goal" to "Recomp",
                        "dietPreference" to "Eggetarian",
                        "budgetTier" to "Student Budget",
                        "totalCalories" to 0L,
                        "totalProteinGrams" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$COLLECTION_MEMBERS/$uid")
            Result.failure(e)
        }
    }

    suspend fun setActiveRole(role: UserRole) {
        preferencesManager.setActiveRole(role)
    }

    suspend fun setSelectedTargetMemberUid(memberUid: String) {
        preferencesManager.setSelectedTargetMemberUid(memberUid)
    }

    suspend fun updateGlobalRatesForAllMembers(
        rate1M: Int,
        rate3M: Int,
        rate6M: Int
    ): Result<Unit> {
        val r1 = rate1M.coerceIn(100, 100_000).toLong()
        val r3 = rate3M.coerceIn(100, 100_000).toLong()
        val r6 = rate6M.coerceIn(100, 100_000).toLong()
        val docRef = firestore.collection(COLLECTION_GYM_CONFIG).document(DOC_GYM_CONFIG_MAIN)
        return try {
            ensureOwnerGymConfigInitialized()
            val batch = firestore.batch()
            batch.update(
                docRef,
                mapOf(
                    "rate1M" to r1,
                    "rate3M" to r3,
                    "rate6M" to r6,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            // Clear per-member custom rate overrides so the new global rates apply across all members
            val memberDocs = firestore.collection(COLLECTION_MEMBERS).get().await()
            memberDocs.documents.forEach { memberDoc ->
                if (memberDoc.contains("customRateInr")) {
                    batch.update(
                        memberDoc.reference,
                        mapOf(
                            "customRateInr" to FieldValue.delete(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_GYM_CONFIG/$DOC_GYM_CONFIG_MAIN")
            Result.failure(e)
        }
    }

    suspend fun updateMemberMembership(
        memberUid: String,
        planType: String,
        customRateInr: Int?,
        startEpochDay: Long,
        expiryEpochDay: Long,
        hasMembershipAccess: Boolean
    ): Result<Unit> {
        val memberRef = firestore.collection(COLLECTION_MEMBERS).document(memberUid)
        return try {
            ensureOwnerGymConfigInitialized()
            val today = currentEpochDay()
            val snapshot = memberRef.get().await()
            val wasCheckedInToday = snapshot.getBoolean("checkedInFloor") == true &&
                (snapshot.getLong("lastCheckInEpochDay") ?: 0L) == today

            val updateMap = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val willLoseAccess = planType == "NONE" || !hasMembershipAccess || expiryEpochDay < today

            if (planType == "NONE") {
                updateMap["planType"] = "NONE"
                updateMap["customRateInr"] = FieldValue.delete()
                updateMap["startEpochDay"] = today
                updateMap["expiryEpochDay"] = (today - 1L).coerceAtLeast(0L)
                updateMap["hasMembershipAccess"] = false
                updateMap["checkedInFloor"] = false
            } else {
                val safeStart = startEpochDay.coerceIn(0L, 100_000L)
                val safeExpiry = maxOf(safeStart, expiryEpochDay).coerceIn(0L, 100_000L)
                updateMap["planType"] = planType
                updateMap["customRateInr"] = if (customRateInr != null) {
                    customRateInr.coerceIn(100, 100_000).toLong()
                } else {
                    FieldValue.delete()
                }
                updateMap["startEpochDay"] = safeStart
                updateMap["expiryEpochDay"] = safeExpiry
                updateMap["hasMembershipAccess"] = hasMembershipAccess
                if (willLoseAccess) {
                    updateMap["checkedInFloor"] = false
                }
            }

            val batch = firestore.batch()
            batch.update(memberRef, updateMap)

            if (wasCheckedInToday && willLoseAccess) {
                val configRef = firestore.collection(COLLECTION_GYM_CONFIG).document(DOC_GYM_CONFIG_MAIN)
                val configSnap = configRef.get().await()
                if (configSnap.exists()) {
                    val currentDay = configSnap.getLong("activityEpochDay") ?: 0L
                    val currentOcc = if (currentDay == today) configSnap.getLong("activeOccupancy") ?: 0L else 0L
                    val currentScans = if (currentDay == today) configSnap.getLong("todayCheckIns") ?: 0L else 0L
                    batch.update(
                        configRef,
                        mapOf(
                            "activeOccupancy" to (currentOcc - 1L).coerceAtLeast(0L),
                            "todayCheckIns" to currentScans,
                            "activityEpochDay" to today,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_MEMBERS/$memberUid")
            Result.failure(e)
        }
    }

    suspend fun renewMemberByDuration(memberUid: String, months: Int): Result<Unit> {
        val memberRef = firestore.collection(COLLECTION_MEMBERS).document(memberUid)
        return try {
            val snap = memberRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Member profile not found."))
            }
            val currentPlan = snap.getString("planType") ?: "NONE"
            val currentStart = snap.getLong("startEpochDay") ?: currentEpochDay()
            val currentExpiry = snap.getLong("expiryEpochDay") ?: (currentEpochDay() - 1L)
            val customRate = snap.getLong("customRateInr")?.toInt()
            val today = currentEpochDay()
            val addedDays = when (months) {
                6 -> 180L
                3 -> 90L
                else -> 30L
            }
            val wasUnassignedOrExpired = currentPlan == "NONE" || currentExpiry < today
            val newStart = if (wasUnassignedOrExpired) today else currentStart
            val baseExpiry = if (wasUnassignedOrExpired) today else currentExpiry
            val targetPlan = when {
                months == 6 -> "6M"
                months == 3 -> "3M"
                currentPlan == "NONE" -> "1M"
                else -> currentPlan
            }
            updateMemberMembership(
                memberUid = memberUid,
                planType = targetPlan,
                customRateInr = customRate,
                startEpochDay = newStart,
                expiryEpochDay = baseExpiry + addedDays,
                hasMembershipAccess = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_MEMBERS/$memberUid")
            Result.failure(e)
        }
    }

    suspend fun removeMemberCompletely(memberUid: String): Result<Unit> {
        val memberRef = firestore.collection(COLLECTION_MEMBERS).document(memberUid)
        return try {
            val today = currentEpochDay()
            val memberSnap = memberRef.get().await()
            val wasOnFloorToday = memberSnap.exists() &&
                memberSnap.getBoolean("checkedInFloor") == true &&
                (memberSnap.getLong("lastCheckInEpochDay") ?: 0L) == today

            val exerciseDocs = memberRef.collection(SUBCOLLECTION_EXERCISES).get().await().documents
            val mealDocs = memberRef.collection(SUBCOLLECTION_DIET_MEALS).get().await().documents
            val metaDocs = memberRef.collection(SUBCOLLECTION_DIET_META).get().await().documents

            val allRefs = buildList {
                exerciseDocs.forEach { add(it.reference) }
                mealDocs.forEach { add(it.reference) }
                metaDocs.forEach { add(it.reference) }
                add(memberRef)
            }

            allRefs.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { ref -> batch.delete(ref) }
                batch.commit().await()
            }

            if (wasOnFloorToday) {
                val configRef = firestore.collection(COLLECTION_GYM_CONFIG).document(DOC_GYM_CONFIG_MAIN)
                val cfgSnap = configRef.get().await()
                if (cfgSnap.exists()) {
                    val cfgDay = cfgSnap.getLong("activityEpochDay") ?: 0L
                    val currentOcc = if (cfgDay == today) cfgSnap.getLong("activeOccupancy") ?: 0L else 0L
                    val currentScans = if (cfgDay == today) cfgSnap.getLong("todayCheckIns") ?: 0L else 0L
                    configRef.update(
                        mapOf(
                            "activeOccupancy" to (currentOcc - 1L).coerceAtLeast(0L),
                            "todayCheckIns" to currentScans,
                            "activityEpochDay" to today,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$COLLECTION_MEMBERS/$memberUid")
            Result.failure(e)
        }
    }

    suspend fun toggleRealMemberCheckInOut(
        memberUid: String,
        isOwnerOverride: Boolean = false
    ): Result<Boolean> {
        val memberRef = firestore.collection(COLLECTION_MEMBERS).document(memberUid)
        val configRef = firestore.collection(COLLECTION_GYM_CONFIG).document(DOC_GYM_CONFIG_MAIN)
        return try {
            if (isOwnerOverride) {
                ensureOwnerGymConfigInitialized()
            }
            val today = currentEpochDay()
            val memberSnap = memberRef.get().await()
            if (!memberSnap.exists()) {
                return Result.failure(IllegalStateException("Member profile does not exist yet."))
            }

            val currentlyCheckedInToday = memberSnap.getBoolean("checkedInFloor") == true &&
                (memberSnap.getLong("lastCheckInEpochDay") ?: 0L) == today
            val checkingInNow = !currentlyCheckedInToday

            if (checkingInNow && !isOwnerOverride) {
                val hasAccess = memberSnap.getBoolean("hasMembershipAccess") == true
                val planType = memberSnap.getString("planType") ?: "NONE"
                val expiryDay = memberSnap.getLong("expiryEpochDay") ?: -1L
                if (!hasAccess || planType == "NONE" || expiryDay < today) {
                    return Result.failure(
                        IllegalStateException("Active owner-granted membership required for QR floor check-in.")
                    )
                }
            }

            val previousMemberDay = memberSnap.getLong("lastCheckInEpochDay") ?: 0L
            val previousMemberCountToday = if (previousMemberDay == today) {
                memberSnap.getLong("checkInCountToday") ?: 0L
            } else {
                0L
            }

            val batch = firestore.batch()
            if (checkingInNow) {
                batch.update(
                    memberRef,
                    mapOf(
                        "checkedInFloor" to true,
                        "lastCheckInMillis" to System.currentTimeMillis(),
                        "lastCheckInEpochDay" to today,
                        "checkInCountToday" to (previousMemberCountToday + 1L).coerceAtMost(500L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    memberRef,
                    mapOf(
                        "checkedInFloor" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val cfgSnap = configRef.get().await()
            if (cfgSnap.exists()) {
                val cfgDay = cfgSnap.getLong("activityEpochDay") ?: 0L
                val maxCap = cfgSnap.getLong("maxCapacity") ?: 35L
                val baseOcc = if (cfgDay == today) cfgSnap.getLong("activeOccupancy") ?: 0L else 0L
                val baseScans = if (cfgDay == today) cfgSnap.getLong("todayCheckIns") ?: 0L else 0L
                val nextOcc = if (checkingInNow) {
                    (baseOcc + 1L).coerceIn(0L, maxCap)
                } else {
                    (baseOcc - 1L).coerceIn(0L, maxCap)
                }
                val nextScans = if (checkingInNow) {
                    (baseScans + 1L).coerceAtMost(10_000L)
                } else {
                    baseScans.coerceIn(0L, 10_000L)
                }
                batch.update(
                    configRef,
                    mapOf(
                        "activeOccupancy" to nextOcc,
                        "todayCheckIns" to nextScans,
                        "activityEpochDay" to today,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(checkingInNow)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_MEMBERS/$memberUid")
            Result.failure(e)
        }
    }

    suspend fun checkOutMemberDirect(
        memberUid: String,
        isOwnerOverride: Boolean = false
    ): Result<Boolean> {
        val memberRef = firestore.collection(COLLECTION_MEMBERS).document(memberUid)
        val configRef = firestore.collection(COLLECTION_GYM_CONFIG).document(DOC_GYM_CONFIG_MAIN)
        return try {
            val today = currentEpochDay()
            val memberSnap = memberRef.get().await()
            if (!memberSnap.exists()) {
                return Result.failure(IllegalStateException("Member profile not found."))
            }
            val wasCheckedIn = memberSnap.getBoolean("checkedInFloor") == true
            val wasCheckedInToday = wasCheckedIn &&
                (memberSnap.getLong("lastCheckInEpochDay") ?: 0L) == today

            if (!wasCheckedIn) {
                return Result.success(false)
            }

            if (!isOwnerOverride) {
                val hasAccess = memberSnap.getBoolean("hasMembershipAccess") == true
                val planType = memberSnap.getString("planType") ?: "NONE"
                if (!hasAccess || planType == "NONE") {
                    return Result.failure(
                        IllegalStateException("Only the Gym Owner or an active member can update check-out status.")
                    )
                }
            }

            val batch = firestore.batch()
            batch.update(
                memberRef,
                mapOf(
                    "checkedInFloor" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (wasCheckedInToday) {
                val cfgSnap = configRef.get().await()
                if (cfgSnap.exists()) {
                    val cfgDay = cfgSnap.getLong("activityEpochDay") ?: 0L
                    val baseOcc = if (cfgDay == today) cfgSnap.getLong("activeOccupancy") ?: 0L else 0L
                    val baseScans = if (cfgDay == today) cfgSnap.getLong("todayCheckIns") ?: 0L else 0L
                    batch.update(
                        configRef,
                        mapOf(
                            "activeOccupancy" to (baseOcc - 1L).coerceAtLeast(0L),
                            "todayCheckIns" to baseScans.coerceIn(0L, 10_000L),
                            "activityEpochDay" to today,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "$COLLECTION_MEMBERS/$memberUid")
            Result.failure(e)
        }
    }

    suspend fun checkOutAllMembersOnFloor(): Result<Int> {
        return try {
            ensureOwnerGymConfigInitialized()
            val today = currentEpochDay()
            val docs = firestore.collection(COLLECTION_MEMBERS).get().await().documents
            val onFloorDocs = docs.filter { it.getBoolean("checkedInFloor") == true }
            val checkedOutTodayCount = onFloorDocs.count {
                (it.getLong("lastCheckInEpochDay") ?: 0L) == today
            }

            val configRef = firestore.collection(COLLECTION_GYM_CONFIG).document(DOC_GYM_CONFIG_MAIN)
            val cfgSnap = configRef.get().await()
            val baseScans = if (cfgSnap.exists() && (cfgSnap.getLong("activityEpochDay") ?: 0L) == today) {
                cfgSnap.getLong("todayCheckIns") ?: 0L
            } else {
                0L
            }

            onFloorDocs.chunked(350).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc ->
                    batch.update(
                        doc.reference,
                        mapOf(
                            "checkedInFloor" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
            }

            if (cfgSnap.exists()) {
                configRef.update(
                    mapOf(
                        "activeOccupancy" to 0L,
                        "todayCheckIns" to baseScans.coerceIn(0L, 10_000L),
                        "activityEpochDay" to today,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(checkedOutTodayCount.coerceAtLeast(onFloorDocs.size))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, COLLECTION_MEMBERS)
            Result.failure(e)
        }
    }

    suspend fun quickAssignMemberPlan(memberUid: String, planType: String): Result<Unit> {
        val durationDays = when (planType) {
            "6M" -> 180L
            "3M" -> 90L
            else -> 30L
        }
        val normalizedPlan = when (planType) {
            "6M", "3M" -> planType
            else -> "1M"
        }
        val today = currentEpochDay()
        return updateMemberMembership(
            memberUid = memberUid,
            planType = normalizedPlan,
            customRateInr = null,
            startEpochDay = today,
            expiryEpochDay = today + durationDays,
            hasMembershipAccess = true
        )
    }

    suspend fun upsertExercise(
        memberUid: String,
        exerciseId: String?,
        dayIndex: Int,
        dayTitle: String,
        exerciseName: String,
        sets: Int,
        reps: String,
        aiGenerated: Boolean,
        existingCompletedSets: Int = 0
    ): Result<Unit> {
        val cleanName = exerciseName.trim()
        val cleanTitle = dayTitle.trim()
        val cleanReps = reps.trim()
        if (cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("Exercise name must be at least 2 characters."))
        }
        if (cleanTitle.length < 2) {
            return Result.failure(IllegalArgumentException("Day title must be at least 2 characters."))
        }
        if (cleanReps.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter target reps (e.g., 10-12)."))
        }

        val safeDayIndex = dayIndex.coerceIn(1, 7).toLong()
        val safeSets = sets.coerceIn(1, 10)
        val safeCompleted = existingCompletedSets.coerceIn(0, safeSets).toLong()

        val colRef = firestore.collection(COLLECTION_MEMBERS)
            .document(memberUid)
            .collection(SUBCOLLECTION_EXERCISES)

        return try {
            if (exerciseId.isNullOrBlank()) {
                val docRef = colRef.document()
                val payload = mapOf<String, Any>(
                    "userId" to memberUid,
                    "dayIndex" to safeDayIndex,
                    "dayTitle" to cleanTitle.take(80),
                    "exerciseName" to cleanName.take(80),
                    "sets" to safeSets.toLong(),
                    "reps" to cleanReps.take(30),
                    "completedSets" to 0L,
                    "aiGenerated" to aiGenerated,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = colRef.document(exerciseId)
                val payload = mapOf<String, Any>(
                    "dayIndex" to safeDayIndex,
                    "dayTitle" to cleanTitle.take(80),
                    "exerciseName" to cleanName.take(80),
                    "sets" to safeSets.toLong(),
                    "reps" to cleanReps.take(30),
                    "completedSets" to safeCompleted,
                    "aiGenerated" to aiGenerated,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_MEMBERS/$memberUid/$SUBCOLLECTION_EXERCISES")
            Result.failure(e)
        }
    }

    suspend fun toggleExerciseSet(exercise: WorkoutExerciseUi, setIndex: Int): Result<Unit> {
        val targetCompleted = if (setIndex < exercise.completedSets) {
            setIndex
        } else {
            setIndex + 1
        }.coerceIn(0, exercise.sets).toLong()

        val docRef = firestore.collection(COLLECTION_MEMBERS)
            .document(exercise.memberUid)
            .collection(SUBCOLLECTION_EXERCISES)
            .document(exercise.id)

        return try {
            docRef.update(
                mapOf(
                    "completedSets" to targetCompleted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                OperationType.UPDATE,
                "$COLLECTION_MEMBERS/${exercise.memberUid}/$SUBCOLLECTION_EXERCISES/${exercise.id}"
            )
            Result.failure(e)
        }
    }

    suspend fun deleteExercise(memberUid: String, exerciseId: String): Result<Unit> {
        val docRef = firestore.collection(COLLECTION_MEMBERS)
            .document(memberUid)
            .collection(SUBCOLLECTION_EXERCISES)
            .document(exerciseId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                OperationType.DELETE,
                "$COLLECTION_MEMBERS/$memberUid/$SUBCOLLECTION_EXERCISES/$exerciseId"
            )
            Result.failure(e)
        }
    }

    suspend fun upsertMeal(
        memberUid: String,
        mealId: String?,
        mealSlot: String,
        foodItems: String,
        calories: Int,
        proteinGrams: Int,
        carbsGrams: Int,
        fatsGrams: Int,
        existingDietPlan: DietPlanUi?
    ): Result<Unit> {
        val cleanSlot = mealSlot.trim()
        val cleanFoods = foodItems.trim()
        if (cleanSlot.length < 2) {
            return Result.failure(IllegalArgumentException("Enter a meal slot (e.g., Breakfast, Lunch, Dinner)."))
        }
        if (cleanFoods.length < 2) {
            return Result.failure(IllegalArgumentException("Enter food items and portions."))
        }

        val safeCal = calories.coerceIn(0, 5000)
        val safeP = proteinGrams.coerceIn(0, 400)
        val safeC = carbsGrams.coerceIn(0, 800)
        val safeF = fatsGrams.coerceIn(0, 300)

        val memberRef = firestore.collection(COLLECTION_MEMBERS).document(memberUid)
        val mealsCol = memberRef.collection(SUBCOLLECTION_DIET_MEALS)
        val metaRef = memberRef.collection(SUBCOLLECTION_DIET_META).document(DOC_DIET_META_CURRENT)

        return try {
            val existingMeals = existingDietPlan?.meals.orEmpty()
            val nextOrder = existingMeals.firstOrNull { it.id == mealId }?.mealOrder
                ?: ((existingMeals.maxOfOrNull { it.mealOrder } ?: 0) + 1).coerceIn(1, 50)

            val updatedMealsPreview = if (mealId.isNullOrBlank()) {
                existingMeals + DietMealUi("new", nextOrder, cleanSlot, cleanFoods, safeCal, safeP, safeC, safeF)
            } else {
                existingMeals.map {
                    if (it.id == mealId) {
                        it.copy(
                            mealSlot = cleanSlot,
                            foodItems = cleanFoods,
                            calories = safeCal,
                            proteinGrams = safeP,
                            carbsGrams = safeC,
                            fatsGrams = safeF
                        )
                    } else {
                        it
                    }
                }
            }
            val totalCal = updatedMealsPreview.sumOf { it.calories }.coerceIn(0, 20_000).toLong()
            val totalProt = updatedMealsPreview.sumOf { it.proteinGrams }.coerceIn(0, 1000).toLong()

            val metaSnap = metaRef.get().await()
            val batch = firestore.batch()
            if (mealId.isNullOrBlank()) {
                val newMealRef = mealsCol.document()
                batch.set(
                    newMealRef,
                    mapOf<String, Any>(
                        "userId" to memberUid,
                        "mealOrder" to nextOrder.toLong(),
                        "mealSlot" to cleanSlot.take(40),
                        "foodItems" to cleanFoods.take(400),
                        "calories" to safeCal.toLong(),
                        "proteinGrams" to safeP.toLong(),
                        "carbsGrams" to safeC.toLong(),
                        "fatsGrams" to safeF.toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    mealsCol.document(mealId),
                    mapOf<String, Any>(
                        "mealOrder" to nextOrder.toLong(),
                        "mealSlot" to cleanSlot.take(40),
                        "foodItems" to cleanFoods.take(400),
                        "calories" to safeCal.toLong(),
                        "proteinGrams" to safeP.toLong(),
                        "carbsGrams" to safeC.toLong(),
                        "fatsGrams" to safeF.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (metaSnap.exists()) {
                batch.update(
                    metaRef,
                    mapOf(
                        "totalCalories" to totalCal,
                        "totalProteinGrams" to totalProt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    metaRef,
                    mapOf<String, Any>(
                        "userId" to memberUid,
                        "planTitle" to (existingDietPlan?.planTitle ?: "Custom Indian Diet Plan"),
                        "goal" to (existingDietPlan?.goal ?: "Recomp"),
                        "dietPreference" to (existingDietPlan?.dietPreference ?: "Eggetarian"),
                        "budgetTier" to (existingDietPlan?.budgetTier ?: "Student Budget"),
                        "totalCalories" to totalCal,
                        "totalProteinGrams" to totalProt,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_MEMBERS/$memberUid/$SUBCOLLECTION_DIET_MEALS")
            Result.failure(e)
        }
    }

    suspend fun deleteMeal(
        memberUid: String,
        mealId: String,
        existingDietPlan: DietPlanUi?
    ): Result<Unit> {
        val memberRef = firestore.collection(COLLECTION_MEMBERS).document(memberUid)
        val mealRef = memberRef.collection(SUBCOLLECTION_DIET_MEALS).document(mealId)
        val metaRef = memberRef.collection(SUBCOLLECTION_DIET_META).document(DOC_DIET_META_CURRENT)
        return try {
            val remaining = existingDietPlan?.meals.orEmpty().filterNot { it.id == mealId }
            val totalCal = remaining.sumOf { it.calories }.coerceIn(0, 20_000).toLong()
            val totalProt = remaining.sumOf { it.proteinGrams }.coerceIn(0, 1000).toLong()
            val metaSnap = metaRef.get().await()

            val batch = firestore.batch()
            batch.delete(mealRef)
            if (metaSnap.exists()) {
                batch.update(
                    metaRef,
                    mapOf(
                        "totalCalories" to totalCal,
                        "totalProteinGrams" to totalProt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "$COLLECTION_MEMBERS/$memberUid/$SUBCOLLECTION_DIET_MEALS/$mealId")
            Result.failure(e)
        }
    }

    suspend fun generateAiFitnessPlan(
        request: AiPlanRequest,
        onPartialProgress: (Int) -> Unit = {}
    ): GeneratedFitnessPlan {
        return aiService.generatePlan(request, onPartialProgress)
    }

    suspend fun streamAiCoachReply(
        userMessage: String,
        memberContextSummary: String,
        history: List<AiCoachMessage>,
        onStreamingText: (String) -> Unit
    ): String {
        return aiService.streamCoachReply(
            userMessage = userMessage,
            memberContextSummary = memberContextSummary,
            history = history,
            onStreamingText = onStreamingText
        )
    }

    suspend fun saveGeneratedPlanToMember(
        memberUid: String,
        plan: GeneratedFitnessPlan
    ): Result<Unit> {
        val memberRef = firestore.collection(COLLECTION_MEMBERS).document(memberUid)
        return try {
            val oldExercises = memberRef.collection(SUBCOLLECTION_EXERCISES).get().await().documents
            val oldMeals = memberRef.collection(SUBCOLLECTION_DIET_MEALS).get().await().documents
            val metaRef = memberRef.collection(SUBCOLLECTION_DIET_META).document(DOC_DIET_META_CURRENT)
            val metaSnap = metaRef.get().await()

            val batch = firestore.batch()
            oldExercises.forEach { batch.delete(it.reference) }
            oldMeals.forEach { batch.delete(it.reference) }

            plan.weeklySplit.forEach { day ->
                val dayTitle = "Day ${day.dayNumber} • ${day.dayTitle}".take(80)
                day.exercises.forEach { ex ->
                    val exRef = memberRef.collection(SUBCOLLECTION_EXERCISES).document()
                    batch.set(
                        exRef,
                        mapOf<String, Any>(
                            "userId" to memberUid,
                            "dayIndex" to day.dayNumber.coerceIn(1, 7).toLong(),
                            "dayTitle" to dayTitle,
                            "exerciseName" to ex.name.take(80),
                            "sets" to ex.sets.coerceIn(1, 10).toLong(),
                            "reps" to ex.reps.take(30),
                            "completedSets" to 0L,
                            "aiGenerated" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }

            plan.meals.forEachIndexed { idx, meal ->
                val mealRef = memberRef.collection(SUBCOLLECTION_DIET_MEALS).document()
                batch.set(
                    mealRef,
                    mapOf<String, Any>(
                        "userId" to memberUid,
                        "mealOrder" to (idx + 1).coerceIn(1, 50).toLong(),
                        "mealSlot" to meal.mealSlot.take(40),
                        "foodItems" to meal.foodItems.take(400),
                        "calories" to meal.calories.coerceIn(0, 5000).toLong(),
                        "proteinGrams" to meal.proteinGrams.coerceIn(0, 400).toLong(),
                        "carbsGrams" to meal.carbsGrams.coerceIn(0, 800).toLong(),
                        "fatsGrams" to meal.fatsGrams.coerceIn(0, 300).toLong(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val metaPayload = mutableMapOf<String, Any>(
                "userId" to memberUid,
                "planTitle" to plan.splitTitle.take(100),
                "goal" to plan.goal.label.take(40),
                "dietPreference" to plan.dietPreference.label.take(40),
                "budgetTier" to plan.budgetTier.label.take(40),
                "totalCalories" to plan.totalCalories.coerceIn(0, 20_000).toLong(),
                "totalProteinGrams" to plan.totalProteinGrams.coerceIn(0, 1000).toLong(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (metaSnap.exists()) {
                metaPayload.remove("userId")
                batch.update(metaRef, metaPayload)
            } else {
                metaPayload["createdAt"] = FieldValue.serverTimestamp()
                batch.set(metaRef, metaPayload)
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COLLECTION_MEMBERS/$memberUid")
            Result.failure(e)
        }
    }

    private fun FirestoreMemberDoc.toUi(todayEpochDay: Long, globalRateInr: Int): GymMemberUi {
        val uid = userId.ifBlank { id }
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
            uid = uid,
            email = email,
            name = name,
            phone = phone,
            planType = planType,
            effectiveRateInr = if (!hasPlan) 0 else (customRateInr?.toInt() ?: globalRateInr),
            hasCustomRate = hasPlan && customRateInr != null,
            startEpochDay = startEpochDay,
            expiryEpochDay = expiryEpochDay,
            hasMembershipAccess = hasMembershipAccess && hasPlan,
            checkedInFloor = checkedInFloor,
            lastCheckInEpochDay = lastCheckInEpochDay,
            checkInCountToday = if (lastCheckInEpochDay == todayEpochDay) checkInCountToday.toInt() else 0,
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

    fun currentEpochDay(): Long {
        val cal = Calendar.getInstance()
        val offsetMillis = cal.timeZone.getOffset(cal.timeInMillis)
        return TimeUnit.MILLISECONDS.toDays(cal.timeInMillis + offsetMillis)
    }

    private fun defaultPriceForPlan(planType: String): Int = when (planType) {
        "6M" -> 5800
        "3M" -> 3200
        "1M" -> 1200
        else -> 0
    }
}
