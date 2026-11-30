package com.petcare.backend.notification

import com.petcare.backend.error.AccessDeniedForResourceException
import com.petcare.backend.user.UserEntity
import com.petcare.backend.user.UserRepository
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.dao.DuplicateKeyException
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Service
import org.springframework.web.server.ResponseStatusException

@Service
class WebPushSubscriptions(
    private val jdbc: JdbcTemplate,
    private val users: UserRepository,
    private val transport: WebPushTransport,
) {
    fun publicKey(): String = transport.publicKey()

    fun subscribe(email: String, endpoint: String) {
        if (!transport.enabled()) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Web Push is unavailable")
        }
        try {
            WebPushTransport.validateEndpoint(endpoint)
        } catch (e: IllegalArgumentException) {
            throw ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Apple Web Push endpoint")
        }
        val owner = ownerId(email)
        try {
            jdbc.update("INSERT INTO web_push_subscriptions (user_id, endpoint) VALUES (?, ?)", owner, endpoint)
        } catch (e: DuplicateKeyException) {
            if (!ownsEndpoint(owner, endpoint)) {
                throw AccessDeniedForResourceException("Subscription unavailable")
            }
        }
    }

    fun isSubscribed(email: String, endpoint: String): Boolean = ownsEndpoint(ownerId(email), endpoint)

    fun unsubscribe(email: String, endpoint: String) {
        jdbc.update("DELETE FROM web_push_subscriptions WHERE user_id = ? AND endpoint = ?", ownerId(email), endpoint)
    }

    fun deliver(userId: Long, notificationCreatedAt: Instant): Delivery {
        if (!transport.enabled() || notificationCreatedAt.isBefore(Instant.now().minusSeconds(300))) {
            return Delivery(false, false)
        }
        val subscriptions = jdbc.query("""
                        SELECT id, endpoint FROM web_push_subscriptions WHERE user_id = ? AND created_at <= ?
                        """, { rs, _ -> Subscription(rs.getLong(1), rs.getString(2)) }, userId, notificationCreatedAt.atOffset(ZoneOffset.UTC))
        var delivered = false
        for (subscription in subscriptions) {
            try {
                val status = transport.send(subscription.endpoint)
                if (status == 404 || status == 410) {
                    jdbc.update("DELETE FROM web_push_subscriptions WHERE id = ?", subscription.id)
                } else if (status >= 200 && status < 300) {
                    delivered = true
                } else {
                    log.warn("Apple Web Push returned HTTP {}", status)
                }
            } catch (e: IOException) {
                log.warn("Apple Web Push request failed ({})", e.javaClass.simpleName)
            } catch (e: IllegalArgumentException) {
                log.warn("Apple Web Push request failed ({})", e.javaClass.simpleName)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            }
        }
        return Delivery(!subscriptions.isEmpty(), delivered)
    }

    private fun ownsEndpoint(owner: Long, endpoint: String): Boolean = true == jdbc.queryForObject("""
                    SELECT EXISTS (SELECT 1 FROM web_push_subscriptions WHERE user_id = ? AND endpoint = ?)
                    """, Boolean::class.javaObjectType, owner, endpoint)

    private fun ownerId(email: String): Long = users.findByEmailIgnoreCase(email).filter { user -> !user.isDeactivated() }
        .map(UserEntity::persistedId)
        .orElseThrow { AccessDeniedForResourceException("User not found") }

    @JvmRecord
    data class Delivery(
        val attempted: Boolean,
        val accepted: Boolean,
    )

    @JvmRecord
    data class Subscription(
        val id: Long,
        val endpoint: String,
    )

    companion object {
        private val log: Logger = LoggerFactory.getLogger(WebPushSubscriptions::class.java)
    }
}
