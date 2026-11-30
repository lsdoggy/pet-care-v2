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
     * (the minimal retry pass re-sends those rows later).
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

    /**
     * Minimal retry pass (called by the scheduler): re-delivers rows that are still
     * "pending" (no device was registered at creation time) or "failed". After
     * the retry window expires, the row is skipped.
     */
    @Transactional
    fun retryPendingAndFailed(): Int {
        val retryable = notificationRepository
            .findByChannelStatusInOrderByCreatedAtAsc(listOf(ChannelStatus.PENDING, ChannelStatus.FAILED))
        var retried = 0
        val now = Instant.now()
        for (n in retryable) {
            if (n.sentAt?.isBefore(now.minusSeconds(GIVE_UP_AFTER_SECONDS)) == true) {
                continue
            }
            val owner = userRepository.findById(n.userId).orElse(null)
            if (owner == null || owner.isDeactivated()) {
                continue
            }
            if (n.type == NotificationType.PUSH) {
                if (!owner.isPushNotificationsEnabled()) {
                    continue
                }
                val tokens = deviceRepository
                    .findByUserIdAndPushEnabledTrue(n.userId).map(UserDeviceEntity::getToken)
                if (deliverPush(n, tokens)) {
                    retried++
                }
                bumpAttempt(n, now)
            } else {
                if (mailSender.send(owner.email, n.title, n.body)) {
                    applyDeliveryResult(n, true)
                    retried++
                } else {
                    bumpAttempt(n, now)
                }
            }
        }
        return retried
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
    }

    private fun bumpAttempt(n: NotificationEntity, now: Instant) {
        // sent_at doubles as "last attempt" marker for the give-up window.
        n.sentAt = now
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

        private const val GIVE_UP_AFTER_SECONDS = 24 * 3600L
    }
}
