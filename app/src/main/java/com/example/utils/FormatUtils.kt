package com.example.utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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
