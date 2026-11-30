// Purpose: Unit tests for model and controller behavior at the final checkpoint.
// Known outstanding issues: Coverage is limited to the scenarios in this suite.
package com.example.dascamp

import com.example.dascamp.controllers.AdminController
import com.example.dascamp.controllers.CampsiteController
import com.example.dascamp.controllers.LotteryController
import com.example.dascamp.controllers.LotteryNotificationAudience
import com.example.dascamp.controllers.LotteryProposalController
import com.example.dascamp.controllers.MessageController
import com.example.dascamp.controllers.NotificationsController
import com.example.dascamp.controllers.ProfileController
import com.example.dascamp.controllers.QrCodeController
import com.example.dascamp.controllers.ReservationController
import com.example.dascamp.controllers.ReservationCsv
import com.example.dascamp.controllers.ReviewController
import com.example.dascamp.controllers.ScheduleController
import com.example.dascamp.model.Campsite
import com.example.dascamp.model.CampsiteReview
import com.example.dascamp.model.DateRange
import com.example.dascamp.model.Lottery
import com.example.dascamp.model.LotteryDrawRules
import com.example.dascamp.model.LotteryProposalAction
import com.example.dascamp.model.LotteryProposalStatus
import com.example.dascamp.model.LotteryStatus
import com.example.dascamp.model.Notification
import com.example.dascamp.model.NotificationType
import com.example.dascamp.model.OwnerApplicationStatus
import com.example.dascamp.model.Reservation
import com.example.dascamp.model.ReservationStatus
import com.example.dascamp.model.Role
import com.example.dascamp.model.User
import com.example.dascamp.model.WaitlistEntrant
import com.example.dascamp.model.WaitlistStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * JUnit tests for the final checkpoint user stories.
 *
 * Every test builds its own FakeCampStore, so tests never affect each other
 * and nothing touches Firestore.
 *
 * Dates: "2020-..." is always in the past and "2099-..." is always in the future,
 * so the tests pass on any day they are run.
 */
class FinalCheckPointTest {

    private val ownerId = "owner-1"
    private val otherOwnerId = "owner-2"
    private val entrantId = "entrant-1"
    private val otherEntrantId = "entrant-2"

    // helpers

    private fun makeStore(uid: String): FakeCampStore {
        val store = FakeCampStore(uid)
        store.addUser(User(id = ownerId, firstName = "Owen", lastName = "Owner", owner = true))
        store.addUser(User(id = otherOwnerId, firstName = "Olga", lastName = "Owner", owner = true))
        store.addUser(User(id = entrantId, firstName = "Ada", lastName = "Entrant"))
        store.addUser(User(id = otherEntrantId, firstName = "Ben", lastName = "Entrant"))
        store.addCampsite(makeCampsite("camp-A", "Lake View", "Banff", 4, ownerId))
        store.addCampsite(makeCampsite("camp-B", "Pine Ridge", "Jasper", 8, ownerId))
        return store
    }

    private fun makeCampsite(id: String, name: String, location: String, maxGuests: Int, owner: String): Campsite {
        return Campsite(
            id = id,
            ownerId = owner,
            name = name,
            location = location,
            maxOccupancy = maxGuests,
            tags = listOf("lake"),
            availability = listOf(DateRange("2099-06-01", "2099-08-31"))
        )
    }

    private fun makeLottery(campsiteIds: List<String>, status: LotteryStatus, entrants: List<WaitlistEntrant>): Lottery {
        return Lottery(
            id = "lot-1",
            name = "Summer draw",
            campsiteIds = campsiteIds,
            registrationStart = "2020-01-01",
            registrationEnd = "2020-01-02",
            bookingStart = "2099-06-01",
            bookingEnd = "2099-08-31",
            winnerCount = 1,
            status = status,
            entrants = entrants
        )
    }

    private fun adaWon(): List<WaitlistEntrant> {
        return listOf(WaitlistEntrant(entrantId = entrantId, name = "Ada", status = WaitlistStatus.SELECTED))
    }

    private fun adaWaiting(): List<WaitlistEntrant> {
        return listOf(WaitlistEntrant(entrantId = entrantId, name = "Ada", status = WaitlistStatus.WAITING))
    }

    private fun makeReservation(id: String, entrant: String, start: String, end: String, status: ReservationStatus): Reservation {
        return Reservation(
            id = id,
            campsiteId = "camp-A",
            campsiteName = "Lake View",
            entrantId = entrant,
            entrantName = "Ada Entrant",
            startDate = start,
            endDate = end,
            status = status
        )
    }

    private fun findCampsite(store: FakeCampStore, id: String): Campsite? {
        for (campsite in store.campsites) {
            if (campsite.id == id) {
                return campsite
            }
        }
        return null
    }

    private fun adaBooks(store: FakeCampStore, campsiteId: String, start: String, end: String, guests: Int): String? {
        val controller = ScheduleController(store)
        val campsite = findCampsite(store, campsiteId)
        assertNotNull(campsite)
        return controller.reserveDates(
            campsite = campsite!!,
            lottery = store.lotteries[0],
            entrantId = entrantId,
            entrantName = "Ada Entrant",
            startDate = start,
            endDate = end,
            guestCount = guests,
            rulesAccepted = true
        )
    }

    // ENTRANT

    @Test
    fun searchCampsites_byText_matchesNameLocationOrTag() {
        // US 01.01.01
        val store = makeStore(entrantId)
        val controller = CampsiteController(store)
        assertEquals(1, controller.searchCampsites(query = "pine").size)
        assertEquals(1, controller.searchCampsites(query = "banff").size)
        assertEquals(2, controller.searchCampsites(query = "lake").size)
    }

