package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "user_accounts",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val email: String,
    val fullName: String,
    val passwordHash: String,
    val passwordSalt: String,
    val isOwnerAccount: Boolean,
    val linkedMemberId: Long,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "membership_rates")
data class MembershipRateEntity(
    @PrimaryKey val planType: String,
    val label: String,
    val priceInr: Int
)

@Entity(tableName = "members")
data class MemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phone: String,
    val planType: String,
    val customRateInr: Int? = null,
    val startEpochDay: Long,
    val expiryEpochDay: Long,
    val hasMembershipAccess: Boolean = true,
    val lastCheckInMillis: Long? = null
)

@Entity(tableName = "gym_status")
data class GymStatusEntity(
    @PrimaryKey val id: Int = 1,
    val gymName: String,
    val gymBranch: String,
    val qrPayload: String,
    val activeOccupancy: Int,
    val maxCapacity: Int,
    val todayCheckIns: Int
)

@Entity(tableName = "workout_exercises")
data class WorkoutExerciseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long,
    val dayIndex: Int,
    val dayTitle: String,
    val exerciseName: String,
    val sets: Int,
    val reps: String,
    val completedSets: Int = 0,
    val isAiGenerated: Boolean = false
)

@Entity(tableName = "diet_plans")
data class DietPlanEntity(
    @PrimaryKey val memberId: Long,
    val planTitle: String,
    val goal: String,
    val dietPreference: String,
    val budgetTier: String,
    val totalCalories: Int,
    val totalProteinGrams: Int,
    val updatedAtMillis: Long
)

@Entity(tableName = "diet_meals")
data class DietMealEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val memberId: Long,
    val mealOrder: Int,
    val mealSlot: String,
    val foodItems: String,
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatsGrams: Int
)
