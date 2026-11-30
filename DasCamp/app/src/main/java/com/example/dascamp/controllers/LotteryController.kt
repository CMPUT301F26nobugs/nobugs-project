// Purpose: Coordinates lottery creation, editing, waitlist participation, and drawing.
// Known outstanding issues: Scheduled draws depend on Android background work.
package com.example.dascamp.controllers

import com.example.dascamp.model.CampStore
import com.example.dascamp.model.Lottery
import com.example.dascamp.model.LotteryDrawRules
import com.example.dascamp.model.LotteryStatus
import com.example.dascamp.model.WaitlistEntrant
import com.example.dascamp.model.WaitlistStatus
import java.util.Random

/**
 * Handles lottery waitlists and winner draws for DasCamp.
 *
 * Entrants join or leave a waiting list through the booking period. The owner
 * can draw early or fill declined/expired offers, while scheduled draws use
 * the same selection rules after registration ends.
 *
 * @property store the campsite / lottery data source
 */
class LotteryController(private val store: CampStore) {

    private fun today(): String {
        val formatter = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        return formatter.format(java.util.Date())
    }

    /** True only while an OPEN lottery is accepting interest from entrants. */
    fun registrationOpen(lottery: Lottery): Boolean =
        lottery.status == LotteryStatus.OPEN &&
                today() >= lottery.registrationStart && today() <= lottery.registrationEnd

    /** Waitlist membership remains open through the booking period. */
    fun waitlistOpen(lottery: Lottery): Boolean =
        lottery.status != LotteryStatus.COMPLETED &&
                today() >= lottery.registrationStart && today() <= lottery.bookingEnd
    /**
     * Returns every entrant currently on the given lottery waitlist.
     *
     * @param lotteryId the lottery document id
     * @return the waitlist entries, or an empty list if the lottery is missing
     */
    fun waitlist(lotteryId: String): List<WaitlistEntrant> =
        store.lotteries.find { it.id == lotteryId }?.entrants.orEmpty()

    /**
     * Adds the signed-in user to a lottery waiting list.
     *
     * Fails if the booking period is closed, the list is full, or the user
     * is already waiting.
     *
     * @param lottery the lottery to join
     * @param entrantName display name stored on the waitlist entry
     * @return null on success, or an error message if join fails
     */
    fun joinWaitlist(lottery: Lottery, entrantName: String): String? {
        val user = store.currentUser ?: return "Sign up first"
        if (!waitlistOpen(lottery)) return "Lottery is closed"
        if (lottery.entrants.any { it.entrantId == user.id }) {
            return "Already on the waiting list"
        }
        val cap = lottery.waitlistCapacity
        val waitingCount = lottery.entrants.count { it.status == WaitlistStatus.WAITING }
        if (cap != null && waitingCount >= cap) return "Waiting list is full"

        store.updateLottery(
            lottery.copy(
                entrants = lottery.entrants + WaitlistEntrant(
                    entrantId = user.id,
                    name = entrantName.ifBlank { user.displayName() },
                    joinedAt = System.currentTimeMillis().toString(),
                    status = WaitlistStatus.WAITING
                )
            )
        )
        return null
    }

    /**
     * Removes the signed-in user from a lottery waiting list.
     *
     * @param lottery the lottery to leave
     * @return null on success, or an error message if leave fails
     */
    fun leaveWaitlist(lottery: Lottery): String? {
        val user = store.currentUser ?: return "Sign up first"
        if (!waitlistOpen(lottery)) return "Lottery is closed"
        if (lottery.entrants.none {
                it.entrantId == user.id && it.status == WaitlistStatus.WAITING
            }) {
            return "Not on this waiting list"
        }
        store.updateLottery(
            lottery.copy(entrants = lottery.entrants.filterNot { it.entrantId == user.id })
        )
        return null
    }

    /**
     * Draws initial winners after registration closes, draws replacements for
     * declined or expired offers, and notifies never-selected entrants when
     * the booking period ends.
     *
     * Newly selected entrants get [NotificationType.WIN]. Waiting entrants
     * remain eligible until booking ends, when they receive [NotificationType.LOSE].
     *
     * @param lottery the lottery to draw
     * @param random optional RNG so tests can be deterministic
     * @return null on success, or an error message if draw is not allowed
     */
    fun drawWinners(lottery: Lottery, random: Random = Random()): String? {
        val now = System.currentTimeMillis()
        val result = if (today() > lottery.bookingEnd) {
            LotteryDrawRules.finishBooking(lottery)
        } else {
            LotteryDrawRules.draw(
                lottery = lottery,
                today = today(),
                now = now,
                requesterId = store.uid,
                manual = false,
                random = random
            )
        }
        val updated = result.lottery ?: return result.error
        store.updateLottery(updated)
        result.notifications.forEach(store::addNotification)
        return null
    }

    /** Starts an owner-initiated draw in a Firestore transaction. */
    fun drawNow(lotteryId: String) = store.drawLotteryNow(lotteryId, store.uid)

}