    @Test
    fun searchCampsites_byGuests_hidesSmallCampsites() {
        // US 01.01.02, 01.01.03
        val store = makeStore(entrantId)
        val controller = CampsiteController(store)
        val result = controller.searchCampsites(guests = 6)
        assertEquals(1, result.size)
        assertEquals("camp-B", result[0].id)
    }

    @Test
    fun searchCampsites_byDates_hidesFullyBookedCampsite() {
        // US 01.01.02
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-05", ReservationStatus.ACTIVE))
        val controller = CampsiteController(store)
        val result = controller.searchCampsites(startDate = "2099-06-01", endDate = "2099-06-05")
        assertEquals(1, result.size)
        assertEquals("camp-B", result[0].id)
    }

    @Test
    fun searchCampsites_minimumStayRequiresConsecutiveAvailableDays() {
        // US 01.01.02, date-range search
        val store = makeStore(entrantId)
        store.addReservation(
            makeReservation("res-1", entrantId, "2099-06-02", "2099-06-02", ReservationStatus.ACTIVE)
        )
        val controller = CampsiteController(store)

        val twoDayStay = controller.searchCampsites(
            query = "Lake View",
            startDate = "2099-06-01",
            endDate = "2099-06-03",
            minimumStayDays = 2
        )
        val oneDayStay = controller.searchCampsites(
            query = "Lake View",
            startDate = "2099-06-01",
            endDate = "2099-06-03",
            minimumStayDays = 1
        )

        assertTrue(twoDayStay.isEmpty())
        assertEquals(listOf("camp-A"), oneDayStay.map { it.id })
    }

    @Test
    fun searchCampsites_reversedDatesAndZeroMinimumStay_returnNoResults() {
        // US 01.01.02, invalid date-range filters
        val controller = CampsiteController(makeStore(entrantId))

        assertTrue(
            controller.searchCampsites(
                query = "Lake View",
                startDate = "2099-06-03",
                endDate = "2099-06-01"
            ).isEmpty()
        )
        assertTrue(
            controller.searchCampsites(
                query = "Lake View",
                startDate = "2099-06-01",
                endDate = "2099-06-03",
                minimumStayDays = 0
            ).isEmpty()
        )
    }

    @Test
    fun wonLottery_selectedEntrant_seesLotteryForEveryCampsiteInIt() {
        // US 01.04.01, 01.04.02
        val store = makeStore(entrantId)
        store.addLottery(makeLottery(listOf("camp-A", "camp-B"), LotteryStatus.DRAWN, adaWon()))
        val controller = ReservationController(store)
        assertNotNull(controller.wonLottery("camp-A"))
        assertNotNull(controller.wonLottery("camp-B"))
    }

    @Test
    fun wonLottery_entrantNotSelected_returnsNull() {
        // US 01.04.01
        val store = makeStore(otherEntrantId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val controller = ReservationController(store)
        assertNull(controller.wonLottery("camp-A"))
    }

    @Test
    fun reserveDates_chooseSecondCampsiteInMultiLottery_successful() {
        // US 01.04.02
        val store = makeStore(entrantId)
        store.addLottery(makeLottery(listOf("camp-A", "camp-B"), LotteryStatus.DRAWN, adaWon()))
        val error = adaBooks(store, "camp-B", "2099-06-10", "2099-06-12", 2)
        assertNull(error)
        assertEquals(1, store.reservations.size)
        assertEquals("camp-B", store.reservations[0].campsiteId)
        assertEquals(WaitlistStatus.BOOKED, store.lotteries[0].entrants[0].status)
    }

    @Test
    fun reserveDates_campsiteNotInLottery_unsuccessful() {
        // US 01.04.02
        val store = makeStore(entrantId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val error = adaBooks(store, "camp-B", "2099-06-10", "2099-06-12", 2)
        assertEquals("Choose a campsite included in this lottery", error)
    }

    @Test
    fun reserveDates_outsideBookingWindow_unsuccessful() {
        // US 01.04.01
        val store = makeStore(entrantId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val error = adaBooks(store, "camp-A", "2099-09-01", "2099-09-03", 2)
        assertEquals("Dates between 2099-06-01 and 2099-08-31", error)
    }

    @Test
    fun reserveDates_tooManyGuests_unsuccessful() {
        // US 01.04.01
        val store = makeStore(entrantId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val error = adaBooks(store, "camp-A", "2099-06-10", "2099-06-12", 9)
        assertEquals("Guest must be between 1 and 4", error)
    }

    @Test
    fun reserveDates_datesAlreadyBooked_unsuccessful() {
        // US 01.04.01 (first come, first served)
        val store = makeStore(entrantId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        store.addReservation(makeReservation("taken", otherEntrantId, "2099-06-11", "2099-06-11", ReservationStatus.ACTIVE))
        val error = adaBooks(store, "camp-A", "2099-06-10", "2099-06-12", 2)
        assertEquals("Unfortunately those dates are not available ", error)
    }

    @Test
    fun reserveDates_notSelected_unsuccessful() {
        // US 01.04.01
        val store = makeStore(entrantId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWaiting()))
        val error = adaBooks(store, "camp-A", "2099-06-10", "2099-06-12", 2)
        assertEquals("Only selected entrants can book this campsite", error)
    }

    @Test
    fun reserveDates_successful_sendsConfirmation() {
        // US 01.05.01
        val store = makeStore(entrantId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val error = adaBooks(store, "camp-A", "2099-06-10", "2099-06-12", 2)
        assertNull(error)
        assertEquals(1, store.notifications.size)
        val note = store.notifications[0]
        assertEquals(entrantId, note.recipientId)
        assertTrue(note.message.startsWith("Reservation confirmed"))
    }

    @Test
    fun decline_selectedEntrant_statusBecomesDeclined() {
        // US 01.04.03
        val store = makeStore(entrantId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val controller = ReservationController(store)
        controller.decline(store.lotteries[0])
        assertEquals(WaitlistStatus.DECLINED, store.lotteries[0].entrants[0].status)
        assertNull(controller.wonLottery("camp-A"))
    }

    @Test
    fun decline_entrantStillWaiting_nothingChanges() {
        // US 01.04.03
        val store = makeStore(entrantId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWaiting()))
        val controller = ReservationController(store)
        controller.decline(store.lotteries[0])
        assertEquals(WaitlistStatus.WAITING, store.lotteries[0].entrants[0].status)
    }

    @Test
    fun activeAndPast_splitByEndDate() {
        // US 01.06.01, 01.06.02
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("future", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE))
        store.addReservation(makeReservation("old", entrantId, "2020-06-01", "2020-06-03", ReservationStatus.ACTIVE))
        val controller = ReservationController(store)
        val active = controller.active()
        val past = controller.past()
        assertEquals(1, active.size)
        assertEquals("future", active[0].id)
        assertEquals(1, past.size)
        assertEquals("old", past[0].id)
    }

    @Test
    fun cancel_ownReservation_cancelledAndNotified() {
        // US 01.07.01, 01.07.02
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE))
        val controller = ReservationController(store)
        controller.cancel(store.reservations[0])
        assertEquals(ReservationStatus.CANCELLED, store.reservations[0].status)
        assertEquals(1, store.notifications.size)
        assertEquals(NotificationType.CANCELLATION, store.notifications[0].type)
    }

    @Test
    fun cancel_someoneElsesReservation_nothingChanges() {
        // US 01.07.01
        val store = makeStore(otherEntrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE))
        val controller = ReservationController(store)
        controller.cancel(store.reservations[0])
        assertEquals(ReservationStatus.ACTIVE, store.reservations[0].status)
    }

    @Test
    fun reservationCsv_hasHeaderAndRow() {
        // US 01.05.02, 01.07.02
        val reservation = makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE)
        val csv = ReservationCsv.build(reservation, "confirmed", 0L)
        val lines = csv.trim().lines()
        assertEquals(2, lines.size)
        assertTrue(lines[0].startsWith("event,reservationId,campsite"))
        assertTrue(lines[1].startsWith("confirmed,res-1,Lake View,Ada Entrant,2099-06-01,2099-06-03"))
    }

