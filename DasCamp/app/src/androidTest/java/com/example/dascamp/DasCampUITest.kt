package com.example.dascamp

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.navigation.compose.rememberNavController
import com.example.dascamp.screens.adminScreens.AdminDashboard
import com.example.dascamp.screens.adminScreens.NotificationLog
import com.example.dascamp.screens.entrantScreens.CampsiteSection
import com.example.dascamp.screens.entrantScreens.EntrantCampsiteList
import com.example.dascamp.screens.entrantScreens.EntrantCampsiteScreen
import com.example.dascamp.screens.entrantScreens.EntrantNotificationList
import com.example.dascamp.screens.entrantScreens.EntrantReservationList
import com.example.dascamp.screens.ownerScreens.OwnerAddCampsite
import com.example.dascamp.screens.ownerScreens.OwnerCreateLottery
import com.example.dascamp.screens.ownerScreens.OwnerDashboard
import com.example.dascamp.ui.theme.DasCampTheme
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
}