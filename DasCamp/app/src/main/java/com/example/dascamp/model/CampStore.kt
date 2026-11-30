// Purpose: Defines the storage contract shared by Firestore and in-memory test stores.
// Known outstanding issues: None recorded.
package com.example.dascamp.model

import com.google.android.gms.tasks.Task

/**
 * Data access used by controllers.
 *
 * The app uses [DasCampRepository] (Firestore). Unit tests use FakeCampStore (in memory).
 */
interface CampStore {
    /** ID of the signed-in user or device profile. */
    val uid: String

    /** Campsites currently loaded by the data source. */
    val campsites: List<Campsite>

    /** Lotteries currently loaded by the data source. */
    val lotteries: List<Lottery>

    /** Pending and completed shared-lottery proposals currently loaded. */
    val lotteryProposals: List<LotteryProposal>

    /** Reservations currently loaded by the data source. */
    val reservations: List<Reservation>

    /** Notifications currently loaded by the data source. */
    val notifications: List<Notification>

    /** User profiles currently loaded by the data source. */
    val users: List<User>

    /** Messages currently loaded by the data source. */
    val messages: List<OwnerMessage>

    /** Reviews currently loaded by the data source. */
    val reviews: List<CampsiteReview>

    /** Signed-in user's profile, or null until it is available. */
    val currentUser: User?

    /** Saves a new campsite. */
    fun addCampsite(campsite: Campsite)
    /** Saves changes to a campsite. */
    fun updateCampsite(campsite: Campsite)
    /** Deletes a campsite. */
    fun deleteCampsite(campsite: Campsite)
    /** Saves a new lottery. */
    fun addLottery(lottery: Lottery)
    /** Saves changes to a lottery, like its waitlist. */
    fun updateLottery(lottery: Lottery)
    /** Deletes a lottery. */
    fun deleteLottery(lottery: Lottery)
    /** Draws a lottery's winners right away, without waiting for registration to end. */
    fun drawLotteryNow(lotteryId: String, creatorId: String): Task<LotteryDrawResult>
    /** Saves a shared lottery proposal and sends its approval requests to the other owners. */
    fun createLotteryProposal(
        proposal: LotteryProposal,
        requestNotifications: List<Notification>
    ): Task<Void>
    /** Saves an owner's approve or decline answer to a shared lottery proposal. */
    fun respondToLotteryProposal(
        proposalId: String,
        ownerId: String,
        approve: Boolean
    ): Task<LotteryProposalAction>
    /** Cancels a shared lottery proposal. Only the owner who made it can. */
    fun cancelLotteryProposal(
        proposalId: String,
        creatorId: String
    ): Task<LotteryProposalAction>
    /** Saves a new reservation. */
    fun addReservation(reservation: Reservation)
    /** Saves changes to a reservation, like cancelling it. */
    fun updateReservation(reservation: Reservation)
    /** Deletes a reservation. */
    fun deleteReservation(reservation: Reservation)
    /** Saves a new notification. */
    fun addNotification(notification: Notification)
    /** Updates a notification. */
    fun updateNotification(notification: Notification)
    /** Deletes a notification. */
    fun deleteNotification(notification: Notification)
    /** Finds a user by id, or null if there is none. */
    fun userById(id: String): User?
    /** Saves a new user. */
    fun addUser(user: User)
    /** Saves changes to a user. */
    fun updateUser(user: User)
    /** Deletes a user. */
    fun deleteUser(user: User)
    /** Saves a new message. */
    fun addMessage(message: OwnerMessage)
    /** Saves changes to a message. */
    fun updateMessage(message: OwnerMessage)
    /** Deletes a message. */
    fun deleteMessage(message: OwnerMessage)
    /** Saves a new review. */
    fun addReview(review: CampsiteReview)
    /** Saves changes to a review. */
    fun updateReview(review: CampsiteReview)
    /** Deletes a review. */
    fun deleteReview(review: CampsiteReview)
}
