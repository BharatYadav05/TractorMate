package com.example.ui.screens

import android.content.Context
import android.content.ContextWrapper
import androidx.fragment.app.FragmentActivity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object Routes {
    const val SPLASH = "splash"
    const val ONBOARDING = "onboarding"
    const val PIN_LOCK = "pin_lock"
    const val MAIN_APP = "main_app"
    
    // Bottom bar routes
    const val HOME = "home"
    const val FARMERS = "farmers"
    const val ADD = "add"
    const val REPORTS = "reports"
    const val SETTINGS = "settings"
}

fun formatTractorNo(input: String): String {
    val cleaned = input.filter { it.isLetterOrDigit() }.take(10)
    val sb = StringBuilder()
    for (i in cleaned.indices) {
        val char = cleaned[i]
        val isExpectedLetter = (i == 0 || i == 1 || i == 4 || i == 5)
        val isExpectedDigit = (i == 2 || i == 3 || i == 6 || i == 7 || i == 8 || i == 9)
        if (isExpectedLetter && char.isLetter()) {
            sb.append(char.uppercaseChar())
        } else if (isExpectedDigit && char.isDigit()) {
            sb.append(char)
        }
    }
    return sb.toString()
}

fun capitalizeWords(input: String): String {
    if (input.isEmpty()) return ""
    val chars = input.toCharArray()
    var capitalizeNext = true
    for (i in chars.indices) {
        if (chars[i].isWhitespace()) {
            capitalizeNext = true
        } else if (capitalizeNext) {
            chars[i] = chars[i].uppercaseChar()
            capitalizeNext = false
        }
    }
    return String(chars)
}

fun capitalizeSentences(input: String): String {
    if (input.isEmpty()) return ""
    val chars = input.toCharArray()
    var capitalizeNext = true
    for (i in chars.indices) {
        if (chars[i] == '.' || chars[i] == '?' || chars[i] == '!') {
            capitalizeNext = true
        } else if (chars[i].isLetter()) {
            if (capitalizeNext) {
                chars[i] = chars[i].uppercaseChar()
                capitalizeNext = false
            }
        }
    }
    return String(chars)
}

fun filterTextOnly(input: String): String {
    return input.filter { it.isLetter() || it.isWhitespace() }
}

fun filterNoDigits(input: String): String {
    return input.filter { !it.isDigit() }
}

fun filterDecimal(input: String): String {
    var hasDot = false
    return input.filter { char ->
        if (char.isDigit()) {
            true
        } else if (char == '.' && !hasDot) {
            hasDot = true
            true
        } else {
            false
        }
    }
}

fun filterInteger(input: String): String {
    return input.filter { it.isDigit() }
}

fun Context.findActivity(): FragmentActivity? {
    var currentContext = this
    while (currentContext is ContextWrapper) {
        if (currentContext is FragmentActivity) {
            return currentContext
        }
        currentContext = currentContext.baseContext
    }
    return null
}

fun formatCurrency(amount: Double): String {
    return String.format(Locale.getDefault(), "%,.2f", amount)
}

fun formatDate(timestamp: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

fun isTimestampInSelectedMonth(timestamp: Long, selectedMonthStr: String): Boolean {
    val sdf = SimpleDateFormat("MMMM yyyy", Locale.getDefault())
    val dateStr = sdf.format(Date(timestamp))
    return dateStr.equals(selectedMonthStr, ignoreCase = true)
}

fun formatArea(area: Double, unit: String): String {
    if (unit.equals("Bigha", ignoreCase = true)) {
        val bigha = area.toInt()
        val bissa = Math.round((area - bigha) * 20.0).toInt()
        return if (bissa > 0) {
            "$bigha Bigha $bissa Bissa"
        } else {
            "$bigha Bigha"
        }
    }
    val formattedArea = String.format(Locale.getDefault(), "%.2f", area)
    val trimmed = if (formattedArea.endsWith(".00")) {
        formattedArea.substring(0, formattedArea.length - 3)
    } else if (formattedArea.contains(".") && formattedArea.endsWith("0")) {
        formattedArea.substring(0, formattedArea.length - 1)
    } else {
        formattedArea
    }
    return "$trimmed $unit"
}

fun getStartOfDay(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    return cal.timeInMillis
}

fun getStartOfMonth(): Long {
    val cal = Calendar.getInstance()
    cal.set(Calendar.DAY_OF_MONTH, 1)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    return cal.timeInMillis
}
