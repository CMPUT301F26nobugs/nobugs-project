// Purpose: Instrumented UI tests for the main DasCamp user flows.
// Known outstanding issues: Coverage is limited to the scenarios in this suite.
package com.example.dascamp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.navigation.compose.rememberNavController
import com.example.dascamp.controllers.AdminController
import com.example.dascamp.controllers.CampsiteController
import com.example.dascamp.controllers.NotificationsController
import com.example.dascamp.controllers.ReservationController
import com.example.dascamp.model.CampStore
import com.example.dascamp.model.Campsite
import com.example.dascamp.model.CampsiteReview
import com.example.dascamp.model.Lottery
import com.example.dascamp.model.LotteryDrawResult
import com.example.dascamp.model.LotteryProposal
import com.example.dascamp.model.LotteryProposalAction
import com.example.dascamp.model.Notification
import com.example.dascamp.model.NotificationType
import com.example.dascamp.model.OwnerMessage
import com.example.dascamp.model.OwnerApplicationStatus
import com.example.dascamp.model.Reservation
import com.example.dascamp.model.ReservationStatus
import com.example.dascamp.model.User
import com.example.dascamp.screens.LotteryWinCelebrationHost
import com.example.dascamp.screens.adminScreens.AdminDashboard
import com.example.dascamp.screens.adminScreens.AdminOwnerApplications
import com.example.dascamp.screens.adminScreens.AdminProfileList
import com.example.dascamp.screens.adminScreens.NotificationLog
import com.example.dascamp.screens.adminScreens.RequestLog
import com.example.dascamp.screens.entrantScreens.CampsiteSection
import com.example.dascamp.screens.entrantScreens.EntrantCampsiteList
import com.example.dascamp.screens.entrantScreens.EntrantCampsiteScreen
import com.example.dascamp.screens.entrantScreens.EntrantNotificationList
import com.example.dascamp.screens.entrantScreens.EntrantReservationList
import com.example.dascamp.screens.ownerScreens.OwnerAddCampsite
import com.example.dascamp.screens.ownerScreens.OwnerCreateLottery
import com.example.dascamp.screens.ownerScreens.OwnerDashboard
import com.example.dascamp.ui.theme.DasCampTheme
import com.google.android.gms.tasks.Task
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * UI tests for DasCamp screens.
 * The screens are shown without a repository, so nothing touches Firestore.
 */
