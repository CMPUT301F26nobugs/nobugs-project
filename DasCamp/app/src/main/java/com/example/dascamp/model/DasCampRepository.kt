// Purpose: Implements the Firestore-backed CampStore and observable model.
// Known outstanding issues: Navigation selections remain here and should move to route arguments.
package com.example.dascamp.model

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import com.google.firebase.Firebase
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.firestore

/**
 * Firestore-backed data source shared by the app's controllers and screens.
 *
 * Snapshot listeners keep the exposed collections current and notify registered views.
 * Outstanding issue: navigation selections are still stored here; move them to route
 * arguments so repository state contains data rather than screen state.
 */
class DasCampRepository(override val uid: String): ObservableModel, CampStore {
    // FIRESTORE COLLECTIONS
    private val db = Firebase.firestore
    private val campsitesRef = db.collection("campsites")
    private val lotteriesRef = db.collection("lotteries")
    private val lotteryProposalsRef = db.collection("lotteryProposals")
    private val reservationsRef = db.collection("reservations")
    private val notificationsRef = db.collection("notifications")
    private val usersRef = db.collection("users")
    private val messagesRef = db.collection("messages")
    private val reviewsRef = db.collection("reviews")

    // LIVE LISTS (filled from Firestore, read-only from the outside)
    private val _campsites = mutableStateListOf<Campsite>()
    override val campsites: List<Campsite> get() = _campsites
    /** True after the first campsite snapshot has arrived. */
    var campsitesLoaded by mutableStateOf(false)
        private set

    private val _lotteries = mutableStateListOf<Lottery>()
    override val lotteries: List<Lottery> get() = _lotteries

    private val _lotteryProposals = mutableStateListOf<LotteryProposal>()
    override val lotteryProposals: List<LotteryProposal> get() = _lotteryProposals

    private val _reservations = mutableStateListOf<Reservation>()
    override val reservations: List<Reservation> get() = _reservations

    private val _notifications = mutableStateListOf<Notification>()
    override val notifications: List<Notification> get() = _notifications

    private val _users = mutableStateListOf<User>()
    override val users: List<User> get() = _users

    private val _messages = mutableStateListOf<OwnerMessage>()
    override val messages: List<OwnerMessage> get() = _messages

    private val _reviews = mutableStateListOf<CampsiteReview>()
    override val reviews: List<CampsiteReview> get() = _reviews

    override val currentUser: User? get() = _users.firstOrNull { it.id == uid } // This device's user, or null if it hasn't signed up (or was deleted)

    // False until the first users snapshot arrives
    // Tells "still loading" apart from "loaded, and this device has no user yet"
    /** True after the first user snapshot has arrived. */
    var usersLoaded by mutableStateOf(false)
        private set

    // TODO: move these screen selections into navigation route arguments.
    /** Campsite selected for the campsite detail screen. */
    var openCampsiteId: String = ""
    /** Lottery selected for a lottery detail or booking screen. */
    var openLotteryId: String = ""
    /** Reservation context for opening an owner/entrant conversation. US 01.14.01 */
    var openReservationId: String = ""
    /** Owner/entrant pair currently open in the shared messaging screen. */
    var openMessageOwnerId: String = ""
    var openMessageEntrantId: String = ""
    var openMessageLotteryId: String? = null

    // OBSERVER PATTERN
    private val views = mutableListOf<ModelView>()

    override fun addView(view: ModelView) {
        views.add(view)
    }

    override fun removeView(view: ModelView) {
        views.remove(view)
    }

    override fun notifyViews() {
        for (view in views) {
            view.update()
        }
    }

    init {
        listen(campsitesRef, _campsites, Campsite::class.java) { campsitesLoaded = true }
        listen(lotteriesRef, _lotteries, Lottery::class.java)
        listen(lotteryProposalsRef, _lotteryProposals, LotteryProposal::class.java)
        listen(reservationsRef, _reservations, Reservation::class.java)
        listen(notificationsRef, _notifications, Notification::class.java)
        listen(usersRef, _users, User::class.java) { usersLoaded = true }
        listen(messagesRef, _messages, OwnerMessage::class.java)
        listen(reviewsRef, _reviews, CampsiteReview::class.java)
    }

    // CAMPSITES
    override fun addCampsite(campsite: Campsite) = save(campsitesRef, campsite.id, campsite)
    override fun updateCampsite(campsite: Campsite) = save(campsitesRef, campsite.id, campsite)
    override fun deleteCampsite(campsite: Campsite) = remove(campsitesRef, campsite.id)

