package com.example.services.ai

import com.example.data.Expense
import com.example.data.Payment
import com.example.data.WorkEntry
import com.example.utils.AppLanguage

enum class MandatoryField {
    DATE,
    CUSTOMER,
    AMOUNT,
    WORK_TYPE,
    PAYMENT_METHOD,
    CATEGORY
}

sealed interface VoiceValidationResult {
    data object Valid : VoiceValidationResult
    data class Invalid(
        val missingFields: List<MandatoryField>,
        val errorMessage: String
    ) : VoiceValidationResult
}

/**
 * Validates parsed voice JSON drafts and database entities before persisting to Room/Firestore.
 * Guarantees mandatory fields ('date', 'customer', 'amount', 'workType', 'paymentMethod', 'category')
 * are present and valid across all record types.
 */
object VoiceRecordValidator {
    // 2000-01-01T00:00:00Z — protects against zero, negative, or corrupt epoch timestamps
    private const val MIN_VALID_EPOCH_MS = 946_684_800_000L
    // Allow up to 2 days ahead for minor device timezone/clock skew
    private const val MAX_FUTURE_SKEW_MS = 2L * 24L * 60L * 60L * 1000L

    fun isValidDate(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        return timestampMillis >= MIN_VALID_EPOCH_MS && timestampMillis <= (nowMillis + MAX_FUTURE_SKEW_MS)
    }

    fun isValidAmount(amount: Double): Boolean {
        return !amount.isNaN() && !amount.isInfinite() && amount > 0.0
    }

    fun validateFarmerForSave(
        draft: VoiceFarmerDraft,
        appLanguage: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): VoiceValidationResult {
        val missing = mutableListOf<MandatoryField>()
        if (draft.name.trim().isBlank()) missing.add(MandatoryField.CUSTOMER)
        if (!isValidDate(draft.createdAt, nowMillis)) missing.add(MandatoryField.DATE)
        return buildResult(missing, appLanguage)
    }

    fun validateUpdateFarmerForSave(
        draft: VoiceUpdateFarmerDraft,
        appLanguage: AppLanguage
    ): VoiceValidationResult {
        val missing = mutableListOf<MandatoryField>()
        if (draft.farmerId <= 0L || draft.name.trim().isBlank()) {
            missing.add(MandatoryField.CUSTOMER)
        }
        return buildResult(missing, appLanguage)
    }

    fun validateWorkForSave(
        draft: VoiceWorkDraft,
        appLanguage: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): VoiceValidationResult {
        val missing = mutableListOf<MandatoryField>()
        if (!isValidDate(draft.date, nowMillis)) missing.add(MandatoryField.DATE)
        if (draft.farmerName.trim().isBlank()) missing.add(MandatoryField.CUSTOMER)
        if (draft.workType.trim().isBlank()) missing.add(MandatoryField.WORK_TYPE)

        val computedAmount = draft.area * draft.rate
        if (!isValidAmount(draft.area) || !isValidAmount(draft.rate) || !isValidAmount(computedAmount)) {
            missing.add(MandatoryField.AMOUNT)
        }
        return buildResult(missing, appLanguage)
    }

    fun validateWorkEntryBeforeDbInsert(
        entry: WorkEntry,
        customerName: String,
        appLanguage: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): VoiceValidationResult {
        val missing = mutableListOf<MandatoryField>()
        if (!isValidDate(entry.date, nowMillis)) missing.add(MandatoryField.DATE)
        if (entry.farmerId <= 0L || customerName.trim().isBlank()) missing.add(MandatoryField.CUSTOMER)
        if (entry.workType.trim().isBlank()) missing.add(MandatoryField.WORK_TYPE)
        if (!isValidAmount(entry.amount) || !isValidAmount(entry.area) || !isValidAmount(entry.rate)) {
            missing.add(MandatoryField.AMOUNT)
        }
        return buildResult(missing, appLanguage)
    }

    fun validatePaymentForSave(
        draft: VoicePaymentDraft,
        appLanguage: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): VoiceValidationResult {
        val missing = mutableListOf<MandatoryField>()
        if (!isValidDate(draft.date, nowMillis)) missing.add(MandatoryField.DATE)
        if (draft.farmerName.trim().isBlank()) missing.add(MandatoryField.CUSTOMER)
        if (!isValidAmount(draft.amount)) missing.add(MandatoryField.AMOUNT)
        if (draft.paymentMethod.trim().isBlank()) missing.add(MandatoryField.PAYMENT_METHOD)
        return buildResult(missing, appLanguage)
    }

    fun validatePaymentEntryBeforeDbInsert(
        payment: Payment,
        customerName: String,
        appLanguage: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): VoiceValidationResult {
        val missing = mutableListOf<MandatoryField>()
        if (!isValidDate(payment.date, nowMillis)) missing.add(MandatoryField.DATE)
        if (payment.farmerId <= 0L || customerName.trim().isBlank()) missing.add(MandatoryField.CUSTOMER)
        if (!isValidAmount(payment.amount)) missing.add(MandatoryField.AMOUNT)
        if (payment.paymentMethod.trim().isBlank()) missing.add(MandatoryField.PAYMENT_METHOD)
        return buildResult(missing, appLanguage)
    }

