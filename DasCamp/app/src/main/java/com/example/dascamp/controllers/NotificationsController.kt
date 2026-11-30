// Purpose: Creates lottery, reservation, owner-message, and proposal notifications.
// Known outstanding issues: Push delivery depends on Firebase Cloud Messaging configuration.
package com.example.dascamp.controllers

import com.example.dascamp.model.CampStore
import com.example.dascamp.model.Notification
import com.example.dascamp.model.NotificationType
import com.example.dascamp.model.WaitlistStatus
import java.util.UUID

/**
 * Which entrants in a lottery an owner's notification goes to (US 02.10.01).
 *
 * @property label the name shown on the screen
 */
enum class LotteryNotificationAudience(val label: String) {
    ALL_PARTICIPANTS("All Participants"),
    ALL_WAITLIST("Waiting Entrants"),
    WINNERS("Winners"),
    NOT_SELECTED("Not Selected")
}

/**
 * What happened when an owner sent a lottery notification.
 *
 * @property sentCount how many entrants got it
 * @property error why it failed, or null if it was sent
 */
data class NotificationSendResult(
    val sentCount: Int = 0,
    val error: String? = null
)

/** Coordinates notification inbox actions and lottery outcome messages. */
class NotificationsController(private val store: CampStore) {

    /** Sends one in-app notification record to each matching lottery entrant. */
    fun sendLotteryMessage(
        lotteryId: String,
        audience: LotteryNotificationAudience,
        message: String
    ): NotificationSendResult {
        val owner = store.currentUser
            ?: return NotificationSendResult(error = "Sign up first")
        if (!owner.owner) {
            return NotificationSendResult(error = "Only campsite owners can send lottery notifications")
        }

        val lottery = store.lotteries.firstOrNull { it.id == lotteryId }
            ?: return NotificationSendResult(error = "Lottery not found")

        val ownsLottery = lottery.campsiteIds.isNotEmpty() &&
            lottery.campsiteIds.all { campsiteId ->
                store.campsites.any {
                    it.id == campsiteId && it.ownerId == owner.id
                }
            }
        if (!ownsLottery) {
            return NotificationSendResult(error = "You can only message entrants for your own lottery")
        }

        val body = message.trim()
        if (body.isEmpty()) {
            return NotificationSendResult(error = "Enter a message")
        }

        val recipients = lottery.entrants
            .filter { entrant ->
                when (audience) {
                    LotteryNotificationAudience.ALL_WAITLIST ->
                        entrant.status == WaitlistStatus.WAITING
                    LotteryNotificationAudience.ALL_PARTICIPANTS -> true
                    LotteryNotificationAudience.WINNERS ->
                        entrant.status == WaitlistStatus.SELECTED ||
                            entrant.status == WaitlistStatus.BOOKED
                    LotteryNotificationAudience.NOT_SELECTED ->
                        entrant.status == WaitlistStatus.NOT_SELECTED
                }
            }
            .filter { it.entrantId.isNotBlank() }
            .distinctBy { it.entrantId }

        if (recipients.isEmpty()) {
            return NotificationSendResult(error = "No entrants match this recipient group")
        }

        val batchId = UUID.randomUUID().toString()
        val sentAt = System.currentTimeMillis().toString()
        recipients.forEach { entrant ->
            store.addNotification(
                Notification(
                    id = UUID.randomUUID().toString(),
                    batchId = batchId,
                    lotteryId = lottery.id,
                    recipientName = entrant.name,
                    recipientId = entrant.entrantId,
                    senderId = owner.id,
                    message = body,
                    sentAt = sentAt,
                    type = NotificationType.OWNER_MESSAGE
                )
            )
        }
        return NotificationSendResult(sentCount = recipients.size)
    }

    /** Entrant notifications addressed to the signed-in user, newest first. */
    fun inbox(notifications: List<Notification> = store.notifications): List<Notification> =
        roleInbox(
            notifications,
            setOf(
                NotificationType.OWNER_MESSAGE,
                NotificationType.WIN,
                NotificationType.LOSE,
                NotificationType.CONFIRMATION,
                NotificationType.CANCELLATION
            )
        )

    /** Oldest-first win celebrations that this signed-in user has not dismissed. */
    fun pendingWinCelebrations(): List<Notification> {
        val user = store.currentUser ?: return emptyList()
        if (!user.notificationsOn) return emptyList()

        return store.notifications
            .filter {
                it.recipientId == user.id &&
                    it.type == NotificationType.WIN &&
                    !it.winCelebrationDismissed
            }
            .sortedBy { it.sentAt.toLongOrNull() ?: 0L }
    }

    /** Records that the separate celebration popup was dismissed; keeps the inbox item. */
    fun acknowledgeWinCelebration(notification: Notification) {
        if (notification.recipientId == store.uid &&
            notification.type == NotificationType.WIN &&
            !notification.winCelebrationDismissed
        ) {
            store.updateNotification(notification.copy(winCelebrationDismissed = true))
        }
    }

    /** Owner notifications addressed to the signed-in user, newest first. */
    fun ownerInbox(notifications: List<Notification> = store.notifications): List<Notification> =
        roleInbox(
            notifications,
            setOf(
                NotificationType.LOTTERY_USE_REQUEST,
                NotificationType.LOTTERY_PROPOSAL_UPDATE
            )
        )

    private fun roleInbox(
        notifications: List<Notification>,
        allowedTypes: Set<NotificationType>
    ): List<Notification> {
        val user = store.currentUser
        if (user == null || !user.notificationsOn) return emptyList()

        return notifications
            .filter { it.recipientId == user.id && it.type in allowedTypes }
            .sortedByDescending { it.sentAt.toLongOrNull() ?: 0L }
    }

    /** Remove only a notification belonging to the signed-in user. */
    fun dismiss(notification: Notification) {
        if (notification.recipientId == store.uid) {
            store.deleteNotification(notification)
        }
    }

    companion object {
        /** Build the in-app notification saved with a lottery draw result. */
        fun lotteryOutcome(
            lotteryId: String,
            lotteryName: String,
            entrantId: String,
            entrantName: String,
            selected: Boolean,
            sentAt: String = System.currentTimeMillis().toString()
        ): Notification {
            val type = if (selected) NotificationType.WIN else NotificationType.LOSE
            return Notification(
                id = java.util.UUID.randomUUID().toString(),
                lotteryId = lotteryId,
                recipientName = entrantName,
                recipientId = entrantId,
                message = if (selected) {
                    "You won the lottery: $lotteryName"
                } else {
                    "You were not selected for: $lotteryName"
                },
                sentAt = sentAt,
                type = type,
                winCelebrationDismissed = !selected
            )
        }
    }
}
