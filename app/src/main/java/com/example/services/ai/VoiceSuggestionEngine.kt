package com.example.services.ai

import com.example.data.Expense
import com.example.data.TractorTool
import com.example.data.WorkEntry
import com.example.ui.viewmodel.DashboardStats
import com.example.ui.viewmodel.FarmerWithStats
import com.example.utils.AppLanguage
import java.util.Locale

enum class VoiceLanguageStyle {
    ENGLISH,
    HINDI,
    HINGLISH;

    companion object {
        fun fromStored(value: String?, fallbackAppLanguage: AppLanguage): VoiceLanguageStyle {
            return entries.find { it.name.equals(value, ignoreCase = true) }
                ?: if (fallbackAppLanguage == AppLanguage.HINDI) HINDI else ENGLISH
        }
    }
}

/**
 * Generates deterministic, behavior- and record-driven AI voice suggestions.
 * Suggestions never shuffle randomly on open; they only evolve as the user's
 * real tools, farmers, pending balances, work logs, and spoken language style change.
 */
object VoiceSuggestionEngine {

    private val HINGLISH_MARKERS = setOf(
        "mera", "meri", "mere", "aaj", "kal", "mahine", "mahina", "kitna", "kitni", "kitne",
        "batao", "bata", "karo", "kar", "kardo", "likh", "likho", "jodo", "jod", "hatao",
        "kamai", "kharcha", "bakaya", "paisa", "paise", "rupaye", "rupees", "kisan",
        "diya", "diye", "liya", "kiska", "sabse", "zyada", "kaam", "bigha", "jama", "hua", "hui", "hai", "hain"
    )

    fun detectLanguageStyle(text: String, fallback: VoiceLanguageStyle): VoiceLanguageStyle {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return fallback

        val hasDevanagari = trimmed.any { it in '\u0900'..'\u097F' }
        if (hasDevanagari) return VoiceLanguageStyle.HINDI

        val words = trimmed
            .lowercase(Locale.US)
            .split(Regex("[^a-z]+"))
            .filter { it.isNotBlank() }

        val hinglishHits = words.count { it in HINGLISH_MARKERS }
        return if (hinglishHits >= 2 || (hinglishHits == 1 && words.size <= 4)) {
            VoiceLanguageStyle.HINGLISH
        } else if (words.isNotEmpty()) {
            VoiceLanguageStyle.ENGLISH
        } else {
            fallback
        }
    }

