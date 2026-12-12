package com.petcare.backend.notification

import java.time.Instant
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class NotificationRetryQueue(private val notifications: NotificationRepository) {
    // Commit the lease before doing network I/O. The incremented count identifies
    // this attempt so a worker returning after a reclaim cannot overwrite its successor.
    @Transactional
    fun claim(now: Instant): List<NotificationEntity> {
        val cutoff = now.minusSeconds(RETRY_WINDOW_SECONDS)
        notifications.expireBatch(cutoff)
        return notifications.lockDue(now, cutoff).onEach {
            it.retryCount++
            it.nextAttemptAt = now.plusSeconds(300)
        }
    }

    @Transactional
    fun finish(row: NotificationEntity, now: Instant): Boolean {
        val next = row.nextRetry(now)
        return notifications.finishAttempt(
            requireNotNull(row.id), row.retryCount, row.channelStatus, row.sentAt, next,
        ) == 1
    }
}

internal const val RETRY_WINDOW_SECONDS = 24 * 3600L

internal fun NotificationEntity.nextRetry(now: Instant): Instant? {
    if (channelStatus != ChannelStatus.PENDING && channelStatus != ChannelStatus.FAILED) return null
    val delayMinutes = minOf(60L, 1L shl retryCount.coerceAtMost(6))
    return now.plusSeconds(60 * delayMinutes).takeIf { it < createdAt.plusSeconds(RETRY_WINDOW_SECONDS) }
}
