// Purpose: Defines user profile data, role values, and owner-application statuses.
// Known outstanding issues: Profile identification is device-based rather than username/password authentication.
package com.example.dascamp.model

import com.google.firebase.firestore.Exclude

/**
 * The roles a user can hold. One user can have several at once.
 *
 * - [ENTRANT]: can enter lotteries for campsites.
 * - [OWNER]: can manage campsites and message entrants.
 * - [ADMIN]: has administrative privileges over the app.
 */
enum class Role { ENTRANT, OWNER, ADMIN }

/**
 * The status of a users application to become an owner
 *
 * - [EMPTY]: has not applied to become an owner
 * - [PENDING]: has applied to become an owner, has yet to be approved
 * - [APPROVED]: has been approved to become an owner
 * - [DENIED]: has been denied to become an owner (can still re-apply)
 */
object OwnerApplicationStatus {
    const val EMPTY = "EMPTY"
    const val PENDING = "PENDING"
    const val APPROVED = "APPROVED"
    const val DENIED = "DENIED"
}

/**
 * One person using the app, identified by their device id.
 *
 * Shared details live here once. A user's roles are stored as the boolean flags
 * [entrant], [owner], and [admin], and exposed as a set through [roles].
 *
 * All properties have defaults so the class has a no-arg constructor,
 * which is needed for deserialization (e.g. Firestore's `toObject()`).
 *
 * @property id unique identifier of the user (the device id)
 * @property firstName the user's first name
 * @property lastName the user's last name
 * @property email the user's email address
 * @property phoneNumber the user's phone number (empty string if not provided)
 * @property notificationsOn whether the user wants to receive notifications; defaults to true
 * @property darkMode the user's theme preference; null means follow the device theme
 * @property entrant whether the user holds the [Role.ENTRANT] role
 * @property owner whether the user holds the [Role.OWNER] role
 * @property admin whether the user holds the [Role.ADMIN] role
 * @property ownerApplication current owner-application state from [OwnerApplicationStatus]
 * @property profileImageUri path of the entrant's profile picture on this device,
 * or null when they have not added one. US 01.08.02
 */
data class User(
    val id: String = "",
    val firstName: String = "",
    val lastName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val notificationsOn: Boolean = true,
    val darkMode: Boolean? = null,
    val entrant: Boolean = true, // by default users are entered as an entrant
    val owner: Boolean = false,
    val admin: Boolean = false,
    val ownerApplication: String = OwnerApplicationStatus.EMPTY,
    val profileImageUri: String? = null,
    /** Device that created this profile. Empty on older accounts, whose id is the device id. */
    val deviceId: String = ""
) {
    /**
     * The set of roles this user currently holds.
     *
     * Derived from [entrant], [owner], and [admin] each time it is read, and never
     * stored (`@get:Exclude` keeps it out of Firestore).
     */
    @get:Exclude
    val roles: Set<Role>
        get() = buildSet {
            if (entrant) add(Role.ENTRANT)
            if (owner) add(Role.OWNER)
            if (admin) add(Role.ADMIN)
        }

    /**
     * The user's full name for display, as "first last".
     *
     * Surrounding whitespace is trimmed, so if one name is blank, only the other is returned.
     */
    fun displayName(): String = "$firstName $lastName".trim()
}
