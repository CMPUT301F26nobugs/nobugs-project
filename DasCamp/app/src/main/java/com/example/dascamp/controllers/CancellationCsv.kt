// Purpose: Builds CSV text for reservation confirmations and cancellations.
// Known outstanding issues: None recorded.
package com.example.dascamp.controllers

import com.example.dascamp.model.Reservation

/**
 * Builds the downloadable CSV for a reservation confirmation or cancellation (US 01.05.02, 01.07.02).
 */
object ReservationCsv {
    private fun esc(v: String) =
        if (v.any { it == ',' || it == '"' || it == '\n' }) "\"" + v.replace("\"", "\"\"") + "\"" else v


    /**
     * Makes a CSV with one header line and one reservation line.
     *
     * @param r the reservation to write
     * @param event what happened, like "confirmed" or "cancelled"
     * @param at when it happened, in milliseconds
     * @return the CSV text, ready to save to a file
     */
    fun build(r: Reservation, event: String, at: Long = System.currentTimeMillis()): String {
        val header = "event,reservationId,campsite,entrant,startDate,endDate,guests,status,recordedAt"
        val time = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US)
            .format(java.util.Date(at))
        val row = listOf(
            event, r.id, r.campsiteName, r.entrantName, r.startDate, r.endDate,
            r.guestCount.toString(), r.status.name, time
        ).joinToString(",") { esc(it) }
        return "$header\n$row\n"
    }
}