    @Test
    fun reservationCsv_commaInName_isQuoted() {
        // US 01.05.02
        val reservation = Reservation(
            id = "res-1",
            campsiteName = "Lake, View",
            entrantName = "Ada Entrant",
            startDate = "2099-06-01",
            endDate = "2099-06-03"
        )
        val csv = ReservationCsv.build(reservation, "confirmed", 0L)
        assertTrue(csv.contains("\"Lake, View\""))
    }

    @Test
    fun saveProfile_trimsAndSaves() {
        // US 01.07.03
        val store = makeStore(entrantId)
        val controller = ProfileController(store)
        controller.saveProfile(" Ada ", " Lovelace ", " ada@mail.com ", " 7801234567 ")
        val user = store.currentUser
        assertNotNull(user)
        assertEquals("Ada Lovelace", user!!.displayName())
        assertEquals("ada@mail.com", user.email)
        assertEquals("7801234567", user.phoneNumber)
    }

    @Test
    fun deleteProfile_removesUserReservationsAndWaitlists() {
        // US 01.08.01
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE))
        val bothWaiting = listOf(
            WaitlistEntrant(entrantId = entrantId, name = "Ada"),
            WaitlistEntrant(entrantId = otherEntrantId, name = "Ben")
        )
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.OPEN, bothWaiting))
        val controller = ProfileController(store)
        controller.deleteProfile()
        assertNull(store.userById(entrantId))
        assertEquals(ReservationStatus.CANCELLED, store.reservations[0].status)
        assertEquals(1, store.lotteries[0].entrants.size)
        assertEquals(otherEntrantId, store.lotteries[0].entrants[0].entrantId)
    }

    @Test
    fun setNotifications_off_inboxIsEmpty() {
        // US 01.10.01
        val store = makeStore(entrantId)
        val win = Notification(
            id = "n1",
            recipientId = entrantId,
            message = "hi",
            type = NotificationType.WIN,
            winCelebrationDismissed = false
        )
        store.addNotification(win)
        ProfileController(store).setNotifications(false)
        val user = store.currentUser
        assertNotNull(user)
        assertFalse(user!!.notificationsOn)
        assertEquals(0, NotificationsController(store).inbox().size)
        assertTrue(NotificationsController(store).pendingWinCelebrations().isEmpty())
    }

    @Test
    fun pendingWinCelebrations_showsUndismissedWinsOldestFirst() {
        // Separate win-celebration popup; the inbox remains newest-first
        val store = makeStore(entrantId)
        store.addNotification(
            Notification(
                id = "win-new",
                recipientId = entrantId,
                sentAt = "30",
                type = NotificationType.WIN,
                winCelebrationDismissed = false
            )
        )
        store.addNotification(
            Notification(
                id = "win-old",
                recipientId = entrantId,
                sentAt = "10",
                type = NotificationType.WIN,
                winCelebrationDismissed = false
            )
        )
        store.addNotification(
            Notification(
                id = "already-dismissed",
                recipientId = entrantId,
                sentAt = "5",
                type = NotificationType.WIN,
                winCelebrationDismissed = true
            )
        )
        store.addNotification(
            Notification(
                id = "loss",
                recipientId = entrantId,
                sentAt = "1",
                type = NotificationType.LOSE,
                winCelebrationDismissed = false
            )
        )

        val pending = NotificationsController(store).pendingWinCelebrations()

        assertEquals(listOf("win-old", "win-new"), pending.map { it.id })
    }

    @Test
    fun acknowledgeWinCelebration_dismissesPopupButKeepsInboxNotification() {
        val store = makeStore(entrantId)
        val win = Notification(
            id = "win-1",
            recipientId = entrantId,
            message = "You won",
            type = NotificationType.WIN,
            winCelebrationDismissed = false
        )
        store.addNotification(win)
        val controller = NotificationsController(store)

        controller.acknowledgeWinCelebration(win)

        assertTrue(controller.pendingWinCelebrations().isEmpty())
        assertEquals(1, controller.inbox().size)
        assertTrue(store.notifications.single().winCelebrationDismissed)
    }

    @Test
    fun ownerInbox_showsOwnerRequestsButNotEntrantLotteryResults() {
        // Owner and entrant inboxes have separate notification type filters
        val store = makeStore(ownerId)
        store.addNotification(
            Notification(
                id = "request",
                recipientId = ownerId,
                sentAt = "10",
                type = NotificationType.LOTTERY_USE_REQUEST
            )
        )
        store.addNotification(
            Notification(
                id = "proposal-update",
                recipientId = ownerId,
                sentAt = "20",
                type = NotificationType.LOTTERY_PROPOSAL_UPDATE
            )
        )
        store.addNotification(
            Notification(
                id = "entrant-win",
                recipientId = ownerId,
                sentAt = "30",
                type = NotificationType.WIN
            )
        )
        store.addNotification(
            Notification(
                id = "owner-message",
                recipientId = ownerId,
                sentAt = "40",
                type = NotificationType.OWNER_MESSAGE
            )
        )

        val controller = NotificationsController(store)

        assertEquals(
            listOf("proposal-update", "request"),
            controller.ownerInbox().map { it.id }
        )
        assertEquals(
            listOf("owner-message", "entrant-win"),
            controller.inbox().map { it.id }
        )
    }

    @Test
    fun inbox_showsOnlyMyNotifications_newestFirst() {
        // US 01.03.01, 01.03.02
        val store = makeStore(entrantId)
        store.addNotification(Notification(id = "old", recipientId = entrantId, sentAt = "1", type = NotificationType.LOSE))
        store.addNotification(Notification(id = "new", recipientId = entrantId, sentAt = "2", type = NotificationType.WIN))
        store.addNotification(Notification(id = "theirs", recipientId = otherEntrantId, sentAt = "3", type = NotificationType.WIN))
        val inbox = NotificationsController(store).inbox()
        assertEquals(2, inbox.size)
        assertEquals("new", inbox[0].id)
        assertEquals("old", inbox[1].id)
    }

    @Test
    fun dismiss_onlyRemovesMyOwnNotification() {
        // US 01.03.01
        val store = makeStore(entrantId)
        val mine = Notification(id = "mine", recipientId = entrantId)
        val theirs = Notification(id = "theirs", recipientId = otherEntrantId)
        store.addNotification(mine)
        store.addNotification(theirs)
        val controller = NotificationsController(store)
        controller.dismiss(mine)
        controller.dismiss(theirs)
        assertEquals(1, store.notifications.size)
        assertEquals("theirs", store.notifications[0].id)
    }

    @Test
    fun qrCode_textRoundTrip_givesCampsiteId() {
        // US 01.12.01, 02.02.01
        val qr = QrCodeController()
        val campsite = makeCampsite("camp-A", "Lake View", "Banff", 4, ownerId)
        val text = qr.qrText(campsite)
        assertEquals("dascamp:campsite:camp-A", text)
        assertEquals("camp-A", qr.campsiteIdFrom(text))
    }

    @Test
    fun qrCode_notDasCampCode_returnsNull() {
        // US 01.12.01
        val qr = QrCodeController()
        assertNull(qr.campsiteIdFrom("https://example.com"))
        assertNull(qr.campsiteIdFrom("dascamp:campsite:"))
    }

    @Test
    fun rate_finishedStay_savesReviewAndUpdatesAverage() {
        // US 01.13.01
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2020-06-01", "2020-06-03", ReservationStatus.ACTIVE))
        val controller = ReservationController(store)
        val error = controller.rate(store.reservations[0], 4)
        assertNull(error)
        assertEquals(4, store.reservations[0].rating)
        assertEquals(1, store.reviews.size)
        assertEquals(4, store.reviews[0].rating)
        val campsite = findCampsite(store, "camp-A")
        assertEquals(4.0, campsite!!.rating, 0.001)
    }

    @Test
    fun rate_stayNotFinished_unsuccessful() {
        // US 01.13.01
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE))
        val controller = ReservationController(store)
        val error = controller.rate(store.reservations[0], 4)
        assertEquals("You can rate after your stay ends", error)
    }

    @Test
    fun rate_twice_unsuccessful() {
        // US 01.13.01
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2020-06-01", "2020-06-03", ReservationStatus.ACTIVE))
        val controller = ReservationController(store)
        controller.rate(store.reservations[0], 4)
        val error = controller.rate(store.reservations[0], 2)
        assertEquals("You already rated this stay", error)
    }

    @Test
    fun rate_cancelledStay_unsuccessful() {
        // US 01.13.01
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2020-06-01", "2020-06-03", ReservationStatus.CANCELLED))
        val controller = ReservationController(store)
        val error = controller.rate(store.reservations[0], 4)
        assertEquals("Cancelled stays can't be rated", error)
    }

    @Test
    fun rate_outOfRange_unsuccessful() {
        // US 01.13.01
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2020-06-01", "2020-06-03", ReservationStatus.ACTIVE))
        val controller = ReservationController(store)
        val error = controller.rate(store.reservations[0], 6)
        assertEquals("Choose 1 to 5 stars", error)
    }

    @Test
    fun postReview_blankText_unsuccessful() {
        // US 01.13.02
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE))
        val controller = ReviewController(store)
        val error = controller.postReview("camp-A", 5, "   ")
        assertEquals("Write a review", error)
    }

    @Test
    fun postReview_secondTime_replacesFirst() {
        // US 01.13.02
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE))
        val controller = ReviewController(store)
        controller.postReview("camp-A", 5, "Great")
        controller.postReview("camp-A", 3, "Okay")
        assertEquals(1, store.reviews.size)
        assertEquals("Okay", store.reviews[0].body)
        val campsite = findCampsite(store, "camp-A")
        assertEquals(3.0, campsite!!.rating, 0.001)
    }

    @Test
    fun message_noReservationOrLottery_unsuccessful() {
        // US 01.14.01
        val store = makeStore(entrantId)
        val controller = MessageController(store)
        val error = controller.send(ownerId = ownerId, entrantId = entrantId, body = "Hi")
        assertEquals("You can message only someone connected to your lottery or reservation", error)
    }

    @Test
    fun message_blank_unsuccessful() {
        // US 01.14.01
        val store = makeStore(entrantId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE))
        val controller = MessageController(store)
        val error = controller.send("res-1", "  ")
        assertEquals("Write a message", error)
    }

    @Test
    fun message_withLottery_entrantSeesConversation() {
        // US 01.14.01
        val store = makeStore(entrantId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val controller = MessageController(store)
        val error = controller.send(ownerId = ownerId, entrantId = entrantId, body = "Hi", lotteryId = "lot-1")
        assertNull(error)
        val conversations = controller.entrantConversations()
        assertEquals(1, conversations.size)
        assertEquals(ownerId, conversations[0].ownerId)
        assertEquals("Owen Owner", conversations[0].otherName)
    }

    @Test
    fun message_ownerCanStartLotteryConversation() {
        // US 02.12.01, messaging wow factor
        val store = makeStore(ownerId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.OPEN, adaWaiting()))
        val controller = MessageController(store)

        val error = controller.send(
            ownerId = ownerId,
            entrantId = entrantId,
            body = "Please review the campsite rules.",
            lotteryId = "lot-1",
            fromOwner = true
        )

        assertNull(error)
        assertEquals(1, store.messages.size)
        assertEquals(ownerId, store.messages.single().senderId)
        assertEquals(entrantId, store.messages.single().receiverId)
        assertEquals(1, controller.ownerConversations().size)
        assertEquals("Ada", controller.ownerConversations().single().otherName)
    }

    @Test
    fun message_existingLotteryConversationRemainsReplyableAfterLeavingWaitlist() {
        // Existing pair conversations remain open after lottery participation ends
        val store = makeStore(entrantId)
        val lottery = makeLottery(listOf("camp-A"), LotteryStatus.OPEN, adaWaiting())
        store.addLottery(lottery)
        val controller = MessageController(store)

        assertNull(
            controller.send(
                ownerId = ownerId,
                entrantId = entrantId,
                body = "First message",
                lotteryId = lottery.id
            )
        )
        store.updateLottery(lottery.copy(entrants = emptyList()))

        assertNull(
            controller.send(
                ownerId = ownerId,
                entrantId = entrantId,
                body = "Follow-up after leaving"
            )
        )
        assertEquals(2, store.messages.size)

        val ownerStore = makeStore(ownerId)
        ownerStore.addMessage(store.messages[0].copy(sentAt = "10"))
        ownerStore.addMessage(store.messages[1].copy(sentAt = "20"))
        val ownerConversation = MessageController(ownerStore).ownerConversations().single()
        assertEquals("Follow-up after leaving", ownerConversation.latestMessage.body)
    }

    // OWNER

    @Test
    fun reject_ownCampsite_cancelledWithReasonAndEntrantNotified() {
        // US 02.08.01
        val store = makeStore(ownerId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE))
        val controller = ReservationController(store)
        val error = controller.reject(store.reservations[0], "Forest fire")
        assertNull(error)
        assertEquals(ReservationStatus.CANCELLED, store.reservations[0].status)
        assertEquals("Forest fire", store.reservations[0].cancelReason)
        assertEquals(1, store.notifications.size)
        assertEquals(entrantId, store.notifications[0].recipientId)
        assertEquals(NotificationType.CANCELLATION, store.notifications[0].type)
    }

    @Test
    fun reject_blankReason_unsuccessful() {
        // US 02.08.01
        val store = makeStore(ownerId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE))
        val controller = ReservationController(store)
        val error = controller.reject(store.reservations[0], " ")
        assertEquals("Enter a reason for rejecting", error)
    }

    @Test
    fun reject_notMyCampsite_unsuccessful() {
        // US 02.08.01
        val store = makeStore(otherOwnerId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.ACTIVE))
        val controller = ReservationController(store)
        val error = controller.reject(store.reservations[0], "Fire")
        assertEquals("You can only reject reservations at your own campsites", error)
    }

    @Test
    fun reject_alreadyCancelled_unsuccessful() {
        // US 02.08.01
        val store = makeStore(ownerId)
        store.addReservation(makeReservation("res-1", entrantId, "2099-06-01", "2099-06-03", ReservationStatus.CANCELLED))
        val controller = ReservationController(store)
        val error = controller.reject(store.reservations[0], "Fire")
        assertEquals("Only active reservations can be rejected", error)
    }

    @Test
    fun drawWinners_registrationNotOver_unsuccessful() {
        // US 02.05.01
        val store = makeStore(ownerId)
        val lottery = Lottery(
            id = "lot-1",
            campsiteIds = listOf("camp-A"),
            registrationStart = "2020-01-01",
            registrationEnd = "2099-01-01",
            bookingStart = "2099-06-01",
            bookingEnd = "2099-08-31",
            winnerCount = 1,
            status = LotteryStatus.OPEN
        )
        val error = LotteryController(store).drawWinners(lottery)
        assertEquals("Registration has not ended", error)
    }

    @Test
    fun drawWinners_completedLottery_unsuccessful() {
        // US 02.05.01
        val store = makeStore(ownerId)
        val lottery = makeLottery(listOf("camp-A"), LotteryStatus.COMPLETED, adaWon())
        val error = LotteryController(store).drawWinners(lottery)
        assertEquals("Lottery is complete", error)
    }

    @Test
    fun drawWinners_drawsOnlyWinnerCount() {
        // US 02.05.01
        val store = makeStore(ownerId)
        val bothWaiting = listOf(
            WaitlistEntrant(entrantId = entrantId, name = "Ada"),
            WaitlistEntrant(entrantId = otherEntrantId, name = "Ben")
        )
        val lottery = makeLottery(listOf("camp-A"), LotteryStatus.OPEN, bothWaiting)
        store.addLottery(lottery)
        val error = LotteryController(store).drawWinners(lottery)
        assertNull(error)
        assertEquals(LotteryStatus.DRAWN, store.lotteries[0].status)
        var selected = 0
        for (entrant in store.lotteries[0].entrants) {
            if (entrant.status == WaitlistStatus.SELECTED) {
                selected = selected + 1
            }
        }
        assertEquals(1, selected)
        assertEquals(1, store.notifications.size)
        assertEquals(NotificationType.WIN, store.notifications[0].type)
    }

    @Test
    fun manualDraw_creatorCanDrawEarlyAndReceivesNormalWinResult() {
        // US 02.05.01, owner-initiated draw uses the shared draw rules
        val lottery = makeLottery(
            listOf("camp-A"),
            LotteryStatus.OPEN,
            listOf(
                WaitlistEntrant(entrantId = entrantId, name = "Ada"),
                WaitlistEntrant(entrantId = otherEntrantId, name = "Ben")
            )
        ).copy(
            creatorId = ownerId,
            bookingStart = "2099-06-01",
            bookingEnd = "9999-12-31"
        )

        val result = LotteryDrawRules.draw(
            lottery = lottery,
            today = LotteryDrawRules.today(),
            now = System.currentTimeMillis(),
            requesterId = ownerId,
            manual = true,
            random = Random(0)
        )

        assertNull(result.error)
        assertEquals(LotteryStatus.DRAWN, result.lottery?.status)
        assertEquals(LotteryDrawRules.today(), result.lottery?.bookingStart)
        assertEquals(1, result.lottery?.entrants?.count { it.status == WaitlistStatus.SELECTED })
        assertEquals(1, result.notifications.size)
        assertEquals(NotificationType.WIN, result.notifications.single().type)
    }

    @Test
    fun manualDraw_nonCreatorIsRejected() {
        val lottery = makeLottery(listOf("camp-A"), LotteryStatus.OPEN, adaWaiting())
            .copy(creatorId = ownerId)

        val result = LotteryDrawRules.draw(
            lottery = lottery,
            today = LotteryDrawRules.today(),
            now = System.currentTimeMillis(),
            requesterId = otherOwnerId,
            manual = true,
            random = Random(0)
        )

        assertEquals("Only the lottery creator can draw winners", result.error)
        assertNull(result.lottery)
        assertTrue(result.notifications.isEmpty())
    }

    @Test
    fun drawWinners_afterBookingEnds_completesAndSendsLose() {
        // US 02.05.01, 01.03.02
        val store = makeStore(ownerId)
        val lottery = Lottery(
            id = "lot-1",
            campsiteIds = listOf("camp-A"),
            registrationStart = "2020-01-01",
            registrationEnd = "2020-01-02",
            bookingStart = "2020-02-01",
            bookingEnd = "2020-03-01",
            winnerCount = 1,
            status = LotteryStatus.DRAWN,
            entrants = listOf(WaitlistEntrant(entrantId = otherEntrantId, name = "Ben", status = WaitlistStatus.WAITING))
        )
        store.addLottery(lottery)
        val error = LotteryController(store).drawWinners(lottery)
        assertNull(error)
        assertEquals(LotteryStatus.COMPLETED, store.lotteries[0].status)
        assertEquals(WaitlistStatus.NOT_SELECTED, store.lotteries[0].entrants[0].status)
        assertEquals(1, store.notifications.size)
        assertEquals(NotificationType.LOSE, store.notifications[0].type)
    }

    @Test
    fun sendLotteryMessage_waitingAudience_onlyWaitingEntrantsGetIt() {
        // US 02.10.01, 02.10.02
        val store = makeStore(ownerId)
        val entrants = listOf(
            WaitlistEntrant(entrantId = entrantId, name = "Ada", status = WaitlistStatus.SELECTED),
            WaitlistEntrant(entrantId = otherEntrantId, name = "Ben", status = WaitlistStatus.WAITING)
        )
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, entrants))
        val controller = NotificationsController(store)
        val result = controller.sendLotteryMessage("lot-1", LotteryNotificationAudience.ALL_WAITLIST, "Hello")
        assertNull(result.error)
        assertEquals(1, result.sentCount)
        assertEquals(1, store.notifications.size)
        assertEquals(otherEntrantId, store.notifications[0].recipientId)
        assertEquals(ownerId, store.notifications[0].senderId)
    }

    @Test
    fun sendLotteryMessage_allParticipants_shareOneBatch() {
        // US 02.10.02
        val store = makeStore(ownerId)
        val bothWaiting = listOf(
            WaitlistEntrant(entrantId = entrantId, name = "Ada"),
            WaitlistEntrant(entrantId = otherEntrantId, name = "Ben")
        )
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.OPEN, bothWaiting))
        val controller = NotificationsController(store)
        controller.sendLotteryMessage("lot-1", LotteryNotificationAudience.ALL_PARTICIPANTS, "Hello")
        assertEquals(2, store.notifications.size)
        assertEquals(store.notifications[0].batchId, store.notifications[1].batchId)
    }

    @Test
    fun sendLotteryMessage_notMyLottery_unsuccessful() {
        // US 02.10.01
        val store = makeStore(otherOwnerId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val controller = NotificationsController(store)
        val result = controller.sendLotteryMessage("lot-1", LotteryNotificationAudience.ALL_PARTICIPANTS, "Hi")
        assertEquals("You can only message entrants for your own lottery", result.error)
    }

    @Test
    fun sendLotteryMessage_blankMessage_unsuccessful() {
        // US 02.10.01
        val store = makeStore(ownerId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val controller = NotificationsController(store)
        val result = controller.sendLotteryMessage("lot-1", LotteryNotificationAudience.ALL_PARTICIPANTS, " ")
        assertEquals("Enter a message", result.error)
    }

    @Test
    fun validateNoOverlap_sameCampsiteSameDates_unsuccessful() {
        // US 02.04.01, 02.04.08
        val store = makeStore(ownerId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val newLottery = Lottery(
            id = "lot-2",
            campsiteIds = listOf("camp-A"),
            bookingStart = "2099-06-01",
            bookingEnd = "2099-08-31",
            status = LotteryStatus.OPEN
        )
        val error = LotteryProposalController(store).validateNoOverlap(newLottery)
        assertNotNull(error)
    }

    @Test
    fun validateNoOverlap_differentCampsite_successful() {
        // US 02.04.01, 02.04.08
        val store = makeStore(ownerId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val newLottery = Lottery(
            id = "lot-2",
            campsiteIds = listOf("camp-B"),
            bookingStart = "2099-06-01",
            bookingEnd = "2099-08-31",
            status = LotteryStatus.OPEN
        )
        val error = LotteryProposalController(store).validateNoOverlap(newLottery)
        assertNull(error)
    }

    @Test
    fun validateNoOverlap_sharedAvailabilityBoundaryCountsAsOverlap() {
        // A single shared available date is an overlap under the current inclusive rule
        val store = makeStore(ownerId)
        store.addLottery(makeLottery(listOf("camp-A"), LotteryStatus.DRAWN, adaWon()))
        val candidate = Lottery(
            id = "lot-2",
            campsiteIds = listOf("camp-A"),
            bookingStart = "2099-08-31",
            bookingEnd = "2099-09-10",
            status = LotteryStatus.OPEN
        )

        assertNotNull(LotteryProposalController(store).validateNoOverlap(candidate))
    }

    @Test
    fun defaultApprovalDeadline_isDayBeforeRegistration() {
        // US 02.04.08
        val controller = LotteryProposalController(makeStore(ownerId))
        assertEquals("2099-04-30", controller.defaultApprovalDeadline("2099-05-01"))
    }

    private fun makeSharedStore(): FakeCampStore {
        val store = makeStore(ownerId)
        store.addCampsite(makeCampsite("camp-C", "Hilltop", "Hinton", 6, otherOwnerId))
        return store
    }

    private fun makeSharedLottery(campsiteIds: List<String>): Lottery {
        return Lottery(
            id = "shared-1",
            name = "Shared draw",
            campsiteIds = campsiteIds,
            registrationStart = "2099-05-01",
            registrationEnd = "2099-05-10",
            bookingStart = "2099-06-01",
            bookingEnd = "2099-08-31",
            winnerCount = 2
        )
    }

    @Test
    fun createProposal_twoOwners_pendingAndOtherOwnerNotified() {
        // US 02.04.08
        val store = makeSharedStore()
        val controller = LotteryProposalController(store)
        val result = controller.createProposal(makeSharedLottery(listOf("camp-A", "camp-C")), "2099-04-30")
        assertNull(result.error)
        assertEquals(1, store.lotteryProposals.size)
        assertEquals(LotteryProposalStatus.PENDING, store.lotteryProposals[0].status)
        assertEquals(1, store.notifications.size)
        assertEquals(otherOwnerId, store.notifications[0].recipientId)
        assertEquals(NotificationType.LOTTERY_USE_REQUEST, store.notifications[0].type)
    }

    @Test
    fun createProposal_multipleCampsitesFromOnePartnerOwnerNeedOneApproval() {
        // One owner approval covers all of that owner's selected campsites
        val store = makeSharedStore()
        store.addCampsite(makeCampsite("camp-D", "Creekside", "Hinton", 5, otherOwnerId))
        val controller = LotteryProposalController(store)

        val result = controller.createProposal(
            makeSharedLottery(listOf("camp-A", "camp-C", "camp-D")),
            "2099-04-30"
        )

        assertNull(result.error)
        val proposal = store.lotteryProposals.single()
        assertEquals(2, proposal.ownerApprovals.size)
        val partnerApproval = proposal.ownerApprovals.single { it.ownerId == otherOwnerId }
        assertEquals(setOf("camp-C", "camp-D"), partnerApproval.campsiteIds.toSet())
        assertEquals(1, store.notifications.count { it.recipientId == otherOwnerId })
    }

    @Test
    fun createProposal_onlyOneOwner_unsuccessful() {
        // US 02.04.08
        val store = makeSharedStore()
        val controller = LotteryProposalController(store)
        val result = controller.createProposal(makeSharedLottery(listOf("camp-A", "camp-B")), "2099-04-30")
        assertEquals("Select campsites from at least two owners.", result.error)
    }

    @Test
    fun createProposal_deadlineAfterRegistration_unsuccessful() {
        // US 02.04.08
        val store = makeSharedStore()
        val controller = LotteryProposalController(store)
        val result = controller.createProposal(makeSharedLottery(listOf("camp-A", "camp-C")), "2099-05-05")
        assertEquals("The approval deadline must be before registration starts.", result.error)
    }

    @Test
    fun respond_otherOwnerApproves_lotteryPublished() {
        // US 02.04.08
        val store = makeSharedStore()
        val controller = LotteryProposalController(store)
        controller.createProposal(makeSharedLottery(listOf("camp-A", "camp-C")), "2099-04-30")
        controller.respond("shared-1", otherOwnerId, true)
        assertEquals(LotteryProposalStatus.PUBLISHED, store.lotteryProposals[0].status)
        assertEquals(1, store.lotteries.size)
        assertEquals("shared-1", store.lotteries[0].id)
    }

    @Test
    fun respond_otherOwnerDeclines_proposalRejected() {
        // US 02.04.08
        val store = makeSharedStore()
        val controller = LotteryProposalController(store)
        controller.createProposal(makeSharedLottery(listOf("camp-A", "camp-C")), "2099-04-30")
        controller.respond("shared-1", otherOwnerId, false)
        assertEquals(LotteryProposalStatus.REJECTED, store.lotteryProposals[0].status)
        assertEquals(0, store.lotteries.size)
    }

    @Test
    fun respond_afterApprovalDeadline_marksProposalExpiredAndNotifiesOwners() {
        val store = makeSharedStore()
        val controller = LotteryProposalController(store)
        controller.createProposal(makeSharedLottery(listOf("camp-A", "camp-C")), "2099-04-30")
        val proposal = store.lotteryProposals.single().copy(approvalDeadlineAt = 0L)
        store.createLotteryProposal(proposal, emptyList())

        val result = controller.respond("shared-1", otherOwnerId, true).result

        assertEquals(LotteryProposalAction.EXPIRED, result)
        assertEquals(LotteryProposalStatus.EXPIRED, store.lotteryProposals.single().status)
        assertTrue(store.lotteries.isEmpty())
        val updateNotifications = store.notifications.filter {
            it.type == NotificationType.LOTTERY_PROPOSAL_UPDATE
        }
        assertEquals(setOf(ownerId, otherOwnerId), updateNotifications.map { it.recipientId }.toSet())
    }

    @Test
    fun cancelProposal_creator_cancelled() {
        // US 02.04.08
        val store = makeSharedStore()
        val controller = LotteryProposalController(store)
        controller.createProposal(makeSharedLottery(listOf("camp-A", "camp-C")), "2099-04-30")
        controller.cancel("shared-1", ownerId)
        assertEquals(LotteryProposalStatus.CANCELLED, store.lotteryProposals[0].status)
    }

    // ADMIN

    private fun makeStoreWithTwoReviews(): FakeCampStore {
        val store = makeStore(ownerId)
        store.addReview(CampsiteReview(id = "rev-1", campsiteId = "camp-A", entrantId = entrantId, rating = 1, body = "Rude!"))
        store.addReview(CampsiteReview(id = "rev-2", campsiteId = "camp-A", entrantId = otherEntrantId, rating = 5, body = "Great"))
        ReviewController(store).refreshCampsiteRating("camp-A")
        return store
    }

    @Test
    fun removeRating_averageIgnoresRemovedScore() {
        // US 03.09.01
        val store = makeStoreWithTwoReviews()
        assertEquals(3.0, findCampsite(store, "camp-A")!!.rating, 0.001)
        val error = AdminController(store).removeRating("rev-1")
        assertNull(error)
        assertEquals(5.0, findCampsite(store, "camp-A")!!.rating, 0.001)
        assertEquals(2, store.reviews.size)
    }

    @Test
    fun removeRating_twice_unsuccessful() {
        // US 03.09.01
        val store = makeStoreWithTwoReviews()
        val admin = AdminController(store)
        admin.removeRating("rev-1")
        val error = admin.removeRating("rev-1")
        assertEquals("That rating is already removed", error)
    }

    @Test
    fun removeReview_deletesItAndUpdatesAverage() {
        // US 03.10.01
        val store = makeStoreWithTwoReviews()
        val error = AdminController(store).removeReview("rev-1")
        assertNull(error)
        assertEquals(1, store.reviews.size)
        assertEquals("rev-2", store.reviews[0].id)
        assertEquals(1, findCampsite(store, "camp-A")!!.ratingCount)
    }

    @Test
    fun removeReview_missing_unsuccessful() {
        // US 03.10.01
        val store = makeStore(ownerId)
        val error = AdminController(store).removeReview("nope")
        assertEquals("Review not found", error)
    }

    @Test
    fun approveOwner_applicantBecomesOwner() {
        // US 03.07.01 (owner applications)
        val store = makeStore(entrantId)
        ProfileController(store).applyToBeOwner()
        assertEquals(OwnerApplicationStatus.PENDING, store.currentUser!!.ownerApplication)
        AdminController(store).approveOwner(store.currentUser!!)
        assertTrue(store.currentUser!!.owner)
    }

    @Test
    fun rejectOwner_applicantStaysEntrant() {
        // US 03.07.01
        val store = makeStore(entrantId)
        AdminController(store).rejectOwner(store.currentUser!!)
        assertFalse(store.currentUser!!.owner)
        assertEquals(OwnerApplicationStatus.DENIED, store.currentUser!!.ownerApplication)
    }

    @Test
    fun revokeOwnership_removesRoleAndCampsiteOwnership() {
        // US 03.07.01
        val store = makeStore(ownerId)
        AdminController(store).revokeOwnership(store.currentUser!!)
        assertFalse(store.currentUser!!.owner)
        for (campsite in store.campsites) {
            assertFalse(campsite.ownerId == ownerId)
        }
    }

    @Test
    fun adminUser_canAlsoBeOwnerAndEntrant() {
        // US 03.11.01
        val admin = User(id = "admin-1", admin = true, owner = true, entrant = true)
        assertTrue(admin.roles.contains(Role.ADMIN))
        assertTrue(admin.roles.contains(Role.OWNER))
        assertTrue(admin.roles.contains(Role.ENTRANT))
    }
}
