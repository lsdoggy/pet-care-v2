package com.petcare.backend.notification.dto

import com.petcare.backend.notification.ChannelStatus
import com.petcare.backend.notification.NotificationEntity
import com.petcare.backend.notification.NotificationType
import java.time.Instant

/** One row of the per-user notification feed (GET /api/v1/notifications). */
@JvmRecord
data class NotificationDto(
    val id: Long,
    val type: NotificationType,
    val title: String,
    val body: String,
    /** Raw JSON string with extra context, e.g. {"careTaskId":42,"dueAt":"..."}. */
    val payloadJson: String?,
    val channelStatus: ChannelStatus,
    val sentAt: Instant?,
    val createdAt: Instant,
) {
    companion object {
        @JvmStatic
        fun from(entity: NotificationEntity): NotificationDto = NotificationDto(
            requireNotNull(entity.id),
            entity.type,
            entity.title,
            entity.body,
            entity.payloadJson,
            entity.channelStatus,
            entity.sentAt,
            entity.createdAt,
        )
    }
}
