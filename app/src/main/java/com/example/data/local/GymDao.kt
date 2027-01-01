package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface GymDao {

    @Query("SELECT * FROM user_accounts WHERE email = :normalizedEmail LIMIT 1")
    suspend fun getUserAccountByEmail(normalizedEmail: String): UserAccountEntity?

    @Query("SELECT * FROM user_accounts WHERE id = :userId LIMIT 1")
    fun observeUserAccountById(userId: Long): Flow<UserAccountEntity?>

    @Query("SELECT EXISTS(SELECT 1 FROM user_accounts WHERE isOwnerAccount = 1)")
    fun observeOwnerAccountExists(): Flow<Boolean>

    @Query("SELECT EXISTS(SELECT 1 FROM user_accounts WHERE isOwnerAccount = 1)")
    suspend fun ownerAccountExists(): Boolean

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUserAccount(account: UserAccountEntity): Long

    @Query("SELECT * FROM membership_rates ORDER BY CASE planType WHEN '1M' THEN 1 WHEN '3M' THEN 2 ELSE 3 END")
    fun observeMembershipRates(): Flow<List<MembershipRateEntity>>

    @Query("SELECT COUNT(*) FROM membership_rates")
    suspend fun getMembershipRateCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMembershipRates(rates: List<MembershipRateEntity>)

    @Query("UPDATE members SET customRateInr = NULL")
    suspend fun clearAllCustomMemberRates()

    @Query(
        "UPDATE members SET planType = :planType, customRateInr = :customRateInr, " +
            "startEpochDay = :startEpochDay, expiryEpochDay = :expiryEpochDay, " +
            "hasMembershipAccess = :hasMembershipAccess WHERE id = :memberId"
    )
    suspend fun updateMemberMembership(
        memberId: Long,
        planType: String,
        customRateInr: Int?,
        startEpochDay: Long,
        expiryEpochDay: Long,
        hasMembershipAccess: Boolean
    )

    @Transaction
    suspend fun updateGlobalRatesForAllMembers(rates: List<MembershipRateEntity>) {
        upsertMembershipRates(rates)
        clearAllCustomMemberRates()
    }

    @Query("SELECT * FROM members ORDER BY expiryEpochDay ASC, name ASC")
    fun observeAllMembers(): Flow<List<MemberEntity>>

    @Query("SELECT COUNT(*) FROM members")
    suspend fun getMemberCount(): Int

    @Query("SELECT * FROM members WHERE id = :memberId LIMIT 1")
    suspend fun getMemberById(memberId: Long): MemberEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: MemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<MemberEntity>): List<Long>

    @Query(
        "UPDATE members SET planType = :planType, startEpochDay = :startEpochDay, " +
            "expiryEpochDay = :newExpiryEpochDay, hasMembershipAccess = :hasMembershipAccess " +
            "WHERE id = :memberId"
    )
    suspend fun updateMemberRenewal(
        memberId: Long,
        planType: String,
        startEpochDay: Long,
        newExpiryEpochDay: Long,
        hasMembershipAccess: Boolean
    )

    @Query("UPDATE members SET lastCheckInMillis = :timestampMillis WHERE id = :memberId")
    suspend fun updateMemberLastCheckIn(memberId: Long, timestampMillis: Long)

    @Query("SELECT * FROM gym_status WHERE id = 1")
    fun observeGymStatus(): Flow<GymStatusEntity?>

    @Query("SELECT * FROM gym_status WHERE id = 1")
    suspend fun getGymStatus(): GymStatusEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGymStatus(status: GymStatusEntity)

    @Query(
        "UPDATE gym_status SET activeOccupancy = MIN(maxCapacity, activeOccupancy + 1), " +
            "todayCheckIns = todayCheckIns + 1 WHERE id = 1"
    )
    suspend fun incrementCheckIn()

    @Query(
        "SELECT * FROM workout_exercises WHERE memberId = :memberId " +
            "ORDER BY dayIndex ASC, id ASC"
    )
    fun observeExercisesForMember(memberId: Long): Flow<List<WorkoutExerciseEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercise(exercise: WorkoutExerciseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExercises(exercises: List<WorkoutExerciseEntity>)

    @Query("UPDATE workout_exercises SET completedSets = :completedSets WHERE id = :exerciseId")
    suspend fun updateCompletedSets(exerciseId: Long, completedSets: Int)

    @Query("DELETE FROM workout_exercises WHERE memberId = :memberId AND isAiGenerated = 1")
    suspend fun deleteAiExercisesForMember(memberId: Long)

    @Query("DELETE FROM workout_exercises WHERE id = :exerciseId")
    suspend fun deleteExerciseById(exerciseId: Long)

    @Query("SELECT * FROM diet_plans WHERE memberId = :memberId LIMIT 1")
    fun observeDietPlanForMember(memberId: Long): Flow<DietPlanEntity?>

    @Query("SELECT * FROM diet_meals WHERE memberId = :memberId ORDER BY mealOrder ASC")
    fun observeMealsForMember(memberId: Long): Flow<List<DietMealEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDietPlan(plan: DietPlanEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeals(meals: List<DietMealEntity>)

    @Query("DELETE FROM diet_meals WHERE memberId = :memberId")
    suspend fun deleteMealsForMember(memberId: Long)

    @Transaction
    suspend fun registerMemberWithStarterPlan(
        member: MemberEntity,
        starterExercises: List<WorkoutExerciseEntity>,
        starterDiet: DietPlanEntity,
        starterMeals: List<DietMealEntity>,
        accountBuilder: (Long) -> UserAccountEntity
    ): Long {
        val memberId = insertMember(member)
        insertExercises(starterExercises.map { it.copy(memberId = memberId) })
        upsertDietPlan(starterDiet.copy(memberId = memberId))
        insertMeals(starterMeals.map { it.copy(memberId = memberId) })
        return insertUserAccount(accountBuilder(memberId))
    }

    @Transaction
    suspend fun replaceActiveAiPlan(
        memberId: Long,
        newExercises: List<WorkoutExerciseEntity>,
        dietPlan: DietPlanEntity,
        meals: List<DietMealEntity>
    ) {
        deleteAiExercisesForMember(memberId)
        insertExercises(newExercises)
        upsertDietPlan(dietPlan)
        deleteMealsForMember(memberId)
        insertMeals(meals)
    }
}
