// Purpose: Defines owner–entrant messages and their chronological ordering.
// Known outstanding issues: Legacy messages may use client timestamps when server time is absent.
package com.example.dascamp.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.ServerTimestamp

/**
 * A message exchanged between a campsite owner and an entrant.
 * [ownerId] and [entrantId] identify the shared conversation. [reservationId]
 * remains populated for messages sent from an existing reservation.
 *
 * Fields have defaults so Firestore can deserialize documents created before
 * the server timestamp field was added.
 *
 * @property id unique message identifier
 * @property reservationId related reservation ID when supplied by the entry point
 * @property ownerId owner profile ID for the shared conversation
 * @property entrantId entrant profile ID for the shared conversation
 * @property entrantName entrant name saved for conversation display
 * @property body message text
 * @property sentAt legacy client timestamp in epoch milliseconds as text
 * @property senderId sender profile ID
 * @property receiverId recipient profile ID
 * @property fromOwner whether the sender is acting in the owner role
 * @property serverSentAt Firestore server timestamp, used for ordering when available
 */
data class OwnerMessage(
    val id: String = "",
    val reservationId: String = "",
    val ownerId: String = "",
    val entrantId: String = "",
    val entrantName: String = "",
    val body: String = "",
    val sentAt: String = "",
    val senderId: String = "",
    val receiverId: String = "",
    val fromOwner: Boolean = false, //if owner and entrant have the same id/are the same person -> same account
    @get:ServerTimestamp val serverSentAt: Timestamp? = null
) {
    /** Server time for new messages, with the legacy client timestamp as fallback. */
    fun orderingTimeMillis(): Long =
        serverSentAt?.toDate()?.time ?: sentAt.toLongOrNull() ?: 0L
}
