// Purpose: Contains shared lottery draw, response-deadline, and booking-close rules.
// Known outstanding issues: Date and time decisions use the device's current clock.
package com.example.dascamp.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.Random
import java.util.UUID

/**
 * Result of applying shared lottery draw rules.
 *
 * @property lottery updated lottery, or null when the operation failed
 * @property notifications result notifications to save
 * @property error reason the operation could not be completed, or null on success
 */
data class LotteryDrawResult(
    val lottery: Lottery? = null,
    val notifications: List<Notification> = emptyList(),
    val error: String? = null
)

/** Shared draw and booking-close rules used by the owner action and scheduled worker. */
object LotteryDrawRules {
    /**
     * Draws winners for a lottery, or closes it if booking has ended (US 02.05.01).
     * Used by the owner's "draw now" button and by the background worker.
     *
     * @param lottery the lottery to draw
     * @param today today's date, like "2027-05-01"
     * @param now the current time in milliseconds
     * @param requesterId who asked for the draw
     * @param manual true if the owner pressed draw now, false for the automatic draw
     * @param random the random picker, so tests can control it
     * @return the updated lottery and its notifications, or an error
     */
    fun draw(
        lottery: Lottery,
        today: String,
        now: Long,
        requesterId: String,
        manual: Boolean,
        random: Random = Random()
    ): LotteryDrawResult {
        if (manual && lottery.creatorId != requesterId) {
            return LotteryDrawResult(error = "Only the lottery creator can draw winners")
        }
        if (manual && lottery.creatorId.isBlank()) {
            return LotteryDrawResult(error = "The lottery creator has not been recorded")
        }
        if (lottery.status == LotteryStatus.COMPLETED) {
            return LotteryDrawResult(error = "Lottery is complete")
        }
        if (today > lottery.bookingEnd) {
            return LotteryDrawResult(error = "The booking period has ended")
        }
        if (!manual && lottery.status == LotteryStatus.OPEN && today <= lottery.registrationEnd) {
            return LotteryDrawResult(error = "Registration has not ended")
        }

        val bookingStart = if (manual && today < lottery.bookingStart) today else lottery.bookingStart
        val normalized = lottery.entrants.map { entrant ->
            if (entrant.status != WaitlistStatus.SELECTED) return@map entrant
            val deadline = entrant.responseDeadlineAt ?: responseDeadline(lottery, now)
            if (deadline <= now) {
                entrant.copy(status = WaitlistStatus.EXPIRED, responseDeadlineAt = null)
            } else {
                entrant.copy(responseDeadlineAt = deadline)
            }
        }
        val occupiedOffers = normalized.count {
            it.status == WaitlistStatus.SELECTED || it.status == WaitlistStatus.BOOKED
        }
        val vacancies = (lottery.winnerCount - occupiedOffers).coerceAtLeast(0)
        if (vacancies == 0) {
            return LotteryDrawResult(error = "There are no winner spots to fill")
        }

        val selectedIds = normalized
            .filter { it.status == WaitlistStatus.WAITING }
            .shuffled(random)
            .take(vacancies)
            .map { it.entrantId }
            .toSet()
        if (selectedIds.isEmpty()) {
            return LotteryDrawResult(error = "There are no waiting entrants to draw")
        }

        val updatedEntrants = normalized.map { entrant ->
            if (entrant.entrantId in selectedIds) {
                entrant.copy(
                    status = WaitlistStatus.SELECTED,
                    responseDeadlineAt = responseDeadline(lottery, now)
                )
            } else {
                entrant
            }
        }
        val updatedLottery = lottery.copy(
            status = LotteryStatus.DRAWN,
            bookingStart = bookingStart,
            entrants = updatedEntrants
        )
        val notifications = updatedEntrants
            .filter { it.entrantId in selectedIds }
            .map { entrant ->
                outcomeNotification(lottery, entrant, selected = true)
            }
        return LotteryDrawResult(updatedLottery, notifications)
    }

    /**
     * Completes a lottery after its booking period and notifies never-selected entrants.
     *
     * @param lottery lottery to complete
     * @return updated lottery and loss notifications, or an error if already complete
     */
    fun finishBooking(lottery: Lottery): LotteryDrawResult {
        if (lottery.status == LotteryStatus.COMPLETED) {
            return LotteryDrawResult(error = "Lottery is complete")
        }
        val waiting = lottery.entrants.filter { it.status == WaitlistStatus.WAITING }
        val entrants = lottery.entrants.map { entrant ->
            when (entrant.status) {
                WaitlistStatus.WAITING -> entrant.copy(status = WaitlistStatus.NOT_SELECTED)
                WaitlistStatus.SELECTED -> entrant.copy(
                    status = WaitlistStatus.EXPIRED,
                    responseDeadlineAt = null
                )
                else -> entrant
            }
        }
        val notifications = waiting.map { entrant ->
            outcomeNotification(lottery, entrant, selected = false)
        }
        return LotteryDrawResult(
            lottery = lottery.copy(status = LotteryStatus.COMPLETED, entrants = entrants),
            notifications = notifications
        )
    }

    /** Marks selected offers past their response deadline so the owner can draw replacements. */
    fun expireOffers(lottery: Lottery, now: Long): Lottery? {
        var changed = false
        val entrants = lottery.entrants.map { entrant ->
            if (entrant.status != WaitlistStatus.SELECTED) return@map entrant
            val deadline = entrant.responseDeadlineAt ?: responseDeadline(lottery, now)
            when {
                deadline <= now -> {
                    changed = true
                    entrant.copy(status = WaitlistStatus.EXPIRED, responseDeadlineAt = null)
                }
                entrant.responseDeadlineAt == null -> {
                    changed = true
                    entrant.copy(responseDeadlineAt = deadline)
                }
                else -> entrant
            }
        }
        return if (changed) lottery.copy(entrants = entrants) else null
    }
    /** @return today's date in `yyyy-MM-dd` format. */
    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun outcomeNotification(
        lottery: Lottery,
        entrant: WaitlistEntrant,
        selected: Boolean
    ) = Notification(
        id = UUID.randomUUID().toString(),
        lotteryId = lottery.id,
        recipientName = entrant.name,
        recipientId = entrant.entrantId,
        message = if (selected) {
            "You won the lottery: ${lottery.name}"
        } else {
            "You were not selected for: ${lottery.name}"
        },
        sentAt = System.currentTimeMillis().toString(),
        type = if (selected) NotificationType.WIN else NotificationType.LOSE,
        winCelebrationDismissed = !selected
    )

    private fun responseDeadline(lottery: Lottery, now: Long): Long {
        val windowEnd = now + lottery.responseWindowHours.coerceAtLeast(1).toLong() * 60L * 60L * 1000L
        val endOfBooking = try {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(lottery.bookingEnd)
                ?: return windowEnd
            Calendar.getInstance().apply {
                time = date
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            }.timeInMillis
        } catch (_: Exception) {
            windowEnd
        }
        return minOf(windowEnd, endOfBooking)
    }
}