    // LOTTERIES
    override fun addLottery(lottery: Lottery) = save(lotteriesRef, lottery.id, lottery)
    override fun updateLottery(lottery: Lottery) = save(lotteriesRef, lottery.id, lottery)
    override fun deleteLottery(lottery: Lottery) = remove(lotteriesRef, lottery.id)

    override fun drawLotteryNow(
        lotteryId: String,
        creatorId: String
    ) = db.runTransaction { transaction ->
        val lotteryRef = lotteriesRef.document(lotteryId)
        val current = transaction.get(lotteryRef).toObject(Lottery::class.java)
            ?: return@runTransaction LotteryDrawResult(error = "Lottery not found")
        val result = LotteryDrawRules.draw(
            lottery = current,
            today = LotteryDrawRules.today(),
            now = System.currentTimeMillis(),
            requesterId = creatorId,
            manual = true
        )
        val updated = result.lottery ?: return@runTransaction result
        transaction.set(lotteryRef, updated)
        result.notifications.forEach { notification ->
            transaction.set(notificationsRef.document(notification.id), notification)
        }
        result
    }

    override fun createLotteryProposal(
        proposal: LotteryProposal,
        requestNotifications: List<Notification>
    ) = db.batch().let { batch ->
        batch.set(lotteryProposalsRef.document(proposal.id), proposal)
        requestNotifications.forEach { notification ->
            batch.set(notificationsRef.document(notification.id), notification)
        }
        batch.commit()
    }

    override fun respondToLotteryProposal(
        proposalId: String,
        ownerId: String,
        approve: Boolean
    ) = db.runTransaction { transaction ->
        val proposalRef = lotteryProposalsRef.document(proposalId)
        val proposal = transaction.get(proposalRef).toObject(LotteryProposal::class.java)
            ?: return@runTransaction LotteryProposalAction.NOT_FOUND
        if (proposal.status != LotteryProposalStatus.PENDING) {
            return@runTransaction LotteryProposalAction.NOT_PENDING
        }
        val ownApproval = proposal.ownerApprovals.firstOrNull { it.ownerId == ownerId }
            ?: return@runTransaction LotteryProposalAction.NOT_AUTHORIZED
        if (ownApproval.status != OwnerApprovalStatus.PENDING) {
            return@runTransaction LotteryProposalAction.ALREADY_RESPONDED
        }
        if (proposal.approvalDeadlineAt <= System.currentTimeMillis()) {
            val expired = proposal.copy(status = LotteryProposalStatus.EXPIRED)
            transaction.set(proposalRef, expired)
            expired.notifications(
                type = NotificationType.LOTTERY_PROPOSAL_UPDATE,
                message = "The shared lottery proposal \"${proposal.lotteryDraft.name}\" expired before all owners responded.",
                senderId = ""
            ).forEach { notification ->
                transaction.set(notificationsRef.document(notification.id), notification)
            }
            return@runTransaction LotteryProposalAction.EXPIRED
        }

        val approvals = proposal.ownerApprovals.map { approval ->
            if (approval.ownerId == ownerId) {
                approval.copy(
                    status = if (approve) OwnerApprovalStatus.APPROVED
                    else OwnerApprovalStatus.DECLINED
                )
            } else approval
        }
        val rejected = !approve
        val allApproved = approvals.all { it.status == OwnerApprovalStatus.APPROVED }
        val updated = proposal.copy(
            ownerApprovals = approvals,
            status = when {
                rejected -> LotteryProposalStatus.REJECTED
                allApproved -> LotteryProposalStatus.PUBLISHED
                else -> LotteryProposalStatus.PENDING
            }
        )

        val lotteryRef = lotteriesRef.document(proposal.lotteryDraft.id)
        if (allApproved && !rejected && transaction.get(lotteryRef).exists()) {
            return@runTransaction LotteryProposalAction.LOTTERY_ALREADY_EXISTS
        }

        transaction.set(proposalRef, updated)
        when {
            rejected -> updated.notifications(
                type = NotificationType.LOTTERY_PROPOSAL_UPDATE,
                message = "The shared lottery proposal \"${proposal.lotteryDraft.name}\" was rejected.",
                senderId = proposal.creatorId
            ).forEach { notification ->
                transaction.set(notificationsRef.document(notification.id), notification)
            }

            allApproved -> {
                transaction.set(
                    lotteryRef,
                    proposal.lotteryDraft.copy(status = LotteryStatus.OPEN)
                )
                updated.notifications(
                    type = NotificationType.LOTTERY_PROPOSAL_UPDATE,
                    message = "The shared lottery \"${proposal.lotteryDraft.name}\" was published.",
                    senderId = proposal.creatorId
                ).forEach { notification ->
                    transaction.set(notificationsRef.document(notification.id), notification)
                }
            }
        }
        LotteryProposalAction.UPDATED
    }

