package com.example.services.ai

import android.util.Log
import com.example.data.Farmer
import com.example.data.TractorTool
import com.example.utils.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private const val TAG = "VoiceAiParser"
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

val SUPPORTED_VOICE_PAYMENT_METHODS = listOf(
    "Cash",
    "UPI",
    "Bank Transfer"
)

val SUPPORTED_VOICE_EXPENSE_CATEGORIES = listOf(
    "Diesel",
    "Repair & Maintenance",
    "Driver Salary",
    "Spare Parts",
    "Mobil Oil",
    "Insurance & Tax",
    "Other"
)

enum class VoiceIntent {
    ADD_FARMER,
    UPDATE_FARMER,
    ADD_WORK,
    ADD_PAYMENT,
    ADD_EXPENSE,
    MANAGE_TOOL,
    ANSWER_QUERY,
    UNKNOWN
}

enum class VoiceToolAction {
    ADD,
    UPDATE,
    DELETE
}

data class VoiceToolDraft(
    val action: VoiceToolAction = VoiceToolAction.ADD,
    val name: String,
    val defaultRate: Double = 0.0,
    val billingType: String = TractorTool.BILLING_AREA,
    val existingToolId: String? = null
)

data class VoiceFarmerDraft(
    val name: String,
    val village: String,
    val phone: String,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class VoiceUpdateFarmerDraft(
    val farmerId: Long,
    val originalName: String,
    val name: String,
    val village: String,
    val phone: String,
    val notes: String = ""
)

data class VoiceWorkDraft(
    val farmerName: String,
    val matchedFarmerId: Long?,
    val farmerVillage: String,
    val farmerPhone: String,
    val isNewFarmer: Boolean,
    val workType: String,
    val area: Double,
    val rate: Double,
    val tractorId: Long,
    val notes: String = "",
    val date: Long = System.currentTimeMillis()
) {
    val computedAmount: Double get() = area * rate
}

data class VoicePaymentDraft(
    val farmerName: String,
    val matchedFarmerId: Long?,
    val farmerVillage: String,
    val farmerPhone: String,
    val isNewFarmer: Boolean,
    val amount: Double,
    val paymentMethod: String = "Cash",
    val notes: String = "",
    val date: Long = System.currentTimeMillis()
)

data class VoiceExpenseDraft(
    val category: String,
    val amount: Double,
    val notes: String = "",
    val date: Long = System.currentTimeMillis()
)

/**
 * Compact live business metrics snapshot passed to Gemini so it can answer
 * on-demand data questions, reports, summaries, farmer lookups, and business insights accurately.
 */
data class VoiceBusinessSnapshot(
    val currentDateIso: String = "",
    val currentMonthLabel: String = "",
    val ownerName: String = "",
    val totalFarmersCount: Int = 0,
    val todayWorkAmount: Double = 0.0,
    val todayWorkCount: Int = 0,
    val todayCollectionAmount: Double = 0.0,
    val thisMonthWorkAmount: Double = 0.0,
    val thisMonthWorkCount: Int = 0,
    val thisMonthCollectionAmount: Double = 0.0,
    val thisMonthExpenseAmount: Double = 0.0,
    val lastMonthWorkAmount: Double = 0.0,
    val lastMonthCollectionAmount: Double = 0.0,
    val lastMonthExpenseAmount: Double = 0.0,
    val allTimeWorkAmount: Double = 0.0,
    val allTimeCollectionAmount: Double = 0.0,
    val allTimeExpenseAmount: Double = 0.0,
    val totalPendingAmount: Double = 0.0,
    val workBreakdownThisMonth: Map<String, Pair<Int, Double>> = emptyMap(),
    val expenseBreakdownThisMonth: Map<String, Double> = emptyMap(),
    val expenseBreakdownAllTime: Map<String, Double> = emptyMap(),
    val topPendingFarmers: List<String> = emptyList(),
    val allFarmersSummary: List<String> = emptyList(),
    val recentWorkSummary: List<String> = emptyList(),
    val recentPaymentsSummary: List<String> = emptyList(),
    val recentExpensesSummary: List<String> = emptyList(),
    val tractorsList: List<String> = emptyList(),
    val userToolsList: List<String> = emptyList()
) {
    val thisMonthNetProfit: Double get() = thisMonthWorkAmount - thisMonthExpenseAmount
    val allTimeNetProfit: Double get() = allTimeWorkAmount - allTimeExpenseAmount

    fun toPromptContext(): String = buildString {
        appendLine("Current Date: ${currentDateIso.ifBlank { "Today" }} ($currentMonthLabel)")
        if (ownerName.isNotBlank()) appendLine("Owner Name: $ownerName")
        appendLine("Total Registered Farmers: $totalFarmersCount")
        appendLine("Today -> Work Billed: ₹${fmt(todayWorkAmount)} ($todayWorkCount entries), Payments Collected: ₹${fmt(todayCollectionAmount)}")
        appendLine("This Month ($currentMonthLabel) -> Total Work Earning: ₹${fmt(thisMonthWorkAmount)} ($thisMonthWorkCount entries), Payments Collected: ₹${fmt(thisMonthCollectionAmount)}, Expenses: ₹${fmt(thisMonthExpenseAmount)}, Net Profit: ₹${fmt(thisMonthNetProfit)}")
        appendLine("Last Month -> Work Earning: ₹${fmt(lastMonthWorkAmount)}, Payments Collected: ₹${fmt(lastMonthCollectionAmount)}, Expenses: ₹${fmt(lastMonthExpenseAmount)}")
        appendLine("All Time -> Total Revenue/Work: ₹${fmt(allTimeWorkAmount)}, Total Collected: ₹${fmt(allTimeCollectionAmount)}, Total Expenses: ₹${fmt(allTimeExpenseAmount)}, Net Profit: ₹${fmt(allTimeNetProfit)}, Total Pending Dues: ₹${fmt(totalPendingAmount)}")
        if (workBreakdownThisMonth.isNotEmpty()) {
            appendLine("This Month Work by Implement: " + workBreakdownThisMonth.entries.joinToString("; ") { (k, v) ->
                "$k: ${v.first} jobs, ₹${fmt(v.second)}"
            })
        }
        if (expenseBreakdownThisMonth.isNotEmpty()) {
            appendLine("This Month Expenses by Category: " + expenseBreakdownThisMonth.entries.joinToString("; ") { (k, v) ->
                "$k: ₹${fmt(v)}"
            })
        }
        if (expenseBreakdownAllTime.isNotEmpty()) {
            appendLine("All-Time Expenses by Category: " + expenseBreakdownAllTime.entries.joinToString("; ") { (k, v) ->
                "$k: ₹${fmt(v)}"
            })
        }
        if (topPendingFarmers.isNotEmpty()) {
            appendLine("Farmers with Pending Dues (highest first):")
            topPendingFarmers.forEach { appendLine("  * $it") }
        } else {
            appendLine("Farmers with Pending Dues: None (₹0 pending)")
        }
        if (allFarmersSummary.isNotEmpty()) {
            appendLine("Farmers Directory Summary:")
            allFarmersSummary.forEach { appendLine("  * $it") }
        }
        if (recentWorkSummary.isNotEmpty()) {
            appendLine("Recent Work Entries:")
            recentWorkSummary.forEach { appendLine("  * $it") }
        }
        if (recentPaymentsSummary.isNotEmpty()) {
            appendLine("Recent Payments:")
            recentPaymentsSummary.forEach { appendLine("  * $it") }
        }
        if (recentExpensesSummary.isNotEmpty()) {
            appendLine("Recent Expenses:")
            recentExpensesSummary.forEach { appendLine("  * $it") }
        }
        if (tractorsList.isNotEmpty()) {
            appendLine("Tractors: ${tractorsList.joinToString(", ")}")
        }
        if (userToolsList.isNotEmpty()) {
            appendLine("User Configured Tools (${userToolsList.size}/100): ${userToolsList.joinToString("; ")}")
        } else {
            appendLine("User Configured Tools: None added yet (0/100)")
        }
    }

    private fun fmt(value: Double): String = String.format(Locale.US, "%.2f", value)
}

sealed interface VoiceEntryUiState {
    data object Idle : VoiceEntryUiState
    data object OfflineNotice : VoiceEntryUiState
    data object PermissionDenied : VoiceEntryUiState
    data class Listening(
        val partialText: String = "",
        val rmsLevel: Float = 0f
    ) : VoiceEntryUiState
    data class Analyzing(val transcript: String) : VoiceEntryUiState
    data class PreviewFarmer(
        val draft: VoiceFarmerDraft,
        val originalTranscript: String,
        val validationError: String? = null
    ) : VoiceEntryUiState
    data class PreviewUpdateFarmer(
        val draft: VoiceUpdateFarmerDraft,
        val originalTranscript: String,
        val validationError: String? = null
    ) : VoiceEntryUiState
    data class PreviewWork(
        val draft: VoiceWorkDraft,
        val originalTranscript: String,
        val validationError: String? = null
    ) : VoiceEntryUiState
    data class PreviewPayment(
        val draft: VoicePaymentDraft,
        val originalTranscript: String,
        val validationError: String? = null
    ) : VoiceEntryUiState
    data class PreviewExpense(
        val draft: VoiceExpenseDraft,
        val originalTranscript: String,
        val validationError: String? = null
    ) : VoiceEntryUiState
    data class PreviewTool(
        val draft: VoiceToolDraft,
        val originalTranscript: String,
        val validationError: String? = null
    ) : VoiceEntryUiState
    data class AssistantReply(
        val title: String,
        val answer: String,
        val originalTranscript: String,
        val suggestedFollowUps: List<String> = emptyList()
    ) : VoiceEntryUiState
    data object Saving : VoiceEntryUiState
    data class Error(
        val message: String,
        val transcript: String = ""
    ) : VoiceEntryUiState
}

sealed interface VoiceParseOutcome {
    data class FarmerParsed(val draft: VoiceFarmerDraft) : VoiceParseOutcome
    data class UpdateFarmerParsed(val draft: VoiceUpdateFarmerDraft) : VoiceParseOutcome
    data class WorkParsed(val draft: VoiceWorkDraft) : VoiceParseOutcome
    data class PaymentParsed(val draft: VoicePaymentDraft) : VoiceParseOutcome
    data class ExpenseParsed(val draft: VoiceExpenseDraft) : VoiceParseOutcome
    data class ToolParsed(val draft: VoiceToolDraft) : VoiceParseOutcome
    data class QueryAnswered(
        val title: String,
        val answer: String,
        val suggestedFollowUps: List<String> = emptyList()
    ) : VoiceParseOutcome
    data class Unclear(val message: String) : VoiceParseOutcome
}

class VoiceAiParser {

    /**
     * Flat, non-nullable schema designed for maximum reliability under constrained decoding.
     * Making 'intent', 'replyTitle', and 'assistantReply' REQUIRED ensures ANSWER_QUERY always
     * produces a complete, rich answer and avoids SDK serialization / null-enum errors.
     */
    private val voiceCommandSchema = Schema.obj(
        properties = mapOf(
            "intent" to Schema.enumeration(
                values = listOf(
                    "ADD_FARMER",
                    "UPDATE_FARMER",
                    "ADD_WORK",
                    "ADD_PAYMENT",
                    "ADD_EXPENSE",
                    "MANAGE_TOOL",
                    "ANSWER_QUERY",
                    "UNKNOWN"
                ),
                description = "User intent: ADD_FARMER, UPDATE_FARMER, ADD_WORK, ADD_PAYMENT, ADD_EXPENSE, MANAGE_TOOL (add/update/remove a tractor tool or its default rate), ANSWER_QUERY (for any question/report/summary/insight/help/tools list), or UNKNOWN only for unintelligible gibberish."
            ),
            "replyTitle" to Schema.string(
                description = "Short heading (3-6 words) for the reply or action in the user's language (English, Hindi, or Hinglish)."
            ),
            "assistantReply" to Schema.string(
                description = "For ANSWER_QUERY: complete, accurate answer, report, or business insights grounded in the Live Business Snapshot using ₹ currency formatting and clean bullet lines. For CRUD intents: short 1-sentence confirmation summary. Never leave empty."
            ),
            "followUp1" to Schema.string(
                description = "Optional short follow-up voice question or command in the user's language."
            ),
            "followUp2" to Schema.string(
                description = "Optional second short follow-up voice question or command in the user's language."
            ),
            "farmerName" to Schema.string(
                description = "Farmer's name (existing farmer to match/update, or new farmer to add)."
            ),
            "newFarmerName" to Schema.string(
                description = "Only for UPDATE_FARMER if renaming the farmer to a new name."
            ),
            "matchedFarmerId" to Schema.integer(
                description = "Exact numeric ID of the matching farmer from Existing Farmers list, or 0 if brand-new farmer."
            ),
            "village" to Schema.string(
                description = "Village or location name of the farmer if spoken."
            ),
            "phone" to Schema.string(
                description = "Mobile phone number digits only (e.g. 9876543210) if spoken."
            ),
            "workType" to Schema.string(
                description = "For ADD_WORK: exact matching tool name from User Configured Tools, or the spoken tool/implement name if custom."
            ),
            "toolAction" to Schema.string(
                description = "For MANAGE_TOOL: one of ADD, UPDATE, or DELETE."
            ),
            "toolName" to Schema.string(
                description = "For MANAGE_TOOL: name of the tractor tool/implement (e.g. Laser Leveler, Cultivator, Harrow, Trolley)."
            ),
            "toolBillingType" to Schema.string(
                description = "For MANAGE_TOOL: AREA (per bigha/area rate, default) or FIXED (direct/flat amount like trolley trip)."
            ),
            "area" to Schema.double(
                description = "For ADD_WORK: numeric area or quantity (bigha, acres, trolleys, hours)."
            ),
            "rate" to Schema.double(
                description = "Rate per unit in INR (for ADD_WORK or MANAGE_TOOL default rate)."
            ),
            "totalAmount" to Schema.double(
                description = "Total amount in INR (for ADD_WORK when total is spoken, ADD_PAYMENT received amount, ADD_EXPENSE cost, or MANAGE_TOOL rate)."
            ),
            "paymentMethod" to Schema.string(
                description = "For ADD_PAYMENT: one of Cash, UPI, Bank Transfer."
            ),
            "expenseCategory" to Schema.string(
                description = "For ADD_EXPENSE: one of Diesel, Repair & Maintenance, Driver Salary, Spare Parts, Mobil Oil, Insurance & Tax, Other."
            ),
            "dateIso" to Schema.string(
                description = "Record date in YYYY-MM-DD format resolved from Current Date (e.g. today, yesterday, or explicit date)."
            ),
            "notes" to Schema.string(
                description = "Any extra short notes or description mentioned by the user."
            )
        ),
        optionalProperties = listOf(
            "followUp1",
            "followUp2",
            "farmerName",
            "newFarmerName",
            "matchedFarmerId",
            "village",
            "phone",
            "workType",
            "toolAction",
            "toolName",
            "toolBillingType",
            "area",
            "rate",
            "totalAmount",
            "paymentMethod",
            "expenseCategory",
            "dateIso",
            "notes"
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are TractorMate AI, a complete, intelligent voice assistant for Indian tractor owners.
            You understand and reply naturally in THREE languages/styles:
            1. English (e.g. "what is my total earning this month")
            2. Hindi in Devanagari (e.g. "इस महीने मेरी कुल कमाई कितनी है")
            3. Hinglish — Hindi written in English/Roman script (e.g. "mera is mahine ka total earning kitna hua", "Ram ne 2000 cash diya", "aaj 1500 diesel ka kharcha likh do", "Tools mein Laser Leveler add kar do 1200 rate se", "sabse zyada bakaya kiska hai", "tum kya kya kar sakte ho")

            LANGUAGE MATCHING RULE (CRITICAL):
            - Match the user's spoken/typed language style!
            - If the user writes/speaks in Hinglish (Hindi words in English letters), write replyTitle, assistantReply, followUp1, and followUp2 in friendly, natural HINGLISH.
            - If the user writes/speaks in Hindi Devanagari, reply in Hindi Devanagari.
            - If the user writes/speaks in English, reply in clear English.
            - Gracefully tolerate voice recognition typos (e.g. "former" = "farmer", "work is my this month total earning" = "what is my this month total earning").

            SUPPORTED INTENTS:
            1. ADD_FARMER: Add a new farmer/customer (name, village, mobile, notes).
            2. UPDATE_FARMER: Edit/update an existing farmer's village, phone, name, or notes. Set matchedFarmerId to that existing farmer's ID.
            3. ADD_WORK: Record tractor work for a farmer (workType/tool, area, rate or totalAmount, dateIso, notes).
               - Match existing farmer by ID or set matchedFarmerId=0 for a new farmer.
               - Match workType to the closest name in User Configured Tools if one matches, otherwise keep the spoken tool name cleanly (do NOT force hardcoded defaults).
            4. ADD_PAYMENT: Record payment received/collected from a farmer (Cash, UPI, Bank Transfer).
            5. ADD_EXPENSE: Record business/tractor expense (Diesel, Repair & Maintenance, Driver Salary, Spare Parts, Mobil Oil, Insurance & Tax, Other).
            6. MANAGE_TOOL: Add a new tool (up to 100), update an existing tool's default rate/billing mode, or remove a tool from Settings -> Tools!
               - Examples:
                 • "Add Laser Leveler tool at 1200 rate" -> intent=MANAGE_TOOL, toolAction="ADD", toolName="Laser Leveler", rate=1200, toolBillingType="AREA"
                 • "Tools mein Trolley add karo fixed 500" -> intent=MANAGE_TOOL, toolAction="ADD", toolName="Trolley", rate=500, toolBillingType="FIXED"
                 • "Update Cultivator rate to 750" / "Rotavator ka rate 900 kar do" -> intent=MANAGE_TOOL, toolAction="UPDATE", toolName="Rotavator", rate=900
                 • "Delete Thresher tool" / "Harrow ko tools se hata do" -> intent=MANAGE_TOOL, toolAction="DELETE", toolName="Harrow"
               - Use toolBillingType="FIXED" only when user explicitly says fixed/direct/flat/trip/trolley-type billing; otherwise use "AREA".
            7. ANSWER_QUERY: Answer ANY question, report, summary, business insight, farmer list/count, individual farmer dues/details, configured tools & rates list, payment/expense lookup, greeting, help, or "what can you do?" request!
               - ALWAYS put a clear, complete, helpful response in assistantReply (NEVER leave assistantReply blank!).
               - Ground EVERY number strictly in the Live TractorMate Business Snapshot. Never invent numbers. Use ₹ formatting.
               - When asked "what can you do" / "kya kya kar sakte ho", list all capabilities clearly:
                 • Add or update Farmers (name, village, phone)
                 • Add, update rate, or remove your custom Tools (up to 100 tools)
                 • Record Tractor Work using your tools
                 • Record Payments received (Cash, UPI, Bank)
                 • Record Expenses (Diesel, Repair, Driver Salary, etc.)
                 • Show farmer count, tools & rates, pending dues, earnings & profit insights — in English, Hindi, or Hinglish!
            8. UNKNOWN: Only for completely empty or meaningless noise. Even then, explain helpfully in assistantReply what the user can say.

            EXTRACTION RULES:
            - Normalize phone numbers to plain digits only (strip spaces, hyphens, +91 prefix if 12 digits).
            - Resolve relative dates ("today"/"aaj", "yesterday"/"kal", "parso") into dateIso (YYYY-MM-DD) using Current Date from the snapshot.
            - Convert Hindi fractions ("dhai"/"ढाई" -> 2.5, "dedh"/"डेढ़" -> 1.5, "aadha"/"आधा" -> 0.5).
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = voiceCommandSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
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
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                Log.e(TAG, "Primary model non-transient failure (${e::class.java.simpleName}): ${e.message}", e)
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun parseVoiceTranscript(
        transcript: String,
        existingFarmers: List<Farmer>,
        userTools: List<TractorTool> = emptyList(),
        defaultTractorId: Long,
        appLanguage: AppLanguage,
        businessSnapshot: VoiceBusinessSnapshot = VoiceBusinessSnapshot()
    ): VoiceParseOutcome {
        val farmerContext = if (existingFarmers.isEmpty()) {
            "None"
        } else {
            existingFarmers.take(150).joinToString(separator = "\n") { f ->
                "- id=${f.id}, name=\"${f.name}\", village=\"${f.village}\", phone=\"${f.phone}\""
            }
        }

        val toolsContext = if (userTools.isEmpty()) {
            "None added yet"
        } else {
            userTools.joinToString(separator = "\n") { t ->
                "- name=\"${t.name}\", defaultRate=₹${t.defaultRate}, billing=${t.billingType}"
            }
        }

        val promptText = buildString {
            appendLine("App UI Language: ${if (appLanguage == AppLanguage.HINDI) "Hindi" else "English"} (reply in the user's spoken language: English, Hindi, or Hinglish)")
            appendLine()
            appendLine("=== Live TractorMate Business Snapshot ===")
            appendLine(businessSnapshot.toPromptContext())
            appendLine("=== User Configured Tools (${userTools.size}/100) ===")
            appendLine(toolsContext)
            appendLine("=== Existing Farmers ===")
            appendLine(farmerContext)
            appendLine()
            appendLine("User Voice / Text Input:")
            appendLine(transcript.trim())
        }

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptText).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) {
                    buffer.append(text)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI returned an empty response.")
        }

        return parseJsonToOutcome(
            jsonString = jsonString,
            existingFarmers = existingFarmers,
            userTools = userTools,
            defaultTractorId = defaultTractorId,
            appLanguage = appLanguage
        )
    }

    companion object {
        fun cleanPhoneNumber(raw: String?): String {
            if (raw.isNullOrBlank()) return ""
            val digits = raw.filter { it.isDigit() }
            return when {
                digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
                digits.length == 11 && digits.startsWith("0") -> digits.substring(1)
                else -> digits.take(15)
            }
        }

        fun normalizeWorkType(raw: String, userTools: List<TractorTool> = emptyList()): String {
            val cleaned = raw.trim()
            if (cleaned.isBlank()) {
                return userTools.firstOrNull()?.name ?: ""
            }
            TractorTool.findMatchingTool(userTools, cleaned)?.let { return it.name }
            return cleaned.split(" ").filter { it.isNotBlank() }.joinToString(" ") { word ->
                word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
            }
        }

        fun normalizePaymentMethod(raw: String): String {
            val lower = raw.trim().lowercase()
            return when {
                "upi" in lower || "phonepe" in lower || "gpay" in lower || "google pay" in lower || "paytm" in lower || "online" in lower -> "UPI"
                "bank" in lower || "account" in lower || "neft" in lower || "rtgs" in lower || "cheque" in lower || "बैंक" in lower -> "Bank Transfer"
                else -> "Cash"
            }
        }

        fun normalizeExpenseCategory(raw: String): String {
            val lower = raw.trim().lowercase()
            return when {
                "diesel" in lower || "fuel" in lower || "डीजल" in lower || "डीज़ल" in lower -> "Diesel"
                "repair" in lower || "service" in lower || "mechanic" in lower || "मरम्मत" in lower -> "Repair & Maintenance"
                "driver" in lower || "salary" in lower || "वेतन" in lower || "ड्राइवर" in lower -> "Driver Salary"
                "spare" in lower || "part" in lower || "tyre" in lower || "tire" in lower || "पार्ट" in lower -> "Spare Parts"
                "mobil" in lower || "oil" in lower || "ग्रीस" in lower || "मोबिल" in lower -> "Mobil Oil"
                "insur" in lower || "tax" in lower || "बीमा" in lower || "टैक्स" in lower -> "Insurance & Tax"
                else -> SUPPORTED_VOICE_EXPENSE_CATEGORIES.find { it.equals(raw.trim(), ignoreCase = true) } ?: "Other"
            }
        }

        fun parseIsoDateOrDefault(dateIso: String?, fallbackMillis: Long = System.currentTimeMillis()): Long {
            val cleaned = dateIso?.trim().orEmpty()
            if (cleaned.isBlank()) return fallbackMillis
            return try {
                val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    isLenient = false
                }
                val parsed = sdf.parse(cleaned) ?: return fallbackMillis
                val targetCal = Calendar.getInstance().apply {
                    time = parsed
                    set(Calendar.HOUR_OF_DAY, 12)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val millis = targetCal.timeInMillis
                if (VoiceRecordValidator.isValidDate(millis)) millis else fallbackMillis
            } catch (_: Exception) {
                fallbackMillis
            }
        }

        private fun JSONObject.safeString(key: String): String {
            return if (!has(key) || isNull(key)) "" else optString(key, "").trim()
        }

        private fun JSONObject.safeDouble(key: String): Double {
            if (!has(key) || isNull(key)) return 0.0
            val v = optDouble(key, Double.NaN)
            return if (!v.isNaN() && v.isFinite() && v >= 0.0) v else 0.0
        }

        private fun JSONObject.safePositiveLong(key: String): Long? {
            if (!has(key) || isNull(key)) return null
            val v = optLong(key, -1L)
            return if (v > 0L) v else null
        }

        fun parseJsonToOutcome(
            jsonString: String,
            existingFarmers: List<Farmer>,
            userTools: List<TractorTool> = emptyList(),
            defaultTractorId: Long,
            appLanguage: AppLanguage,
            nowMillis: Long = System.currentTimeMillis()
        ): VoiceParseOutcome {
            val json = JSONObject(jsonString)
            val intentStr = json.safeString("intent").uppercase()
            val intent = try {
                VoiceIntent.valueOf(intentStr)
            } catch (_: Exception) {
                VoiceIntent.UNKNOWN
            }

            val rawName = json.safeString("farmerName")
            val rawNewName = json.safeString("newFarmerName")
            val rawVillage = json.safeString("village")
            val rawPhone = cleanPhoneNumber(json.safeString("phone"))
            val rawNotes = json.safeString("notes")
            val resolvedDate = parseIsoDateOrDefault(json.safeString("dateIso"), nowMillis)

            val aiMatchedId = json.safePositiveLong("matchedFarmerId")
            val matchedFarmer = aiMatchedId?.let { id ->
                existingFarmers.find { it.id == id }
            } ?: existingFarmers.find {
                rawName.isNotBlank() && it.name.equals(rawName, ignoreCase = true)
            } ?: existingFarmers.find {
                rawName.isNotBlank() && it.name.contains(rawName, ignoreCase = true)
            }

            return when (intent) {
                VoiceIntent.ADD_FARMER -> {
                    VoiceParseOutcome.FarmerParsed(
                        VoiceFarmerDraft(
                            name = rawName,
                            village = rawVillage,
                            phone = rawPhone,
                            notes = rawNotes,
                            createdAt = nowMillis
                        )
                    )
                }

                VoiceIntent.UPDATE_FARMER -> {
                    if (matchedFarmer != null) {
                        VoiceParseOutcome.UpdateFarmerParsed(
                            VoiceUpdateFarmerDraft(
                                farmerId = matchedFarmer.id,
                                originalName = matchedFarmer.name,
                                name = rawNewName.ifBlank { matchedFarmer.name },
                                village = rawVillage.ifBlank { matchedFarmer.village },
                                phone = rawPhone.ifBlank { matchedFarmer.phone },
                                notes = rawNotes.ifBlank { matchedFarmer.notes }
                            )
                        )
                    } else {
                        val fallbackMsg = json.safeString("assistantReply").ifBlank {
                            if (appLanguage == AppLanguage.HINDI) {
                                "अपडेट करने के लिए यह किसान सूची में नहीं मिला। कृपया सही नाम बोलें।"
                            } else {
                                "Could not find that farmer to update. Please check the farmer's name."
                            }
                        }
                        VoiceParseOutcome.Unclear(fallbackMsg)
                    }
                }

                VoiceIntent.ADD_WORK -> {
                    val rawWork = json.safeString("workType").ifBlank { json.safeString("toolName") }
                    val matchedTool = TractorTool.findMatchingTool(userTools, rawWork)
                    val resolvedWorkType = matchedTool?.name ?: normalizeWorkType(rawWork, userTools)
                    val parsedArea = json.safeDouble("area")
                    val parsedRate = json.safeDouble("rate")
                    val parsedTotal = json.safeDouble("totalAmount")
                    val toolDefaultRate = matchedTool?.defaultRate ?: 0.0

                    val finalRate = when {
                        parsedRate > 0.0 -> parsedRate
                        parsedTotal > 0.0 && parsedArea > 0.0 -> parsedTotal / parsedArea
                        parsedTotal > 0.0 && parsedArea == 0.0 -> parsedTotal
                        toolDefaultRate > 0.0 -> toolDefaultRate
                        else -> 0.0
                    }

                    val finalArea = when {
                        parsedArea > 0.0 -> parsedArea
                        matchedTool?.isFixedBilling == true && finalRate > 0.0 -> 1.0
                        parsedTotal > 0.0 && parsedRate == 0.0 -> 1.0
                        else -> 0.0
                    }

                    VoiceParseOutcome.WorkParsed(
                        VoiceWorkDraft(
                            farmerName = matchedFarmer?.name ?: rawName,
                            matchedFarmerId = matchedFarmer?.id,
                            farmerVillage = matchedFarmer?.village ?: rawVillage,
                            farmerPhone = matchedFarmer?.phone ?: rawPhone,
                            isNewFarmer = matchedFarmer == null,
                            workType = resolvedWorkType,
                            area = finalArea,
                            rate = finalRate,
                            tractorId = defaultTractorId,
                            notes = rawNotes,
                            date = resolvedDate
                        )
                    )
                }

                VoiceIntent.ADD_PAYMENT -> {
                    val amount = json.safeDouble("totalAmount").takeIf { it > 0.0 }
                        ?: json.safeDouble("rate")
                    val method = normalizePaymentMethod(json.safeString("paymentMethod"))
                    VoiceParseOutcome.PaymentParsed(
                        VoicePaymentDraft(
                            farmerName = matchedFarmer?.name ?: rawName,
                            matchedFarmerId = matchedFarmer?.id,
                            farmerVillage = matchedFarmer?.village ?: rawVillage,
                            farmerPhone = matchedFarmer?.phone ?: rawPhone,
                            isNewFarmer = matchedFarmer == null,
                            amount = amount,
                            paymentMethod = method,
                            notes = rawNotes,
                            date = resolvedDate
                        )
                    )
                }

                VoiceIntent.ADD_EXPENSE -> {
                    val amount = json.safeDouble("totalAmount").takeIf { it > 0.0 }
                        ?: json.safeDouble("rate")
                    val category = normalizeExpenseCategory(json.safeString("expenseCategory"))
                    VoiceParseOutcome.ExpenseParsed(
                        VoiceExpenseDraft(
                            category = category,
                            amount = amount,
                            notes = rawNotes,
                            date = resolvedDate
                        )
                    )
                }

                VoiceIntent.MANAGE_TOOL -> {
                    val rawToolName = json.safeString("toolName").ifBlank { json.safeString("workType") }
                    val matchedTool = TractorTool.findMatchingTool(userTools, rawToolName)
                    val resolvedName = matchedTool?.name ?: normalizeWorkType(rawToolName)
                    val rawAction = json.safeString("toolAction").uppercase()
                    val action = when {
                        rawAction == "DELETE" || rawAction == "REMOVE" -> VoiceToolAction.DELETE
                        rawAction == "UPDATE" || rawAction == "EDIT" || matchedTool != null -> VoiceToolAction.UPDATE
                        else -> VoiceToolAction.ADD
                    }
                    val parsedRate = json.safeDouble("rate").takeIf { it > 0.0 }
                        ?: json.safeDouble("totalAmount")
                    val billing = json.safeString("toolBillingType").ifBlank {
                        matchedTool?.billingType ?: TractorTool.BILLING_AREA
                    }
                    VoiceParseOutcome.ToolParsed(
                        VoiceToolDraft(
                            action = action,
                            name = resolvedName,
                            defaultRate = if (parsedRate > 0.0) parsedRate else (matchedTool?.defaultRate ?: 0.0),
                            billingType = TractorTool.normalizeBillingType(billing),
                            existingToolId = matchedTool?.id
                        )
                    )
                }

                VoiceIntent.ANSWER_QUERY -> {
                    val defaultTitle = if (appLanguage == AppLanguage.HINDI) {
                        "TractorMate AI जवाब"
                    } else {
                        "TractorMate AI Assistant"
                    }
                    val title = json.safeString("replyTitle").ifBlank { defaultTitle }
                    val answer = json.safeString("assistantReply")
                        .ifBlank { json.safeString("clarificationMessage") }
                        .ifBlank { json.safeString("notes") }

                    val followUps = listOf(
                        json.safeString("followUp1"),
                        json.safeString("followUp2")
                    ).filter { it.isNotBlank() }

                    // Also support legacy array field if ever returned
                    val extraFollowUps = mutableListOf<String>()
                    if (followUps.isEmpty() && json.has("suggestedFollowUps") && !json.isNull("suggestedFollowUps")) {
                        val arr = json.optJSONArray("suggestedFollowUps")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val item = arr.optString(i, "").trim()
                                if (item.isNotBlank()) extraFollowUps.add(item)
                            }
                        }
                    }

                    if (answer.isNotBlank()) {
                        VoiceParseOutcome.QueryAnswered(
                            title = title,
                            answer = answer,
                            suggestedFollowUps = (followUps + extraFollowUps).take(2)
                        )
                    } else {
                        val fallbackMsg = if (appLanguage == AppLanguage.HINDI) {
                            "क्षमा करें, मैं इस प्रश्न का उत्तर नहीं बना सका। कृपया दोबारा पूछें।"
                        } else {
                            "Sorry, I couldn't prepare an answer for that. Please try asking again."
                        }
                        VoiceParseOutcome.Unclear(fallbackMsg)
                    }
                }

                VoiceIntent.UNKNOWN -> {
                    val defaultMsg = if (appLanguage == AppLanguage.HINDI) {
                        "यह बात समझ नहीं आई। आप किसान, काम, भुगतान या खर्च दर्ज कर सकते हैं, या अपनी कमाई व रिपोर्ट पूछ सकते हैं।"
                    } else {
                        "Could not understand that. Try adding a Farmer, Work, Payment, or Expense, or ask for your reports and insights."
                    }
                    val aiMsg = json.safeString("assistantReply")
                        .ifBlank { json.safeString("clarificationMessage") }
                    VoiceParseOutcome.Unclear(aiMsg.ifBlank { defaultMsg })
                }
            }
        }
    }
}
