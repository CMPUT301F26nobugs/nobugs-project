// Purpose: Formats and parses dates used in campsite and reservation screens.
// Known outstanding issues: None recorded.
package com.example.dascamp.screens

import java.text.DateFormat
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Formats a stored yyyy-MM-dd date for display, preserving invalid input as-is. */
fun formatDateForDisplay(value: String): String =
    parseStoredDate(value)?.let { formatPattern("MMMM d, yyyy", it) } ?: value

/** Formats a date range compactly when both dates are in the same month and year. */
fun formatDateRangeForDisplay(start: String, end: String): String {
    val startDate = parseStoredDate(start)
    val endDate = parseStoredDate(end)
    if (startDate == null || endDate == null) {
        return "${formatDateForDisplay(start)} – ${formatDateForDisplay(end)}"
    }

    val startCalendar = Calendar.getInstance(utcTimeZone).apply { time = startDate }
    val endCalendar = Calendar.getInstance(utcTimeZone).apply { time = endDate }
    val sameMonthAndYear =
        startCalendar.get(Calendar.YEAR) == endCalendar.get(Calendar.YEAR) &&
            startCalendar.get(Calendar.MONTH) == endCalendar.get(Calendar.MONTH)

    return if (sameMonthAndYear) {
        "${formatPattern("MMMM d", startDate)}–${formatPattern("d, yyyy", endDate)}"
    } else {
        "${formatDateForDisplay(start)} – ${formatDateForDisplay(end)}"
    }
}

/** Formats an epoch-millisecond timestamp for display in a consistent, readable form. */
fun formatDateTimeForDisplay(epochMillis: Long): String =
    DateFormat.getDateTimeInstance(
        DateFormat.MEDIUM,
        DateFormat.SHORT,
        Locale.US
    ).format(Date(epochMillis))

/** Formats a timestamp string, returning null when it is not a valid epoch value. */
fun formatTimestampForDisplay(value: String): String? =
    value.toLongOrNull()?.let(::formatDateTimeForDisplay)

private val utcTimeZone: TimeZone
    get() = TimeZone.getTimeZone("UTC")

private fun parseStoredDate(value: String): Date? {
    if (!value.matches(Regex("""\d{4}-\d{2}-\d{2}"""))) return null
    val position = ParsePosition(0)
    val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        isLenient = false
        timeZone = utcTimeZone
    }.parse(value, position)
    return parsed?.takeIf { position.index == value.length }
}

private fun formatPattern(pattern: String, date: Date): String =
    SimpleDateFormat(pattern, Locale.US).apply {
        timeZone = utcTimeZone
    }.format(date)
