package com.petcare.backend.notification

import java.time.Instant
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface NotificationRepository : JpaRepository<NotificationEntity, Long> {
    /** Per-user feed, newest first (uses idx_notifications_user from V6). */
    fun findByUserIdOrderByCreatedAtDesc(userId: Long): List<NotificationEntity>

    /** Unread rows for the badge counter shown by web/mobile clients. */
    fun countByUserIdAndChannelStatus(userId: Long, status: ChannelStatus): Long

    @Query(nativeQuery = true, value = """
        SELECT * FROM notifications
        WHERE channel_status IN ('pending', 'failed')
          AND next_attempt_at <= :now AND created_at > :cutoff
        ORDER BY next_attempt_at, id LIMIT 100 FOR UPDATE SKIP LOCKED
    """)
    fun lockDue(@Param("now") now: Instant, @Param("cutoff") cutoff: Instant): List<NotificationEntity>

    // Bound cleanup as well as dispatch after scheduler downtime.
    @Modifying
    @Query(nativeQuery = true, value = """
        UPDATE notifications SET next_attempt_at = NULL WHERE id IN (
            SELECT id FROM notifications
            WHERE channel_status IN ('pending', 'failed')
              AND next_attempt_at IS NOT NULL AND created_at <= :cutoff
            ORDER BY next_attempt_at, id LIMIT 100 FOR UPDATE SKIP LOCKED
        )
    """)
    fun expireBatch(@Param("cutoff") cutoff: Instant): Int

    @Modifying
    @Query("""
        update NotificationEntity n set n.channelStatus = :status, n.sentAt = :sent, n.nextAttemptAt = :next
        where n.id = :id and n.retryCount = :attempt and n.channelStatus in
            (com.petcare.backend.notification.ChannelStatus.PENDING, com.petcare.backend.notification.ChannelStatus.FAILED)
    """)
    fun finishAttempt(
        @Param("id") id: Long,
        @Param("attempt") attempt: Int,
        @Param("status") status: ChannelStatus,
        @Param("sent") sent: Instant?,
        @Param("next") next: Instant?,
    ): Int
}
