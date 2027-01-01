package com.example.data.model

const val AUTHORIZED_OWNER_EMAIL = "creatoradda1164@gmail.com"

enum class UserRole(val label: String) {
    OWNER("Owner"),
    MEMBER("Member")
}

enum class AuthPortal(val label: String) {
    MEMBER("Member Portal"),
    OWNER("Owner Portal")
}

enum class AuthMode(val label: String) {
    LOGIN("Login"),
    SIGN_UP("Sign Up")
}

data class UserSessionUi(
    val userId: Long,
    val email: String,
    val fullName: String,
    val canAccessOwner: Boolean,
    val linkedMemberId: Long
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
    val id: Long,
    val name: String,
    val phone: String,
    val planType: String,
    val effectiveRateInr: Int,
    val hasCustomRate: Boolean,
    val startEpochDay: Long,
    val expiryEpochDay: Long,
    val hasMembershipAccess: Boolean,
    val daysRemaining: Long,
    val status: MembershipStatus,
    val formattedStartDate: String,
    val formattedExpiry: String
) {
    val hasAssignedPlan: Boolean get() = planType != "NONE"
    val isAccessActive: Boolean get() = hasMembershipAccess && hasAssignedPlan && daysRemaining >= 0L
    val clampedDaysRemaining: Long get() = if (hasAssignedPlan) maxOf(0L, daysRemaining) else 0L
}

data class GymStatusUi(
    val gymName: String,
    val gymBranch: String,
    val qrPayload: String,
    val activeOccupancy: Int,
    val maxCapacity: Int,
    val todayCheckIns: Int,
    val crowdLevel: CrowdLevel
)

data class WorkoutExerciseUi(
    val id: Long,
    val memberId: Long,
    val dayIndex: Int,
    val dayTitle: String,
    val exerciseName: String,
    val sets: Int,
    val reps: String,
    val completedSets: Int,
    val isAiGenerated: Boolean
) {
    val isFullyComplete: Boolean get() = completedSets >= sets
}

data class DietMealUi(
    val id: Long,
    val mealOrder: Int,
    val mealSlot: String,
    val foodItems: String,
    val calories: Int,
    val proteinGrams: Int,
    val carbsGrams: Int,
    val fatsGrams: Int
)

data class DietPlanUi(
    val memberId: Long,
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
    val budgetTier: AiBudgetTier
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
