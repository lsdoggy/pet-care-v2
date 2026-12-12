package com.petcare.backend.notification

import jakarta.persistence.Column
import jakarta.persistence.Convert
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import java.time.Instant

/** Row of the `notifications` table (V6 migration). */
@Entity
@Table(name = "notifications")
class NotificationEntity(
    userId: Long,
    type: NotificationType,
    title: String,
    body: String,
    payloadJson: String?,
) {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @field:Column(name = "user_id", nullable = false)
    var userId: Long = userId
        protected set

    @field:Convert(converter = NotificationTypeConverter::class)
    @field:Column(nullable = false, length = 10)
    var type: NotificationType = type
        protected set

    @field:Column(nullable = false, length = 150)
    var title: String = title
        protected set

    @field:Column(nullable = false)
    var body: String = body
        protected set

    /** JSON string with extra context for clients, e.g. {"careTaskId":42,"dueAt":"..."}. */
    @field:Column(name = "payload_json")
    var payloadJson: String? = payloadJson
        protected set

    @field:Convert(converter = ChannelStatusConverter::class)
    @field:Column(name = "channel_status", nullable = false, length = 10)
    var channelStatus: ChannelStatus = ChannelStatus.PENDING

    @field:Column(name = "sent_at")
    var sentAt: Instant? = null

    @field:Column(name = "created_at", nullable = false, updatable = false)
    lateinit var createdAt: Instant
        protected set

    @field:Column(name = "retry_count", nullable = false)
    var retryCount: Int = 0

    @field:Column(name = "next_attempt_at")
    var nextAttemptAt: Instant? = null

    @PrePersist
    fun onCreate() {
        if (!::createdAt.isInitialized) {
            createdAt = Instant.now()
        }
        nextAttemptAt = nextRetry(createdAt)
    }

    /** Marks the push as opened by the user (channel_status -> read, see V6 CHECK constraint). */
    fun markRead() {
        this.channelStatus = ChannelStatus.READ
    }
}