    fun validateExpenseForSave(
        draft: VoiceExpenseDraft,
        appLanguage: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): VoiceValidationResult {
        val missing = mutableListOf<MandatoryField>()
        if (!isValidDate(draft.date, nowMillis)) missing.add(MandatoryField.DATE)
        if (draft.category.trim().isBlank()) missing.add(MandatoryField.CATEGORY)
        if (!isValidAmount(draft.amount)) missing.add(MandatoryField.AMOUNT)
        return buildResult(missing, appLanguage)
    }

    fun validateExpenseEntryBeforeDbInsert(
        expense: Expense,
        appLanguage: AppLanguage,
        nowMillis: Long = System.currentTimeMillis()
    ): VoiceValidationResult {
        val missing = mutableListOf<MandatoryField>()
        if (!isValidDate(expense.date, nowMillis)) missing.add(MandatoryField.DATE)
        if (expense.category.trim().isBlank()) missing.add(MandatoryField.CATEGORY)
        if (!isValidAmount(expense.amount)) missing.add(MandatoryField.AMOUNT)
        return buildResult(missing, appLanguage)
    }

    fun validateToolForSave(
        draft: VoiceToolDraft,
        existingToolNames: List<String>,
        appLanguage: AppLanguage
    ): VoiceValidationResult {
        val trimmedName = draft.name.trim()
        if (trimmedName.isBlank()) {
            val msg = if (appLanguage == AppLanguage.HINDI) {
                "कृपया टूल का नाम दर्ज करें।"
            } else {
                "Please enter a tool name."
            }
            return VoiceValidationResult.Invalid(listOf(MandatoryField.WORK_TYPE), msg)
        }
        if (draft.defaultRate.isNaN() || draft.defaultRate.isInfinite() || draft.defaultRate < 0.0) {
            val msg = if (appLanguage == AppLanguage.HINDI) {
                "कृपया सही रेट दर्ज करें।"
            } else {
                "Please enter a valid rate (0 or higher)."
            }
            return VoiceValidationResult.Invalid(listOf(MandatoryField.AMOUNT), msg)
        }
        val alreadyExists = existingToolNames.any { it.equals(trimmedName, ignoreCase = true) }
        if (draft.action == VoiceToolAction.ADD && !alreadyExists && existingToolNames.size >= com.example.data.MAX_USER_TOOLS) {
            val msg = if (appLanguage == AppLanguage.HINDI) {
                "अधिकतम 100 टूल्स की सीमा पूरी हो चुकी है।"
            } else {
                "Maximum limit of 100 tools reached."
            }
            return VoiceValidationResult.Invalid(listOf(MandatoryField.WORK_TYPE), msg)
        }
        if (draft.action == VoiceToolAction.DELETE && !alreadyExists) {
            val msg = if (appLanguage == AppLanguage.HINDI) {
                "हटाने के लिए '$trimmedName' टूल आपकी सूची में नहीं मिला।"
            } else {
                "Tool '$trimmedName' was not found in your tools list."
            }
            return VoiceValidationResult.Invalid(listOf(MandatoryField.WORK_TYPE), msg)
        }
        return VoiceValidationResult.Valid
    }

    fun getFieldDisplayName(field: MandatoryField, appLanguage: AppLanguage): String {
        return if (appLanguage == AppLanguage.HINDI) {
            when (field) {
                MandatoryField.DATE -> "तारीख (Date)"
                MandatoryField.CUSTOMER -> "किसान / ग्राहक (Customer)"
                MandatoryField.AMOUNT -> "राशि (Amount)"
                MandatoryField.WORK_TYPE -> "टूल / काम का प्रकार"
                MandatoryField.PAYMENT_METHOD -> "भुगतान का माध्यम"
                MandatoryField.CATEGORY -> "खर्च की श्रेणी"
            }
        } else {
            when (field) {
                MandatoryField.DATE -> "Date"
                MandatoryField.CUSTOMER -> "Customer"
                MandatoryField.AMOUNT -> "Amount"
                MandatoryField.WORK_TYPE -> "Tool / Work Type"
                MandatoryField.PAYMENT_METHOD -> "Payment Mode"
                MandatoryField.CATEGORY -> "Expense Category"
            }
        }
    }

    private fun buildResult(missing: List<MandatoryField>, appLanguage: AppLanguage): VoiceValidationResult {
        return if (missing.isEmpty()) {
            VoiceValidationResult.Valid
        } else {
            val labels = missing.joinToString(", ") { getFieldDisplayName(it, appLanguage) }
            val msg = if (appLanguage == AppLanguage.HINDI) {
                "सहेजने से पहले ये ज़रूरी जानकारी भरें: $labels।"
            } else {
                "Cannot save record. Required fields missing or invalid: $labels."
            }
            VoiceValidationResult.Invalid(missingFields = missing, errorMessage = msg)
        }
    }
}