class DasCampUITest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun reservationList_opensOnActiveTab() {
        // US 01.06.01
        composeTestRule.setContent {
            DasCampTheme {
                EntrantReservationList(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Reservations").assertIsDisplayed()
        composeTestRule.onNodeWithText("No active reservations").assertIsDisplayed()
    }

    @Test
    fun reservationList_clickPast_showsPastReservations() {
        // US 01.06.02
        composeTestRule.setContent {
            DasCampTheme {
                EntrantReservationList(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Past").performClick()
        composeTestRule.onNodeWithText("No past reservations").assertIsDisplayed()
    }

    @Test
    fun campsiteScreen_noCampsiteOpen_showsNotFound() {
        // US 01.01.05
        composeTestRule.setContent {
            DasCampTheme {
                EntrantCampsiteScreen(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Campsite not found").assertIsDisplayed()
    }

    @Test
    fun addCampsite_publishEmptyForm_showsError() {
        // US 02.01.01
        composeTestRule.setContent {
            DasCampTheme {
                OwnerAddCampsite(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Add campsite").assertIsDisplayed()
        composeTestRule.onNodeWithText("Publish").performScrollTo()
        composeTestRule.onNodeWithText("Publish").performClick()
        composeTestRule.onNodeWithText("Enter a campsite name").assertExists()
    }

    @Test
    fun addCampsite_hasOptionalPhotoButton() {
        // US 02.01.02
        composeTestRule.setContent {
            DasCampTheme {
                OwnerAddCampsite(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Photo (optional)").performScrollTo()
        composeTestRule.onNodeWithText("Photo (optional)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Upload Photo").assertExists()
    }

    @Test
    fun campsiteSection_showsRules() {
        // US 01.01.05, 02.11.01
        composeTestRule.setContent {
            DasCampTheme {
                CampsiteSection("Rules and policies", "Quiet after 10pm")
            }
        }
        composeTestRule.onNodeWithText("Rules and policies").assertIsDisplayed()
        composeTestRule.onNodeWithText("Quiet after 10pm").assertIsDisplayed()
    }

    @Test
    fun campsiteSection_blankText_showsNothing() {
        // US 01.01.05
        composeTestRule.setContent {
            DasCampTheme {
                CampsiteSection("Rules and policies", "")
            }
        }
        composeTestRule.onNodeWithText("Rules and policies").assertDoesNotExist()
    }

    // ENTRANT

    @Test
    fun campsiteList_showsSearchBar() {
        // US 01.01.01, 01.01.03
        composeTestRule.setContent {
            DasCampTheme {
                EntrantCampsiteList(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Campsites").assertIsDisplayed()
        composeTestRule.onNodeWithText("Search Campsites").assertIsDisplayed()
        composeTestRule.onNodeWithText("No campsites match").assertIsDisplayed()
    }

    @Test
    fun campsiteList_clickFilter_showsFilters() {
        // US 01.01.02
        composeTestRule.setContent {
            DasCampTheme {
                EntrantCampsiteList(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Filter By:").performClick()
        composeTestRule.onNodeWithText("Filters").assertIsDisplayed()
        composeTestRule.onNodeWithText("Location:").assertIsDisplayed()
    }

    @Test
    fun notificationList_empty_showsNoNotifications() {
        // US 01.03.01, 01.03.02
        composeTestRule.setContent {
            DasCampTheme {
                EntrantNotificationList(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Notifications").assertIsDisplayed()
        composeTestRule.onNodeWithText("No notifications yet").assertIsDisplayed()
    }

    // OWNER

    @Test
    fun ownerDashboard_showsButtons() {
        // US 02.07.01, 02.10.02, 02.12.01
        composeTestRule.setContent {
            DasCampTheme {
                OwnerDashboard(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Notifications").assertIsDisplayed()
        composeTestRule.onNodeWithText("Messages").assertIsDisplayed()
        composeTestRule.onNodeWithText("Reservations").assertIsDisplayed()
    }

    @Test
    fun createLottery_publishEmptyForm_showsError() {
        // US 02.04.01
        composeTestRule.setContent {
            DasCampTheme {
                OwnerCreateLottery(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Create lottery").assertIsDisplayed()
        composeTestRule.onNodeWithText("Publish lottery").performScrollTo()
        composeTestRule.onNodeWithText("Publish lottery").performClick()
        composeTestRule.onNodeWithText("Enter a name for this lottery").assertExists()
    }

    // ADMIN

    @Test
    fun adminDashboard_showsButtons() {
        // US 03.07.01, 03.08.01, 03.12.01
        composeTestRule.setContent {
            DasCampTheme {
                AdminDashboard(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Owner applications").assertIsDisplayed()
        composeTestRule.onNodeWithText("Notification logs").assertIsDisplayed()
        composeTestRule.onNodeWithText("Message logs").assertIsDisplayed()
    }

    @Test
    fun notificationLog_showsCategories() {
        // US 03.08.01
        composeTestRule.setContent {
            DasCampTheme {
                NotificationLog(rememberNavController())
            }
        }
        composeTestRule.onNodeWithText("Notification Logs").assertIsDisplayed()
        composeTestRule.onNodeWithText("Win").assertExists()
        composeTestRule.onNodeWithText("Lose").assertExists()
        composeTestRule.onNodeWithText("Cancellation").assertExists()
        composeTestRule.onNodeWithText("Owner message").assertExists()
    }

    @Test
    fun campsiteList_searchShowsMatchesAndHidesNonMatches() {
        val store = UiTestCampStore("entrant-1")
        store.addCampsite(Campsite(
            id = "jasper",
            name = "Jasper Ridge",
            location = "Jasper",
            maxOccupancy = 4
        ))
        store.addCampsite(Campsite(
            id = "banff",
            name = "Banff Pines",
            location = "Banff",
            maxOccupancy = 6
        ))

        composeTestRule.setContent {
            DasCampTheme {
                EntrantCampsiteList(
                    navController = rememberNavController(),
                    campsiteController = CampsiteController(store)
                )
            }
        }

        composeTestRule.onNodeWithText("Jasper Ridge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Banff Pines").assertIsDisplayed()
        composeTestRule.onNode(hasSetTextAction()).performTextInput("Jasper")
        composeTestRule.onNodeWithText("Jasper Ridge").assertIsDisplayed()
        composeTestRule.onNodeWithText("Banff Pines").assertDoesNotExist()
    }

    @Test
    fun reservationList_populatedActiveAndPastTabsShowTheirReservations() {
        val store = UiTestCampStore("entrant-1")
        store.addReservation(Reservation(
            id = "active-1",
            campsiteId = "site-active",
            campsiteName = "Pine Camp",
            entrantId = "entrant-1",
            startDate = "2099-05-01",
            endDate = "2099-05-03",
            status = ReservationStatus.ACTIVE
        ))
        store.addReservation(Reservation(
            id = "past-1",
            campsiteId = "site-past",
            campsiteName = "Lake Camp",
            entrantId = "entrant-1",
            startDate = "2020-05-01",
            endDate = "2020-05-03",
            status = ReservationStatus.PAST
        ))

        composeTestRule.setContent {
            DasCampTheme {
                EntrantReservationList(
                    rememberNavController(),
                    ReservationController(store)
                )
            }
        }

        composeTestRule.onNodeWithText("Pine Camp").assertIsDisplayed()
        composeTestRule.onNodeWithText("Lake Camp").assertDoesNotExist()
        composeTestRule.onNodeWithText("Past").performClick()
        composeTestRule.onNodeWithText("Lake Camp").assertIsDisplayed()
        composeTestRule.onNodeWithText("Pine Camp").assertDoesNotExist()
    }

    @Test
    fun reservationList_cancelShowsConfirmationAndUpdatesReservation() {
        val store = UiTestCampStore("entrant-1")
        store.addUser(User(id = "entrant-1", firstName = "Taylor"))
        store.addReservation(Reservation(
            id = "active-1",
            campsiteId = "site-1",
            campsiteName = "Pine Camp",
            entrantId = "entrant-1",
            entrantName = "Taylor",
            startDate = "2099-05-01",
            endDate = "2099-05-03",
            status = ReservationStatus.ACTIVE
        ))

        composeTestRule.setContent {
            DasCampTheme {
                EntrantReservationList(
                    rememberNavController(),
                    ReservationController(store)
                )
            }
        }

        composeTestRule.onNodeWithText("Cancel reservation")
            .performScrollTo()
            .performClick()

        composeTestRule.onNodeWithText("Reservation cancelled").assertIsDisplayed()
        assertEquals(ReservationStatus.CANCELLED, store.reservations.single().status)
    }

    @Test
    fun reservationList_pastReservationCanBeRated() {
        val store = UiTestCampStore("entrant-1")
        store.addUser(User(id = "entrant-1", firstName = "Taylor"))
        store.addCampsite(Campsite(
            id = "site-1",
            ownerId = "owner-1",
            name = "Pine Camp"
        ))
        store.addReservation(Reservation(
            id = "past-1",
            campsiteId = "site-1",
            campsiteName = "Pine Camp",
            entrantId = "entrant-1",
            entrantName = "Taylor",
            startDate = "2020-05-01",
            endDate = "2020-05-03",
            status = ReservationStatus.PAST
        ))

        composeTestRule.setContent {
            DasCampTheme {
                EntrantReservationList(
                    rememberNavController(),
                    ReservationController(store)
                )
            }
        }

        composeTestRule.onNodeWithText("Past").performClick()
        composeTestRule.onNodeWithContentDescription("Rate 4 stars").performClick()
        composeTestRule.onNodeWithText("Thanks. You rated Pine Camp 4★").assertIsDisplayed()
        assertEquals(4, store.reservations.single().rating)
    }

    @Test
    fun winCelebration_replayAndDismissKeepNotificationInInbox() {
        val store = UiTestCampStore("entrant-1")
        store.addUser(User(id = "entrant-1", firstName = "Taylor"))
        store.addNotification(Notification(
            id = "win-1",
            recipientId = "entrant-1",
            message = "You won the lottery: Jasper Weekend",
            type = NotificationType.WIN,
            winCelebrationDismissed = false
        ))
        val controller = NotificationsController(store)

        composeTestRule.setContent {
            DasCampTheme {
                LotteryWinCelebrationHost(controller)
            }
        }

        composeTestRule.onNodeWithText("You won!").assertIsDisplayed()
        composeTestRule.onNodeWithText("You won the lottery: Jasper Weekend").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Replay confetti").performClick()
        composeTestRule.onNodeWithText("You won!").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dismiss").performClick()
        composeTestRule.onNodeWithText("You won!").assertDoesNotExist()

        assertEquals(1, store.notifications.size)
        assertTrue(store.notifications.single().winCelebrationDismissed)
    }

    @Test
    fun winCelebration_isSuppressedWhenNotificationsAreOff() {
        val store = UiTestCampStore("entrant-1")
        store.addUser(User(id = "entrant-1", notificationsOn = false))
        store.addNotification(Notification(
            id = "win-1",
            recipientId = "entrant-1",
            message = "You won the lottery: Jasper Weekend",
            type = NotificationType.WIN,
            winCelebrationDismissed = false
        ))

        composeTestRule.setContent {
            DasCampTheme {
                LotteryWinCelebrationHost(NotificationsController(store))
            }
        }

        composeTestRule.onNodeWithText("You won!").assertDoesNotExist()
        assertTrue(!store.notifications.single().winCelebrationDismissed)
    }

    @Test
    fun adminProfileList_ownerFilterShowsOnlyOwners() {
        val store = UiTestCampStore("admin-1")
        store.addUser(User(
            id = "entrant-1",
            firstName = "Avery",
            lastName = "Entrant",
            email = "avery@example.com"
        ))
        store.addUser(User(
            id = "owner-1",
            firstName = "Casey",
            lastName = "Owner",
            email = "casey@example.com",
            entrant = false,
            owner = true
        ))

        composeTestRule.setContent {
            DasCampTheme {
                AdminProfileList(rememberNavController(), store)
            }
        }

        composeTestRule.onNodeWithText("Avery Entrant").assertIsDisplayed()
        composeTestRule.onNodeWithText("Casey Owner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Owners").performClick()
        composeTestRule.onNodeWithText("Casey Owner").assertIsDisplayed()
        composeTestRule.onNodeWithText("Avery Entrant").assertDoesNotExist()
    }

    @Test
    fun adminOwnerApplications_approveUpdatesApplicantRole() {
        val store = UiTestCampStore("admin-1")
        store.addUser(User(
            id = "applicant-1",
            firstName = "Casey",
            lastName = "Applicant",
            email = "casey@example.com",
            ownerApplication = OwnerApplicationStatus.PENDING
        ))

        composeTestRule.setContent {
            DasCampTheme {
                AdminOwnerApplications(
                    rememberNavController(),
                    store,
                    AdminController(store)
                )
            }
        }

        composeTestRule.onNodeWithText("Casey Applicant").assertIsDisplayed()
        composeTestRule.onNodeWithText("Approve").performClick()
        assertTrue(store.users.single().owner)
        assertEquals(
            OwnerApplicationStatus.APPROVED,
            store.users.single().ownerApplication
        )
    }

    @Test
    fun adminWinLog_displaysPopulatedWinNotification() {
        val store = UiTestCampStore("admin-1")
        store.addNotification(Notification(
            id = "win-1",
            recipientName = "Taylor Entrant",
            recipientId = "entrant-1",
            message = "You won the lottery: Jasper Weekend",
            sentAt = "1760000000000",
            type = NotificationType.WIN
        ))

        composeTestRule.setContent {
            DasCampTheme {
                RequestLog(rememberNavController(), store)
            }
        }

        composeTestRule.onNodeWithText("Campsite Requests").assertIsDisplayed()
        composeTestRule.onNodeWithText("You won the lottery: Jasper Weekend").assertIsDisplayed()
        composeTestRule.onNodeWithText("To: Taylor Entrant").assertIsDisplayed()
    }
}

private class UiTestCampStore(override val uid: String) : CampStore {
    private val campsiteItems = mutableListOf<Campsite>()
    private val lotteryItems = mutableListOf<Lottery>()
    private val proposalItems = mutableListOf<LotteryProposal>()
    private val reservationItems = mutableListOf<Reservation>()
    private val notificationItems = mutableListOf<Notification>()
    private val userItems = mutableListOf<User>()
    private val messageItems = mutableListOf<OwnerMessage>()
    private val reviewItems = mutableListOf<CampsiteReview>()

    override val campsites: List<Campsite> get() = campsiteItems
    override val lotteries: List<Lottery> get() = lotteryItems
    override val lotteryProposals: List<LotteryProposal> get() = proposalItems
    override val reservations: List<Reservation> get() = reservationItems
    override val notifications: List<Notification> get() = notificationItems
    override val users: List<User> get() = userItems
    override val messages: List<OwnerMessage> get() = messageItems
    override val reviews: List<CampsiteReview> get() = reviewItems
    override val currentUser: User? get() = userItems.firstOrNull { it.id == uid }

    override fun addCampsite(campsite: Campsite) = campsiteItems.upsert(campsite) { it.id }
    override fun updateCampsite(campsite: Campsite) = addCampsite(campsite)
    override fun deleteCampsite(campsite: Campsite) {
        campsiteItems.removeAll { it.id == campsite.id }
    }

    override fun addLottery(lottery: Lottery) = lotteryItems.upsert(lottery) { it.id }
    override fun updateLottery(lottery: Lottery) = addLottery(lottery)
    override fun deleteLottery(lottery: Lottery) {
        lotteryItems.removeAll { it.id == lottery.id }
    }

    override fun drawLotteryNow(
        lotteryId: String,
        creatorId: String
    ): Task<LotteryDrawResult> = error("Not used by these UI tests")

    override fun createLotteryProposal(
        proposal: LotteryProposal,
        requestNotifications: List<Notification>
    ): Task<Void> = error("Not used by these UI tests")

    override fun respondToLotteryProposal(
        proposalId: String,
        ownerId: String,
        approve: Boolean
    ): Task<LotteryProposalAction> = error("Not used by these UI tests")

    override fun cancelLotteryProposal(
        proposalId: String,
        creatorId: String
    ): Task<LotteryProposalAction> = error("Not used by these UI tests")

    override fun addReservation(reservation: Reservation) =
        reservationItems.upsert(reservation) { it.id }
    override fun updateReservation(reservation: Reservation) = addReservation(reservation)
    override fun deleteReservation(reservation: Reservation) {
        reservationItems.removeAll { it.id == reservation.id }
    }

    override fun addNotification(notification: Notification) =
        notificationItems.upsert(notification) { it.id }
    override fun updateNotification(notification: Notification) = addNotification(notification)
    override fun deleteNotification(notification: Notification) {
        notificationItems.removeAll { it.id == notification.id }
    }

    override fun userById(id: String): User? = userItems.firstOrNull { it.id == id }
    override fun addUser(user: User) = userItems.upsert(user) { it.id }
    override fun updateUser(user: User) = addUser(user)
    override fun deleteUser(user: User) {
        userItems.removeAll { it.id == user.id }
    }

    override fun addMessage(message: OwnerMessage) = messageItems.upsert(message) { it.id }
    override fun updateMessage(message: OwnerMessage) = addMessage(message)
    override fun deleteMessage(message: OwnerMessage) {
        messageItems.removeAll { it.id == message.id }
    }

    override fun addReview(review: CampsiteReview) = reviewItems.upsert(review) { it.id }
    override fun updateReview(review: CampsiteReview) = addReview(review)
    override fun deleteReview(review: CampsiteReview) {
        reviewItems.removeAll { it.id == review.id }
    }

    private fun <T> MutableList<T>.upsert(item: T, id: (T) -> String) {
        val itemId = id(item)
        removeAll { id(it) == itemId }
        add(item)
    }
}
