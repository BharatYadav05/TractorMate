package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

const val MAX_USER_TOOLS = 100

/**
 * User-defined tractor tool / implement stored in app settings and synced to Firestore.
 * Supports up to [MAX_USER_TOOLS] (100) custom tools with optional default rate and billing mode.
 */
data class TractorTool(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val defaultRate: Double = 0.0,
    val billingType: String = BILLING_AREA
) {
    val isFixedBilling: Boolean
        get() = billingType.equals(BILLING_FIXED, ignoreCase = true)

    companion object {
        const val BILLING_AREA = "AREA"
        const val BILLING_FIXED = "FIXED"

        fun normalizeBillingType(raw: String?): String {
            val cleaned = raw?.trim()?.uppercase().orEmpty()
            return if (cleaned == BILLING_FIXED || cleaned == "DIRECT" || cleaned == "FLAT") {
                BILLING_FIXED
            } else {
                BILLING_AREA
            }
        }

        fun serializeList(tools: List<TractorTool>): String {
            val arr = JSONArray()
            tools.take(MAX_USER_TOOLS).forEach { tool ->
                val obj = JSONObject().apply {
                    put("id", tool.id)
                    put("name", tool.name.trim())
                    put("defaultRate", tool.defaultRate.coerceAtLeast(0.0))
                    put("billingType", normalizeBillingType(tool.billingType))
                }
                arr.put(obj)
            }
            return arr.toString()
        }

        fun deserializeList(json: String?): List<TractorTool> {
            if (json.isNullOrBlank()) return emptyList()
            return try {
                val arr = JSONArray(json)
                val result = mutableListOf<TractorTool>()
                val seenNames = mutableSetOf<String>()
                for (i in 0 until arr.length()) {
                    if (result.size >= MAX_USER_TOOLS) break
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    if (name.isBlank()) continue
                    val key = name.lowercase()
                    if (!seenNames.add(key)) continue
                    val id = obj.optString("id", "").trim().ifBlank { UUID.randomUUID().toString() }
                    val rate = obj.optDouble("defaultRate", 0.0)
                        .takeIf { !it.isNaN() && it.isFinite() && it >= 0.0 } ?: 0.0
                    val billing = normalizeBillingType(obj.optString("billingType", BILLING_AREA))
                    result.add(
                        TractorTool(
                            id = id,
                            name = name,
                            defaultRate = rate,
                            billingType = billing
                        )
                    )
                }
                result
            } catch (_: Exception) {
                emptyList()
            }
        }

        /**
         * Matches a spoken or typed tool name against the user's configured tools.
         * Checks exact case-insensitive match first, then partial/contains match.
         */
        fun findMatchingTool(tools: List<TractorTool>, rawQuery: String): TractorTool? {
            val query = rawQuery.trim()
            if (query.isBlank() || tools.isEmpty()) return null

            tools.find { it.name.equals(query, ignoreCase = true) }?.let { return it }

            val lowerQuery = query.lowercase()
            tools.find { tool ->
                val lowerTool = tool.name.lowercase()
                lowerTool.contains(lowerQuery) || lowerQuery.contains(lowerTool)
            }?.let { return it }

            // Common Hindi/Devanagari transliteration aliases matched ONLY against tools the user actually owns
            val aliasGroups = listOf(
                listOf("rotavator", "रोटावेटर", "rota"),
                listOf("cultivator", "कल्टीवेटर", "culti", "tiller", "जुताई"),
                listOf("trolley", "ट्रॉली", "trali"),
                listOf("thresher", "थ्रेशर", "मड़ाई"),
                listOf("harrow", "हैरो"),
                listOf("plough", "plow", "हल"),
                listOf("seeder", "सीडर", "बुवाई"),
                listOf("laser", "लेजर", "leveler", "लेवलर")
            )
            val matchedGroup = aliasGroups.find { group -> group.any { alias -> lowerQuery.contains(alias) } }
            if (matchedGroup != null) {
                tools.find { tool ->
                    val lowerTool = tool.name.lowercase()
                    matchedGroup.any { alias -> lowerTool.contains(alias) }
                }?.let { return it }
            }

            return null
        }
    }
}
