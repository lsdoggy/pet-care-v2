package com.petcare.backend.notification

import com.fasterxml.jackson.databind.ObjectMapper
import com.petcare.backend.device.UserDeviceEntity
import com.petcare.backend.device.UserDeviceRepository
import com.petcare.backend.error.AccessDeniedForResourceException
import com.petcare.backend.error.NotificationNotFoundException
import com.petcare.backend.notification.dto.NotificationDto
import com.petcare.backend.user.UserEntity
import com.petcare.backend.user.UserRepository
import java.time.Instant
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * Sprint 6: notification domain service (Controller -> Service -> Repository).
 * All business logic for creating rows, fan-out to devices and status transitions lives here.
 */
@Service
class NotificationService(
    private val notificationRepository: NotificationRepository,
    private val deviceRepository: UserDeviceRepository,
    private val userRepository: UserRepository,
    private val pushSenders: List<PushSender>,
    private val mailSender: MailSender,
    private val webPush: WebPushSubscriptions,
    private val retries: NotificationRetryQueue,
) {
    private val mapper: ObjectMapper = ObjectMapper()

    /** Per-user feed for web/mobile (newest first). */
    @Transactional(readOnly = true)
    fun listForUser(email: String): List<NotificationDto> {
        val user = resolveUser(email)
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(user.persistedId).stream()
            .map(NotificationDto::from)
            .toList()
    }

    /** Badge counter: rows still in "sent" state (delivered but not opened). */
    @Transactional(readOnly = true)
    fun unreadCount(email: String): Long {
        val user = resolveUser(email)
        return notificationRepository.countByUserIdAndChannelStatus(user.persistedId, ChannelStatus.SENT)
    }

    /** channel_status: sent -> read (idempotent from the client's perspective). */
    @Transactional
    fun markRead(id: Long, email: String): NotificationDto {
        val user = resolveUser(email)
        val entity = notificationRepository.findById(id)
            .orElseThrow { NotificationNotFoundException(id) }
        if (entity.userId != user.persistedId) {
            throw AccessDeniedForResourceException("Notification " + id + " does not belong to the user")
        }
        if (entity.channelStatus == ChannelStatus.SENT) {
            entity.markRead()
        }
        return NotificationDto.from(entity)
    }

    /**
     * Creates a push notification row and fans it out to all enabled devices of the user.
     * Delivery failures do NOT throw: the row stays visible with channel_status=failed
     * (eligible rows are retried within the delivery window).
     */
    @Transactional
    fun push(user: UserEntity, title: String, body: String, payload: Map<String, Any?>?) {
        if (user.isDeactivated() || !user.isPushNotificationsEnabled()) {
            log.debug("Push suppressed for user {}: channel disabled in settings", user.persistedId)
            return
        }
        val devices = deviceRepository.findByUserIdAndPushEnabledTrue(user.persistedId)
        val payloadJson = toJson(payload)
        val notification = notificationRepository.save(NotificationEntity(user.persistedId, NotificationType.PUSH, title, body, payloadJson))

        deliverPush(notification, devices.map(UserDeviceEntity::getToken))
    }

    /** Creates an email notification row and sends it (only called for important events). */
    @Transactional
    fun email(user: UserEntity, title: String, body: String, payload: Map<String, Any?>?) {
        if (user.isDeactivated() || !user.isEmailNotificationsEnabled()) {
            return
        }
        val notification = notificationRepository.save(NotificationEntity(user.persistedId, NotificationType.EMAIL, title, body, toJson(payload)))
        val delivered = mailSender.send(user.email, title, body)
        applyDeliveryResult(notification, delivered)
    }

    fun retryPendingAndFailed(): Int {
        var retried = 0
        for (row in retries.claim(Instant.now())) {
            // The batch shares one lease. Leave unsent rows due if a slow sender used it up.
            if (Instant.now() >= requireNotNull(row.nextAttemptAt)) break
            try {
                if (retry(row)) retried++
            } catch (ex: RuntimeException) {
                log.warn("Retry failed for notification {} ({})", row.id, ex.javaClass.simpleName)
            }
            retries.finish(row, Instant.now())
        }
        return retried
    }

    private fun retry(row: NotificationEntity): Boolean {
        val owner = userRepository.findById(row.userId).orElse(null) ?: return false
        if (owner.isDeactivated()) return false
        val push = row.type == NotificationType.PUSH
        if (push && !owner.isPushNotificationsEnabled()) return false
        val tokens = if (push) deviceRepository.findByUserIdAndPushEnabledTrue(row.userId)
            .map(UserDeviceEntity::getToken) else emptyList()
        val now = Instant.now()
        if (now >= row.createdAt.plusSeconds(RETRY_WINDOW_SECONDS) || now >= requireNotNull(row.nextAttemptAt)) {
            return false
        }
        row.sentAt = now
        if (push) return deliverPush(row, tokens)
        val delivered = mailSender.send(owner.email, row.title, row.body)
        if (delivered) applyDeliveryResult(row, true)
        return delivered
    }

    private fun deliverPush(notification: NotificationEntity, tokens: List<String>): Boolean {
        // Route each token to the sender that supports it (Expo first, raw FCM as fallback).
        val bySender = mutableMapOf<PushSender, MutableList<String>>()
        for (token in tokens) {
            val sender = pushSenders.firstOrNull { it.supports(token) }
            if (sender == null) {
                log.warn("No push sender available for token type of notification {}", notification.id)
                continue
            }
            bySender.getOrPut(sender) { mutableListOf() }.add(token)
        }
        val webDelivery = webPush.deliver(notification.userId, notification.createdAt)
        if (tokens.isEmpty() && !webDelivery.attempted) {
            return false
        }
        var anyDelivered = webDelivery.accepted
        for ((sender, senderTokens) in bySender) {
            val failedTokens = sender.send(senderTokens, notification.title, notification.body, notification.payloadJson)
            anyDelivered = anyDelivered || failedTokens.size < senderTokens.size
        }
        applyDeliveryResult(notification, anyDelivered)
        return true
    }

    private fun applyDeliveryResult(notification: NotificationEntity, delivered: Boolean) {
        notification.channelStatus = if (delivered) ChannelStatus.SENT else ChannelStatus.FAILED
        notification.sentAt = Instant.now()
        notification.nextAttemptAt = notification.nextRetry(requireNotNull(notification.sentAt))
    }

    private fun toJson(payload: Map<String, Any?>?): String? {
        try {
            return if (payload == null || payload.isEmpty()) null else mapper.writeValueAsString(payload)
        } catch (e: Exception) {
            return null
        }
    }

    private fun resolveUser(email: String): UserEntity =
        userRepository.findByEmailIgnoreCase(email.trim { it <= ' ' }.lowercase(java.util.Locale.getDefault()))
        .orElseThrow { AccessDeniedForResourceException("User not found") }

    companion object {
        private val log: Logger = LoggerFactory.getLogger(NotificationService::class.java)
    }
}
