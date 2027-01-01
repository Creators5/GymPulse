package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val AUTHORIZED_OWNER_EMAIL = "creatoradda1164@gmail.com"

enum class UserRole(val label: String) {
    OWNER("Owner"),
    MEMBER("Member")
}

data class UserSessionUi(
    val uid: String,
    val email: String,
    val fullName: String,
    val canAccessOwner: Boolean
)

enum class MembershipStatus(val label: String) {
    ACTIVE("Active"),
    EXPIRING_SOON("Expiring in 3 days"),
    EXPIRED("Expired"),
    PAUSED("Paused by Owner"),
    NO_PLAN("Pending Owner Plan")
}

enum class MemberFilter(val label: String) {
    ALL("All"),
    ACTIVE("Active"),
    EXPIRING("Expiring"),
    EXPIRED("Expired"),
    PENDING("Pending Access")
}

enum class CrowdLevel(val label: String) {
    LOW("Low Crowd"),
    MODERATE("Moderate Crowd"),
    HIGH("Peak Crowd")
}

enum class AiFitnessGoal(val label: String) {
    FAT_LOSS("Fat Loss"),
    MUSCLE_GAIN("Muscle Gain"),
    RECOMP("Recomp")
}

enum class AiDietPreference(val label: String) {
    PURE_VEG("Pure Veg"),
    EGGETARIAN("Eggetarian"),
    NON_VEG("Non-Veg")
}

enum class AiBudgetTier(val label: String) {
    STUDENT("Student Budget"),
    STANDARD("Standard")
}

data class MembershipPlanRateUi(
    val planType: String,
    val label: String,
    val priceInr: Int
)

data class GymMemberUi(
    val uid: String,
    val email: String,
    val name: String,
    val phone: String,
    val planType: String,
    val effectiveRateInr: Int,
    val hasCustomRate: Boolean,
    val startEpochDay: Long,
    val expiryEpochDay: Long,
    val hasMembershipAccess: Boolean,
    val checkedInFloor: Boolean,
    val lastCheckInEpochDay: Long,
    val checkInCountToday: Int,
    val daysRemaining: Long,
    val status: MembershipStatus,
    val formattedStartDate: String,
    val formattedExpiry: String
) {
    val realMemberCode: String
        get() = "UID-${uid.take(6).uppercase()}"

    val hasAssignedPlan: Boolean
        get() = planType != "NONE"

    val isAccessActive: Boolean
        get() = hasMembershipAccess && hasAssignedPlan && daysRemaining >= 0L

    val clampedDaysRemaining: Long
        get() = if (hasAssignedPlan) maxOf(0L, daysRemaining) else 0L

    fun isCheckedInForDay(todayEpochDay: Long): Boolean =
        checkedInFloor && lastCheckInEpochDay == todayEpochDay && isAccessActive
}

data class GymStatusUi(
    val gymName: String,
    val gymBranch: String,
    val qrPayload: String,
    val activeOccupancy: Int,
    val maxCapacity: Int,
    val todayCheckIns: Int,
    val activityEpochDay: Long,
    val crowdLevel: CrowdLevel
)

data class WorkoutExerciseUi(
    val id: String,
    val memberUid: String,
    val dayIndex: Int,
    val dayTitle: String,
    val exerciseName: String,
    val sets: Int,
    val reps: String,
    val completedSets: Int,
    val aiGenerated: Boolean
) {
    val isFullyComplete: Boolean
        get() = completedSets >= sets
}

data class DietMealUi(
    val id: String,
    val mealOrder: Int,
    val mealSlot: String,
    val foodItems: String,
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatsGrams: Int
)

data class DietPlanUi(
    val memberUid: String,
    val planTitle: String,
    val goal: String,
    val dietPreference: String,
    val budgetTier: String,
    val totalCalories: Int,
    val totalProteinGrams: Int,
    val meals: List<DietMealUi>
)

data class AiPlanRequest(
    val weightKg: Int,
    val goal: AiFitnessGoal,
    val dietPreference: AiDietPreference,
    val budgetTier: AiBudgetTier,
    val customNotes: String = ""
)

data class AiCoachMessage(
    val id: String,
    val isFromUser: Boolean,
    val text: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class GeneratedExerciseItem(
    val name: String,
    val sets: Int,
    val reps: String
)

data class GeneratedWorkoutDay(
    val dayNumber: Int,
    val dayTitle: String,
    val exercises: List<GeneratedExerciseItem>
)

data class GeneratedMealItem(
    val mealSlot: String,
    val foodItems: String,
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatsGrams: Int
)

data class GeneratedFitnessPlan(
    val splitTitle: String,
    val weeklySplit: List<GeneratedWorkoutDay>,
    val dietSummary: String,
    val totalCalories: Int,
    val totalProteinGrams: Int,
    val meals: List<GeneratedMealItem>,
    val goal: AiFitnessGoal,
    val dietPreference: AiDietPreference,
    val budgetTier: AiBudgetTier
)

// --- FIRESTORE DATA MODELS (1:1 parity with firestore.rules) ---

@Keep
@IgnoreExtraProperties
data class FirestoreGymConfig(
    val gymName: String = "IronForge Fitness Club",
    val gymBranch: String = "Indiranagar, Bengaluru",
    val qrPayload: String = "GYMPULSE://CHECKIN/IRONFORGE-BLR-01",
    val maxCapacity: Long = 35L,
    val rate1M: Long = 1200L,
    val rate3M: Long = 3200L,
    val rate6M: Long = 5800L,
    val activeOccupancy: Long = 0L,
    val todayCheckIns: Long = 0L,
    val activityEpochDay: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreMemberDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val name: String = "",
    val phone: String = "",
    val planType: String = "NONE",
    val customRateInr: Long? = null,
    val startEpochDay: Long = 0L,
    val expiryEpochDay: Long = 0L,
    val hasMembershipAccess: Boolean = false,
    val checkedInFloor: Boolean = false,
    val lastCheckInMillis: Long = 0L,
    val lastCheckInEpochDay: Long = 0L,
    val checkInCountToday: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreExerciseDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayIndex: Long = 1L,
    val dayTitle: String = "",
    val exerciseName: String = "",
    val sets: Long = 3L,
    val reps: String = "10-12",
    val completedSets: Long = 0L,
    val aiGenerated: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreDietMetaDoc(
    val userId: String = "",
    val planTitle: String = "My Indian Diet Plan",
    val goal: String = "Recomp",
    val dietPreference: String = "Eggetarian",
    val budgetTier: String = "Student Budget",
    val totalCalories: Long = 0L,
    val totalProteinGrams: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreDietMealDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val mealOrder: Long = 1L,
    val mealSlot: String = "",
    val foodItems: String = "",
    val calories: Long = 0L,
    val proteinGrams: Long = 0L,
    val carbsGrams: Long = 0L,
    val fatsGrams: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