    fun buildSuggestions(
        userTools: List<TractorTool>,
        farmers: List<FarmerWithStats>,
        workEntries: List<WorkEntry>,
        expenses: List<Expense>,
        stats: DashboardStats,
        appLanguage: AppLanguage,
        preferredStyle: VoiceLanguageStyle? = null
    ): List<String> {
        val style = preferredStyle ?: if (appLanguage == AppLanguage.HINDI) {
            VoiceLanguageStyle.HINDI
        } else {
            VoiceLanguageStyle.ENGLISH
        }

        val activeFarmers = farmers.filter { !it.farmer.isDeleted }
        val activeWorks = workEntries.filter { !it.isDeleted }
        val activeExpenses = expenses.filter { !it.isDeleted }

        // Most frequently used tool in user's work history (falling back to their first configured tool)
        val topTool: TractorTool? = if (userTools.isEmpty()) {
            null
        } else {
            val usageByName = activeWorks
                .groupingBy { it.workType.lowercase(Locale.US) }
                .eachCount()
            userTools.maxByOrNull { tool -> usageByName[tool.name.lowercase(Locale.US)] ?: 0 }
                ?: userTools.first()
        }

        // Most recently active farmer (or first farmer)
        val recentWorkFarmerId = activeWorks.maxByOrNull { it.date }?.farmerId
        val activeFarmer = activeFarmers.find { it.farmer.id == recentWorkFarmerId }
            ?: activeFarmers.firstOrNull()

        // Top farmer with pending balance
        val topPendingFarmer = activeFarmers
            .filter { it.pendingAmount > 0.0 }
            .maxByOrNull { it.pendingAmount }

        val suggestions = LinkedHashSet<String>()

        // Slot 1: Action suggestion adapted to user's actual Tools & Farmers
        val slot1 = when {
            topTool == null -> when (style) {
                VoiceLanguageStyle.HINDI -> "रोटावेटर टूल जोड़ो 800 के रेट से"
                VoiceLanguageStyle.HINGLISH -> "Tools mein Rotavator add karo 800 rate se"
                VoiceLanguageStyle.ENGLISH -> "Add Rotavator tool at 800 rate"
            }
            activeFarmer == null -> when (style) {
                VoiceLanguageStyle.HINDI -> "नया किसान जोड़ो नाम रमेश गांव रामपुर"
                VoiceLanguageStyle.HINGLISH -> "Naya kisan jodo Ramesh gaon Rampur"
                VoiceLanguageStyle.ENGLISH -> "Add new farmer Ramesh from Rampur"
            }
            else -> {
                val fName = activeFarmer.farmer.name
                val tName = topTool.name
                val rateClean = formatWholeOrDecimal(topTool.defaultRate)
                if (topTool.isFixedBilling) {
                    val amt = if (topTool.defaultRate > 0.0) rateClean else "500"
                    when (style) {
                        VoiceLanguageStyle.HINDI -> "$fName का $tName का काम ₹$amt में जोड़ो"
                        VoiceLanguageStyle.HINGLISH -> "$fName ka $tName ka kaam $amt rupaye mein likh do"
                        VoiceLanguageStyle.ENGLISH -> "Add $tName work for $fName for ₹$amt"
                    }
                } else if (topTool.defaultRate > 0.0) {
                    when (style) {
                        VoiceLanguageStyle.HINDI -> "$fName का 2 बीघा $tName $rateClean के रेट से जोड़ो"
                        VoiceLanguageStyle.HINGLISH -> "$fName ka 2 bigha $tName $rateClean ke rate se likh do"
                        VoiceLanguageStyle.ENGLISH -> "Add 2 bigha $tName for $fName at $rateClean"
                    }
                } else {
                    when (style) {
                        VoiceLanguageStyle.HINDI -> "$fName का 2 बीघा $tName काम दर्ज करो"
                        VoiceLanguageStyle.HINGLISH -> "$fName ka 2 bigha $tName kaam likh do"
                        VoiceLanguageStyle.ENGLISH -> "Add 2 bigha $tName work for $fName"
                    }
                }
            }
        }
        suggestions.add(slot1)

        // Slot 2: Pending collection / Expense / Tool management based on live records
        val slot2 = when {
            topPendingFarmer != null -> {
                val pName = topPendingFarmer.farmer.name
                val pendingStr = formatWholeOrDecimal(topPendingFarmer.pendingAmount)
                if (topPendingFarmer.pendingAmount >= 500.0) {
                    when (style) {
                        VoiceLanguageStyle.HINDI -> "$pName से ₹$pendingStr भुगतान नकद मिला दर्ज करो"
                        VoiceLanguageStyle.HINGLISH -> "$pName ne $pendingStr cash diya jama likh do"
                        VoiceLanguageStyle.ENGLISH -> "Record ₹$pendingStr cash payment from $pName"
                    }
                } else {
                    when (style) {
                        VoiceLanguageStyle.HINDI -> "$pName का कितना बकाया है?"
                        VoiceLanguageStyle.HINGLISH -> "$pName ka kitna bakaya hai?"
                        VoiceLanguageStyle.ENGLISH -> "How much balance is pending from $pName?"
                    }
                }
            }
            activeWorks.isNotEmpty() && activeExpenses.isEmpty() -> when (style) {
                VoiceLanguageStyle.HINDI -> "आज 1500 का डीजल खर्च लिख दो"
                VoiceLanguageStyle.HINGLISH -> "Aaj 1500 ka diesel kharcha likh do"
                VoiceLanguageStyle.ENGLISH -> "Add ₹1500 diesel expense today"
            }
            userTools.size == 1 -> when (style) {
                VoiceLanguageStyle.HINDI -> "कल्टीवेटर टूल जोड़ो 600 के रेट से"
                VoiceLanguageStyle.HINGLISH -> "Cultivator tool add karo 600 rate se"
                VoiceLanguageStyle.ENGLISH -> "Add Cultivator tool at 600 rate"
            }
            activeExpenses.isNotEmpty() -> {
                val topCategory = activeExpenses
                    .groupingBy { it.category }
                    .eachCount()
                    .maxByOrNull { it.value }
                    ?.key ?: "Diesel"
                when (style) {
                    VoiceLanguageStyle.HINDI -> "इस महीने $topCategory पर कितना खर्च हुआ?"
                    VoiceLanguageStyle.HINGLISH -> "Is mahine $topCategory par kitna kharcha hua?"
                    VoiceLanguageStyle.ENGLISH -> "How much did I spend on $topCategory this month?"
                }
            }
            else -> when (style) {
                VoiceLanguageStyle.HINDI -> "आज 1500 का डीजल खर्च दर्ज करो"
                VoiceLanguageStyle.HINGLISH -> "Aaj 1500 ka diesel kharcha likh do"
                VoiceLanguageStyle.ENGLISH -> "Add ₹1500 diesel expense today"
            }
        }
        suggestions.add(slot2)

        // Slot 3: Business summary / insights adapted to real data volume
        val slot3 = when {
            stats.monthlyIncome > 0.0 || stats.totalExpenses > 0.0 -> when (style) {
                VoiceLanguageStyle.HINDI -> "इस महीने की कुल कमाई और मुनाफा बताओ"
                VoiceLanguageStyle.HINGLISH -> "Is mahine ka total earning aur profit batao"
                VoiceLanguageStyle.ENGLISH -> "Show my earning and profit summary this month"
            }
            stats.totalPendingAmount > 0.0 -> when (style) {
                VoiceLanguageStyle.HINDI -> "सबसे ज्यादा बकाया किस किसान का है?"
                VoiceLanguageStyle.HINGLISH -> "Sabse zyada bakaya kis kisan ka hai?"
                VoiceLanguageStyle.ENGLISH -> "Which farmers have pending payments?"
            }
            userTools.isNotEmpty() -> when (style) {
                VoiceLanguageStyle.HINDI -> "मेरे सभी टूल्स और उनके रेट बताओ"
                VoiceLanguageStyle.HINGLISH -> "Mere tools aur unke rates batao"
                VoiceLanguageStyle.ENGLISH -> "Show my tools and their saved rates"
            }
            else -> when (style) {
                VoiceLanguageStyle.HINDI -> "तुम मेरे ट्रैक्टर बिजनेस में क्या कर सकते हो?"
                VoiceLanguageStyle.HINGLISH -> "Tum mere tractor business mein kya kar sakte ho?"
                VoiceLanguageStyle.ENGLISH -> "What can you help me do in TractorMate?"
            }
        }
        suggestions.add(slot3)

        return suggestions.take(3)
    }

    private fun formatWholeOrDecimal(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            String.format(Locale.US, "%.0f", value)
        }
    }
}
