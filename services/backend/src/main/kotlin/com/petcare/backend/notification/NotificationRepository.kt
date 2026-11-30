package com.petcare.backend.notification

import org.springframework.data.jpa.repository.JpaRepository

interface NotificationRepository : JpaRepository<NotificationEntity, Long> {
    /** Per-user feed, newest first (uses idx_notifications_user from V6). */
    fun findByUserIdOrderByCreatedAtDesc(userId: Long): List<NotificationEntity>

    /** Unread rows for the badge counter shown by web/mobile clients. */
    fun countByUserIdAndChannelStatus(userId: Long, status: ChannelStatus): Long

    /** Retry pass of the scheduler: rows that were not delivered yet (pending or failed). */
    fun findByChannelStatusInOrderByCreatedAtAsc(statuses: List<ChannelStatus>): List<NotificationEntity>
}
