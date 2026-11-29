// Purpose: Defines shared-lottery proposal state and related notification data.
// Known outstanding issues: None recorded.
package com.example.dascamp.model

import java.util.UUID

/** Lifecycle of a multi-owner lottery request. */
enum class LotteryProposalStatus {
    PENDING, PUBLISHED, REJECTED, EXPIRED, CANCELLED
}

/** One campsite owner's decision for every campsite they contribute. */
enum class OwnerApprovalStatus {
    PENDING, APPROVED, DECLINED
}

/** Result of attempting a transactional proposal action. */
enum class LotteryProposalAction {
    UPDATED,
    EXPIRED,
    NOT_FOUND,
    NOT_PENDING,
    NOT_AUTHORIZED,
    ALREADY_RESPONDED,
    LOTTERY_ALREADY_EXISTS
}

/**
 * One owner's answer to a shared lottery proposal (US 02.04.08).
 *
 * @property ownerId the owner being asked
 * @property ownerName their name, shown on the screen
 * @property campsiteIds their campsites in the lottery
 * @property status pending, approved, or declined
 */
data class LotteryOwnerApproval(
    val ownerId: String = "",
    val ownerName: String = "",
    val campsiteIds: List<String> = emptyList(),
    val status: OwnerApprovalStatus = OwnerApprovalStatus.PENDING
)

/**
 * A proposed shared lottery remains here until all distinct campsite owners
 * approve it. Its draft is copied into the public lotteries collection only
 * when the proposal is published.
 *
 * @property id unique proposal identifier
 * @property creatorId profile ID of the owner who created the proposal
 * @property creatorName creator name saved for display
 * @property lotteryDraft lottery details to publish after all required approvals
 * @property ownerApprovals approval state for each distinct owner involved
 * @property approvalDeadlineAt epoch milliseconds at the end of the selected approval-deadline date
 * @property createdAt proposal creation time in epoch milliseconds
 * @property status current proposal lifecycle status
 */
data class LotteryProposal(
    val id: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val lotteryDraft: Lottery = Lottery(),
    val ownerApprovals: List<LotteryOwnerApproval> = emptyList(),
    /** Epoch milliseconds at the end of the selected approval-deadline date. */
    val approvalDeadlineAt: Long = 0L,
    val createdAt: Long = 0L,
    val status: LotteryProposalStatus = LotteryProposalStatus.PENDING
) {
    /**
     * Creates one notification record per distinct selected recipient.
     *
     * @param type notification type to create
     * @param message text to include in each notification
     * @param senderId ID of the user or system sending the notification
     * @param recipientIds owners to notify; defaults to the proposal's owners
     * @return one notification for each selected owner found in this proposal
     */
    fun notifications(
        type: NotificationType,
        message: String,
        senderId: String,
        recipientIds: List<String> = ownerApprovals.map { it.ownerId }
    ): List<Notification> {
        val ownersById = ownerApprovals.associateBy { it.ownerId }
        val sentAt = System.currentTimeMillis().toString()
        return recipientIds.distinct().mapNotNull { recipientId ->
            val owner = ownersById[recipientId] ?: return@mapNotNull null
            Notification(
                id = UUID.randomUUID().toString(),
                lotteryId = lotteryDraft.id,
                proposalId = id,
                recipientName = owner.ownerName,
                recipientId = owner.ownerId,
                senderId = senderId,
                message = message,
                sentAt = sentAt,
                type = type
            )
        }
    }
}
