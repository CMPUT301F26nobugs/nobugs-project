// Purpose: Defines lottery lifecycle, waitlist entries, and lottery form conversion.
// Known outstanding issues: None recorded.
package com.example.dascamp.model

/**
 * Where a lottery is: OPEN (taking entrants), DRAWN (winners are booking), COMPLETED (over).
 */
enum class LotteryStatus { OPEN, DRAWN, COMPLETED }

/** The status as text for the screen, like "Open". */
fun LotteryStatus.label(): String = when (this) {
    LotteryStatus.OPEN -> "Open"
    LotteryStatus.DRAWN -> "Booking in progress"
    LotteryStatus.COMPLETED -> "Completed"
}

/**
* Where one entrant sits on one lottery: waiting, selected, not selected, declined, booked, or expired.
*/
enum class WaitlistStatus { WAITING, SELECTED, NOT_SELECTED, DECLINED, BOOKED, EXPIRED }

/** The status as text for the screen, like "Selected". */
fun WaitlistStatus.label(): String = when (this) {
    WaitlistStatus.WAITING -> "On the waiting list"
    WaitlistStatus.SELECTED -> "Selected"
    WaitlistStatus.NOT_SELECTED -> "Not selected"
    WaitlistStatus.DECLINED -> "Declined"
    WaitlistStatus.BOOKED -> "Reserved"
    WaitlistStatus.EXPIRED -> "Offer expired"
}

/**
 * One entrant on a lottery's waiting list.
 *
 * @property entrantId the entrant's user id
 * @property name the name shown on the list
 * @property joinedAt when they joined, so the list can be shown in join order
 * @property status where they are in the lottery
 * @property responseDeadlineAt epoch milliseconds by which a selected entrant must respond, or null if none is set
 */
data class WaitlistEntrant(
    val entrantId: String = "",
    val name: String = "",
    val joinedAt: String = "",
    val status: WaitlistStatus = WaitlistStatus.WAITING,
    /** Epoch milliseconds by which this selected entrant must respond. */
    val responseDeadlineAt: Long? = null
)

/**
 * A lottery posted by the owner.
 * [campsiteIds] can hold more than one campsite
 * [winnerCount] is how many people are offered a spot.
 *
 * @property id unique lottery identifier
 * @property creatorId profile ID of the owner who created the lottery
 * @property name lottery name shown in the app
 * @property campsiteIds campsite listing IDs included in this lottery
 * @property registrationStart first date entrants may join, formatted as `yyyy-MM-dd`
 * @property registrationEnd last date entrants may join, formatted as `yyyy-MM-dd`
 * @property bookingStart first date selected entrants may book, formatted as `yyyy-MM-dd`
 * @property bookingEnd last date selected entrants may book, formatted as `yyyy-MM-dd`
 * @property winnerCount maximum number of entrants selected in each draw
 * @property responseWindowHours hours a selected entrant has to respond, capped by `bookingEnd`
 * @property waitlistCapacity maximum number of waiting entrants, or null for no cap
 * @property status current lottery lifecycle status
 * @property entrants entrants retained with their current lottery outcome status
 */
data class Lottery(
    val id: String = "",
    /** Owner who created the lottery; blank on older records until backfilled. */
    val creatorId: String = "",
    val name: String = "",
    val campsiteIds: List<String> = emptyList(),
    val registrationStart: String = "",
    val registrationEnd: String = "",
    val bookingStart: String = "",
    val bookingEnd: String = "",
    val winnerCount: Int = 0,
    /** Hours each selected entrant has to respond, capped by bookingEnd. */
    val responseWindowHours: Int = 24,
    val waitlistCapacity: Int? = null,
    val status: LotteryStatus = LotteryStatus.OPEN,
    val entrants: List<WaitlistEntrant> = emptyList()
)

/**
 * What the owner has typed in the lottery form. Everything is text until [toLottery] checks it.
 *
 * @property name lottery name entered by the owner
 * @property campsiteIds selected campsite listing IDs
 * @property registrationStart registration opening date
 * @property registrationEnd registration closing date
 * @property bookingStart booking opening date
 * @property bookingEnd booking closing date
 * @property winnerCount number of winners as text before validation
 * @property responseWindowHours response window in hours as text before validation
 * @property waitlistCapacity optional waitlist capacity as text; blank means unlimited
 */
