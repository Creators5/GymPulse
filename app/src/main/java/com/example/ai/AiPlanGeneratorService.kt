package com.example.ai

import android.util.Log
import com.example.data.model.AiBudgetTier
import com.example.data.model.AiCoachMessage
import com.example.data.model.AiDietPreference
import com.example.data.model.AiFitnessGoal
import com.example.data.model.AiPlanRequest
import com.example.data.model.GeneratedExerciseItem
import com.example.data.model.GeneratedFitnessPlan
import com.example.data.model.GeneratedMealItem
import com.example.data.model.GeneratedWorkoutDay
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiPlanGenerator"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiPlanGeneratorService {

    private val fitnessPlanSchema = Schema.obj(
        properties = mapOf(
            "splitTitle" to Schema.string(description = "Name of the 5-day training split"),
            "weeklySplit" to Schema.array(
                description = "Exactly 5 workout days in the weekly split",
                items = Schema.obj(
                    properties = mapOf(
                        "dayNumber" to Schema.integer(description = "Day index from 1 to 5"),
                        "dayTitle" to Schema.string(description = "Short focus title like Push - Chest & Triceps"),
                        "exercises" to Schema.array(
                            description = "4 to 5 practical gym exercises for this day",
                            items = Schema.obj(
                                properties = mapOf(
                                    "name" to Schema.string(description = "Exercise name"),
                                    "sets" to Schema.integer(description = "Number of working sets (2 to 5)"),
                                    "reps" to Schema.string(description = "Rep target like 10-12 or 8-10")
                                )
                            )
                        )
                    )
                )
            ),
            "dietSummary" to Schema.string(description = "Brief Indian nutrition strategy note"),
            "totalCalories" to Schema.integer(description = "Daily total calories in kcal"),
            "totalProteinGrams" to Schema.integer(description = "Daily total protein in grams"),
            "meals" to Schema.array(
                description = "Exactly 4 daily Indian meals",
                items = Schema.obj(
                    properties = mapOf(
                        "mealSlot" to Schema.string(description = "Breakfast, Lunch, Pre-Workout Snack, or Dinner"),
                        "foodItems" to Schema.string(description = "Specific Indian foods with practical portions in grams/katori/pieces"),
                        "calories" to Schema.integer(description = "Meal calories in kcal"),
                        "proteinGrams" to Schema.integer(description = "Meal protein in grams"),
                        "carbsGrams" to Schema.integer(description = "Meal carbs in grams"),
                        "fatsGrams" to Schema.integer(description = "Meal fats in grams")
                    )
                )
            )
        )
    )

    private val systemPrompt = content {
        text(
            "You are an expert Indian strength & conditioning coach and sports nutritionist " +
                "for neighborhood gyms in India. Always create safe, practical, high-adherence " +
                "plans using realistic everyday Indian household foods such as soya chunks, " +
                "paneer, moong dal, toor dal, chana, rajma, curd/dahi, kanda poha, oats, " +
                "whole wheat roti, brown/white rice, boiled eggs, egg bhurji, chicken breast, " +
                "roasted peanuts, and buttermilk. Respect diet preference strictly (Pure Veg " +
                "must NEVER include eggs or meat; Eggetarian allows dairy & eggs but NO meat; " +
                "Non-Veg can include chicken/eggs/paneer/dal). For Student Budget, prioritize " +
                "affordable staples like soya chunks, eggs, dal, chana, curd, poha, peanuts, " +
                "and seasonal veggies instead of expensive supplements or salmon/avocado."
        )
    }

    private fun buildGenerationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = fitnessPlanSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun buildCoachChatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        temperature = 0.7f
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildGenerationConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildGenerationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val coachPrimaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildCoachChatConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are GymPulse AI Coach for IronForge Fitness Club members in India. " +
                        "You give concise, motivating, actionable gym and Indian nutrition coaching. " +
                        "When asked to swap exercises, suggest exact sets x reps and safe form cues. " +
                        "When asked about Indian meals, provide affordable household options with " +
                        "approx calories, protein, carbs, and fats so members can immediately type them " +
                        "into their Meal & Workout Editor. Keep answers scannable with short bullet points."
                )
            }
        )
    }

    private val coachFallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildCoachChatConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are GymPulse AI Coach for Indian gym members. Provide concise, practical " +
                        "exercise swaps (sets x reps) and affordable Indian meal swaps (calories and protein)."
                )
            }
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generatePlan(
        request: AiPlanRequest,
        onPartialProgress: (Int) -> Unit = {}
    ): GeneratedFitnessPlan {
        val prompt = buildPrompt(request)
        val jsonString = runWithFallback(primaryModel, fallbackModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onPartialProgress(buffer.length)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Gemini returned an empty plan response.")
        }

        return parsePlanJson(jsonString, request)
    }

    suspend fun streamCoachReply(
        userMessage: String,
        memberContextSummary: String,
        history: List<AiCoachMessage>,
        onStreamingText: (String) -> Unit
    ): String {
        val recentHistory = history
            .filter { it.text.isNotBlank() }
            .takeLast(8)
            .map { msg ->
                content(role = if (msg.isFromUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val contextualMessage = buildString {
            if (memberContextSummary.isNotBlank()) {
                appendLine("[Current Member & Live Gym Context]")
                appendLine(memberContextSummary)
                appendLine()
            }
            append(userMessage.trim())
        }

        val fullReply = runWithFallback(coachPrimaryModel, coachFallbackModel) { model ->
            val chat = model.startChat(history = recentHistory as List<Content>)
            val buffer = StringBuilder()
            chat.sendMessageStream(contextualMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onStreamingText(buffer.toString())
                }
            }
            buffer.toString()
        }

        if (fullReply.isBlank()) {
            throw IllegalStateException("AI Coach returned an empty reply.")
        }
        return fullReply
    }

    private fun buildPrompt(request: AiPlanRequest): String {
        val goalGuidance = when (request.goal) {
            AiFitnessGoal.FAT_LOSS -> "Calorie deficit (~22-25 kcal/kg), high protein (~1.6-1.8g/kg), compound lifts + metabolic conditioning."
            AiFitnessGoal.MUSCLE_GAIN -> "Lean calorie surplus (~33-36 kcal/kg), high protein (~1.8-2.0g/kg), progressive hypertrophy split."
            AiFitnessGoal.RECOMP -> "Maintenance calories (~28-30 kcal/kg), high protein (~1.8g/kg), strength + volume split."
        }
        val budgetGuidance = when (request.budgetTier) {
            AiBudgetTier.STUDENT -> "Student Budget: keep monthly food cost low using soya chunks, roasted chana, moong dal, oats, poha, roti, rice, curd, and eggs/chicken only if allowed."
            AiBudgetTier.STANDARD -> "Standard Budget: balanced Indian fitness staples including paneer, Greek/hung curd, whey optional, chicken breast, eggs, dal, and rotis."
        }
        val notesLine = request.customNotes.trim().takeIf { it.isNotEmpty() }
            ?.let { "\n            - Special Focus / Injuries / Equipment Notes: $it" }
            ?: ""

        return """
            Create a structured 5-day gym workout split and a 4-meal daily Indian diet chart for:
            - Body Weight: ${request.weightKg} kg
            - Goal: ${request.goal.label} ($goalGuidance)
            - Diet Preference: ${request.dietPreference.label}
            - Budget Tier: ${request.budgetTier.label} ($budgetGuidance)$notesLine

            Requirements:
            1. weeklySplit must contain exactly 5 days (dayNumber 1 to 5), each with 4 to 5 practical gym exercises (name, integer sets 2..5, reps string like "8-10" or "12-15").
            2. meals must contain exactly 4 meals (Breakfast, Lunch, Pre-Workout Snack, Dinner) using authentic Indian foods and realistic katori/gram/piece portions.
            3. totalCalories and totalProteinGrams should match the sum of the 4 meals accurately.
        """.trimIndent()
    }

    private fun parsePlanJson(jsonString: String, request: AiPlanRequest): GeneratedFitnessPlan {
        val root = JSONObject(jsonString)
        val splitTitle = root.optString("splitTitle", "${request.goal.label} 5-Day Split")
        val splitArray = root.getJSONArray("weeklySplit")
        val weeklySplit = (0 until splitArray.length()).map { idx ->
            val dayObj = splitArray.getJSONObject(idx)
            val dayNumber = dayObj.optInt("dayNumber", idx + 1)
            val dayTitle = dayObj.optString("dayTitle", "Day $dayNumber Training")
            val exArray = dayObj.getJSONArray("exercises")
            val exercises = (0 until exArray.length()).map { eIdx ->
                val exObj = exArray.getJSONObject(eIdx)
                GeneratedExerciseItem(
                    name = exObj.getString("name"),
                    sets = exObj.optInt("sets", 3).coerceIn(1, 8),
                    reps = exObj.optString("reps", "10-12")
                )
            }
            GeneratedWorkoutDay(
                dayNumber = dayNumber,
                dayTitle = dayTitle,
                exercises = exercises
            )
        }

        val dietSummary = root.optString(
            "dietSummary",
            "${request.dietPreference.label} • ${request.budgetTier.label}"
        )
        val mealsArray = root.getJSONArray("meals")
        val meals = (0 until mealsArray.length()).map { idx ->
            val mObj = mealsArray.getJSONObject(idx)
            GeneratedMealItem(
                mealSlot = mObj.getString("mealSlot"),
                foodItems = mObj.getString("foodItems"),
                calories = mObj.optInt("calories", 450),
                proteinGrams = mObj.optInt("proteinGrams", 25),
                carbsGrams = mObj.optInt("carbsGrams", 50),
                fatsGrams = mObj.optInt("fatsGrams", 12)
            )
        }

        val computedCalories = meals.sumOf { it.calories }
        val computedProtein = meals.sumOf { it.proteinGrams }
        val totalCalories = root.optInt("totalCalories", computedCalories).takeIf { it > 0 } ?: computedCalories
        val totalProteinGrams = root.optInt("totalProteinGrams", computedProtein).takeIf { it > 0 } ?: computedProtein

        return GeneratedFitnessPlan(
            splitTitle = splitTitle,
            weeklySplit = weeklySplit,
            dietSummary = dietSummary,
            totalCalories = totalCalories,
            totalProteinGrams = totalProteinGrams,
            meals = meals,
            goal = request.goal,
            dietPreference = request.dietPreference,
            budgetTier = request.budgetTier
        )
    }
}
