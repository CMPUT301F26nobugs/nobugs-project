// Purpose: Defines shared layout, navigation, and theme treatment for admin screens.
// Known outstanding issues: None recorded.
package com.example.dascamp.screens.adminScreens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.dascamp.model.NotificationType
import com.example.dascamp.model.Role
import com.example.dascamp.screens.AppScaffold
import com.example.dascamp.screens.RoleMenu
import com.example.dascamp.screens.contentMaxWidth
import com.example.dascamp.screens.screenPadding
import com.example.dascamp.ui.theme.AdminTheme

/**
 * Navigation routes for the admin screens.
 *
 * Constants containing `{placeholders}` are route patterns, registered in the NavHost.
 * To navigate to one of them, build the concrete route with [profile], [campsite],
 * or [message] instead of using the constant directly.
 */
object AdminRoutes {
    const val DASHBOARD = "adminDashboard"
    const val CAMPSITE_LIST = "adminCampsiteList"
    const val CAMPSITE = "adminViewCampsite/{campsiteId}"
    const val IMAGE_GALLERY = "adminImageGallery"
    const val MESSAGE_LIST = "adminMessageList?ownerId={ownerId}"
    /**
     * Builds the route for the message log. With an owner id, it only shows that owner's messages.
     *
     * @param ownerId the owner to filter by, or "" for all messages
     */
    fun messageList(ownerId: String = ""): String{
        return "adminMessageList?ownerId=$ownerId"  //for view message with entrans -> only display messages from the one owner
    }
    const val MESSAGE = "adminViewMessage/{messageId}"
    const val PROFILE_LIST = "adminProfileList"
    const val PROFILE = "adminProfile/{profileType}/{uid}" // route pattern, registed in NavHost
    const val NOTIFICATION_LOG = "adminNotificationLog"
    const val REQUEST_LOG = "adminRequestLog"
    const val APPROVED_LOG = "adminApprovedLog"
    const val OTHER_LOG = "adminOtherLog"
    const val OWNER_APPLICATIONS = "adminOwnerApplications"

    /**
     * Builds the route for a profile screen, e.g. `"adminProfile/OWNER"`.
     *
     * @param type the kind of profile to show
     */
    fun profile(type: ProfileType, uid: String) = "adminProfile/${type.name}/$uid"

    /**
     * Builds the route for viewing a single campsite.
     *
     * @param id the campsite id; defaults to `"default_id"`
     */
    fun campsite(id: String = "default_id") = "adminViewCampsite/$id"

    /**
     * Builds the route for viewing a single message.
     *
     * @param id the message id; defaults to `"default_id"`
     */
    fun message(id: String ="default_id") = "adminViewMessage/$id"

    const val NOTIFICATION_TYPE_LOG = "adminNotificationLog/{type}" // route pattern, registered in NavHost

    /**
     * Builds the route for the log of a single notification type.
     *
     * @param type the notification type to show
     */
    fun log(type: NotificationType) = "adminNotificationLog/${type.name}"
}

/** Navigate to a tab root, removing any detail screens above the dashboard. */
fun NavController.openAdminTab(route: String) {
    navigate(route) {
        popUpTo(AdminRoutes.DASHBOARD) { inclusive = false }
        launchSingleTop = true
    }
}

/**
 * Common layout for admin screens: the app scaffold with the admin navigation bar
 * and role menu, wrapped around a scrollable, padded column.
 *
 * @param navController used for the back button and the navigation bar
 * @param showBack whether to show a back button that pops the back stack
 * @param horizontalAlignment how the children of the column are aligned horizontally;
 * defaults to [Alignment.Start]
 * @param content the screen's content, laid out inside the column
 */
@Composable
fun AdminPage(
    navController: NavController,
    showBack: Boolean,
    horizontalAlignment: Alignment.Horizontal = Alignment.Start,
    content: @Composable ColumnScope.() -> Unit
) {
    AdminTheme {
        AppScaffold(
            onBackClick = if (showBack) {{ navController.popBackStack() }} else null,
            navBar = { AdminNavBar(navController) },
            roleMenu = { RoleMenu(navController, Role.ADMIN) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .padding(innerPadding)
                    .fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .widthIn(max = contentMaxWidth)
                        .verticalScroll(rememberScrollState())
                        .padding(screenPadding()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = horizontalAlignment,
                    content = content
                )
            }
        }
    }
}

/**
 * Bottom navigation bar for admin screens, with buttons for the dashboard,
 * campsites, profiles, notification logs, and the image gallery.
 *
 * @param navController used to navigate to the selected destination
 */
@Composable
fun AdminNavBar(navController: NavController) {
    // Parent for navbar
    Surface(color = MaterialTheme.colorScheme.primary) {

        // Parent for navbar contents
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .fillMaxWidth()
                .height(64.dp)
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {

            // Home Button
            IconButton(
                onClick = { navController.openAdminTab(AdminRoutes.DASHBOARD) }
            ) { Icon(imageVector = Icons.Default.Home, contentDescription = "Home", tint = MaterialTheme.colorScheme.onPrimary) }

            // Campsites Button
            IconButton(
                onClick = { navController.openAdminTab(AdminRoutes.CAMPSITE_LIST) }
            ) { Icon(imageVector = Icons.Default.Place, contentDescription = "Campsites", tint = MaterialTheme.colorScheme.onPrimary) }

            // Profiles Button
            IconButton(
                onClick = { navController.openAdminTab(AdminRoutes.PROFILE_LIST) }
            ) { Icon(imageVector = Icons.Default.Person, contentDescription = "Profiles", tint = MaterialTheme.colorScheme.onPrimary) }

            // Notification Logs Button
            IconButton(
                onClick = { navController.openAdminTab(AdminRoutes.NOTIFICATION_LOG) }
            ) { Icon(imageVector = Icons.Default.Notifications, contentDescription = "Notification Logs", tint = MaterialTheme.colorScheme.onPrimary) }

            // Image Gallery Button
            IconButton(
                onClick = { navController.openAdminTab(AdminRoutes.IMAGE_GALLERY) }
            ) { Icon(imageVector = Icons.Default.Image, contentDescription = "Image Gallery", tint = MaterialTheme.colorScheme.onPrimary) }
        }
    }
}