data class LotteryFormState(
    val name: String = "",
    val campsiteIds: List<String> = emptyList(),
    val registrationStart: String = "",
    val registrationEnd: String = "",
    val bookingStart: String = "",
    val bookingEnd: String = "",
    val winnerCount: String = "5",
    val responseWindowHours: String = "24",
    val waitlistCapacity: String = ""
) {
    companion object {
        /**
         * Creates an editable form from a saved lottery.
         *
         * @param lottery lottery whose values should populate the form
         * @return form state with the lottery's current values
         */
        fun from(lottery: Lottery) = LotteryFormState(
            name = lottery.name,
            campsiteIds = lottery.campsiteIds,
            registrationStart = lottery.registrationStart,
            registrationEnd = lottery.registrationEnd,
            bookingStart = lottery.bookingStart,
            bookingEnd = lottery.bookingEnd,
            winnerCount = lottery.winnerCount.toString(),
            responseWindowHours = lottery.responseWindowHours.toString(),
            waitlistCapacity = lottery.waitlistCapacity?.toString().orEmpty()
        )
    }

    /**
     * Checks the registration period, the booking period, the winner count,
     * and the optional waitlist cap before a lottery is stored.
     * Booking has to start after registration ends: people are drawn first,
     * then the selected entrants reserve
     *
     * @param id ID to assign to the built lottery
     * @param status initial lottery status
     * @param entrants current waitlist entries
     * @param validCampsiteIds campsite IDs that still exist
     * @param organizerCampsiteIds optional campsite IDs owned by the organizer
     * @return the built lottery, or an error describing invalid form data
     */
    fun toLottery(
        id: String,
        status: LotteryStatus,
        entrants: List<WaitlistEntrant>,
        validCampsiteIds: Set<String>,
        organizerCampsiteIds: Set<String>? = null
    ): LotteryBuild {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) return LotteryBuild(null, "Enter a name for this lottery")
        if (campsiteIds.isEmpty()) {
            return LotteryBuild(null, "Choose at least one campsite")
        }
        if (campsiteIds.any { it !in validCampsiteIds }) {
            return LotteryBuild(null, "One of the selected campsites no longer exists")
        }
        // US 02.04.08: a lottery can include other owners' campsites, but the
        // organizer still has to put at least one of their own sites in it.
        if (organizerCampsiteIds != null && campsiteIds.none { it in organizerCampsiteIds }) {
            return LotteryBuild(
                null,
                "Include at least one of your own campsites. Other owners' campsites can be added as well."
            )
        }
        if (invalidDate(registrationStart) || invalidDate(registrationEnd)) {
            return LotteryBuild(null, "Enter the registration period")
        }
        if (registrationEnd < registrationStart) {
            return LotteryBuild(null, "Registration has to end on or after it starts")
        }
        if (invalidDate(bookingStart) || invalidDate(bookingEnd)) {
            return LotteryBuild(null, "Enter the booking period")
        }
        if (bookingEnd < bookingStart) {
            return LotteryBuild(null, "Booking has to end on or after it starts")
        }
        if (bookingStart <= registrationEnd) {
            return LotteryBuild(null, "Booking has to start after registration ends")
        }
        val winners = winnerCount.trim().toIntOrNull()
        if (winners == null || winners < 1) {
            return LotteryBuild(null, "Enter how many winners to draw")
        }
        val responseHours = responseWindowHours.trim().toIntOrNull()
        if (responseHours == null || responseHours < 1) {
            return LotteryBuild(null, "Response window must be at least 1 hour")
        }
        val capText = waitlistCapacity.trim()
        val capacity = if (capText.isEmpty()) null else capText.toIntOrNull()
        if (capText.isNotEmpty() && (capacity == null || capacity < 1)) {
            return LotteryBuild(null, "Waitlist capacity has to be at least 1, or blank for no limit")
        }
        val waitingCount = entrants.count { it.status == WaitlistStatus.WAITING }
        if (capacity != null && capacity < waitingCount) {
            return LotteryBuild(
                null,
                "Capacity cannot be lower than ${waitingCount}"
            )
        }
        return LotteryBuild(
            Lottery(
                id = id,
                name = trimmedName,
                campsiteIds = campsiteIds.distinct(),
                registrationStart = registrationStart.trim(),
                registrationEnd = registrationEnd.trim(),
                bookingStart = bookingStart.trim(),
                bookingEnd = bookingEnd.trim(),
                winnerCount = winners,
                responseWindowHours = responseHours,
                waitlistCapacity = capacity,
                status = status,
                entrants = entrants
            ),
            null
        )
    }
}

/**
 * The result of checking a lottery form.
 *
 * @property lottery the finished lottery, or null if the form had a problem
 * @property error what to fix, or null if it worked
 */
data class LotteryBuild(val lottery: Lottery?, val error: String?)
