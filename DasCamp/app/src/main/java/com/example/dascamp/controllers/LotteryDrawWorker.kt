// Purpose: Runs due lottery draws and booking-period cleanup through WorkManager.
// Known outstanding issues: WorkManager may run later than its requested schedule.
package com.example.dascamp.controllers

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.example.dascamp.model.Lottery
import com.example.dascamp.model.LotteryDrawResult
import com.example.dascamp.model.LotteryDrawRules
import com.example.dascamp.model.LotteryProposal
import com.example.dascamp.model.LotteryProposalStatus
import com.example.dascamp.model.LotteryStatus
import com.example.dascamp.model.NotificationType
import com.google.firebase.Firebase
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.google.android.gms.tasks.Tasks

/**
 * Checks lotteries in persistent background work, draws after registration,
 * expires response offers, and finalizes at booking close. Firestore
 * transactions keep lottery updates and notifications atomic.
 */
class LotteryDrawWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {

    override fun doWork(): Result = try {
        val firestore = Firebase.firestore
        val activeLotteries = Tasks.await(
            firestore.collection("lotteries")
                .whereIn("status", listOf(LotteryStatus.OPEN.name, LotteryStatus.DRAWN.name))
                .get()
        )

        activeLotteries.documents.forEach { document ->
            val lotteryRef = document.reference
            Tasks.await(firestore.runTransaction { transaction ->
                val current = transaction.get(lotteryRef).toObject(Lottery::class.java)
                    ?: return@runTransaction false
                val today = today()
                val now = System.currentTimeMillis()
                val result = when {
                    today > current.bookingEnd -> LotteryDrawRules.finishBooking(current)
                    current.status == LotteryStatus.OPEN && today > current.registrationEnd ->
                        LotteryDrawRules.draw(
                            lottery = current,
                            today = today,
                            now = now,
                            requesterId = current.creatorId,
                            manual = false
                        )
                    current.status == LotteryStatus.DRAWN ->
                        LotteryDrawRules.expireOffers(current, now)?.let { LotteryDrawResult(it) }
                    else -> null
                } ?: return@runTransaction false
                val updated = result.lottery ?: return@runTransaction false
                transaction.set(lotteryRef, updated)
                result.notifications.forEach { notification ->
                    transaction.set(
                        firestore.collection("notifications").document(notification.id),
                        notification
                    )
                }
                true
            })
        }

        val pendingProposals = Tasks.await(
            firestore.collection("lotteryProposals")
                .whereEqualTo("status", LotteryProposalStatus.PENDING.name)
                .get()
        )
        pendingProposals.documents.forEach { document ->
            val proposalRef = document.reference
            Tasks.await(firestore.runTransaction { transaction ->
                val proposal = transaction.get(proposalRef)
                    .toObject(LotteryProposal::class.java)
                    ?: return@runTransaction false
                if (proposal.status != LotteryProposalStatus.PENDING ||
                    proposal.approvalDeadlineAt > System.currentTimeMillis()
                ) {
                    return@runTransaction false
                }

                val expired = proposal.copy(status = LotteryProposalStatus.EXPIRED)
                transaction.set(proposalRef, expired)
                expired.notifications(
                    type = NotificationType.LOTTERY_PROPOSAL_UPDATE,
                    message = "The shared lottery proposal \"${proposal.lotteryDraft.name}\" expired before all owners responded.",
                    senderId = ""
                ).forEach { notification ->
                    transaction.set(
                        firestore.collection("notifications").document(notification.id),
                        notification
                    )
                }
                true
            })
        }
        Result.success()
    } catch (_: Exception) {
        Result.retry()
    }

    private fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    companion object {
        const val IMMEDIATE_WORK_NAME = "lottery-draw-immediate"
        const val PERIODIC_WORK_NAME = "lottery-draw-periodic"
    }
}