    override fun cancelLotteryProposal(
        proposalId: String,
        creatorId: String
    ) = db.runTransaction { transaction ->
        val proposalRef = lotteryProposalsRef.document(proposalId)
        val proposal = transaction.get(proposalRef).toObject(LotteryProposal::class.java)
            ?: return@runTransaction LotteryProposalAction.NOT_FOUND
        if (proposal.creatorId != creatorId) {
            return@runTransaction LotteryProposalAction.NOT_AUTHORIZED
        }
        if (proposal.status != LotteryProposalStatus.PENDING) {
            return@runTransaction LotteryProposalAction.NOT_PENDING
        }
        val cancelled = proposal.copy(status = LotteryProposalStatus.CANCELLED)
        transaction.set(proposalRef, cancelled)
        cancelled.notifications(
            type = NotificationType.LOTTERY_PROPOSAL_UPDATE,
            message = "The shared lottery proposal \"${proposal.lotteryDraft.name}\" was cancelled.",
            senderId = creatorId
        ).forEach { notification ->
            transaction.set(notificationsRef.document(notification.id), notification)
        }
        LotteryProposalAction.UPDATED
    }

    // RESERVATIONS
    override fun addReservation(reservation: Reservation) = save(reservationsRef, reservation.id, reservation)
    override fun updateReservation(reservation: Reservation) = save(reservationsRef, reservation.id, reservation)
    override fun deleteReservation(reservation: Reservation) = remove(reservationsRef, reservation.id)

    // NOTIFICATIONS
    override fun addNotification(notification: Notification) = save(notificationsRef, notification.id, notification)
    override fun updateNotification(notification: Notification) = save(notificationsRef, notification.id, notification)
    override fun deleteNotification(notification: Notification) = remove(notificationsRef, notification.id)

    // USERS
    override fun userById(id: String): User? = _users.firstOrNull { it.id == id }
    override fun addUser(user: User) = save(usersRef, user.id, user)
    override fun updateUser(user: User) = save(usersRef, user.id, user)
    override fun deleteUser(user: User) = remove(usersRef, user.id)

    // MESSAGES (US 01.14.01)
    override fun addMessage(message: OwnerMessage) = save(messagesRef, message.id, message)
    override fun updateMessage(message: OwnerMessage) = save(messagesRef, message.id, message)
    override fun deleteMessage(message: OwnerMessage) = remove(messagesRef, message.id)

    // REVIEWS (US 01.13.02, US 03.09.01, US 03.10.01)
    override fun addReview(review: CampsiteReview) = save(reviewsRef, review.id, review)
    override fun updateReview(review: CampsiteReview) = save(reviewsRef, review.id, review)
    override fun deleteReview(review: CampsiteReview) = remove(reviewsRef, review.id)

    // HELPERS
    /**
     * Watches one collection
     * On every change, clear the local list and fill it from the documents
     * Clearing first keeps the screen from showing duplicates
     * A failed listen is logged and the old list is left as it was
     * Bad documents are logged and skipped
     */
    private fun <T : Any> listen(
        ref: CollectionReference,
        list: SnapshotStateList<T>,
        type: Class<T>,
        onLoaded: () -> Unit = {}
    ) {
        ref.addSnapshotListener { snapshot, error ->
            if (error != null || snapshot == null) {
                Log.e("Firestore", "Listen failed", error)
                return@addSnapshotListener
            }

            list.clear()
            for (document in snapshot.documents) {
                val item = try {
                    document.toObject(type)
                } catch (e: Exception) {
                    Log.e("Firestore", "Skipping bad document ${document.id} in ${ref.path}", e)
                    null
                }
                if (item != null) list.add(item)
            }

            onLoaded()
            notifyViews()
        }
    }

    // Stores the object as one document. The id is the document name
    private fun <T : Any> save(ref: CollectionReference, id: String, item: T) {
        ref.document(id).set(item)
    }

    // Removes the document that is referenced. Used by every delete method above
    private fun remove(ref: CollectionReference, id: String) {
        ref.document(id).delete()
    }

    //the unsaved campsite data -> save data while picking a location
    var campDraft: CampsiteFormState? = null
}
