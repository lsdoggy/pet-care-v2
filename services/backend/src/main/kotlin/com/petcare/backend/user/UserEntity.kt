package com.petcare.backend.user

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.Table
import java.time.Instant
import org.hibernate.annotations.DynamicUpdate

@Entity
@DynamicUpdate
@Table(name = "users")
class UserEntity(
    email: String,
    passwordHash: String,
    firstName: String?,
    phone: String?,
) {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    val persistedId: Long
        get() = checkNotNull(id)

    @field:Column(nullable = false, unique = true)
    var email: String = email
        protected set

    @field:Column(name = "password_hash", nullable = false)
    var passwordHash: String = passwordHash
        protected set

    /** Design Sprint 1: optional profile fields collected at sign-up. */
    @field:Column(name = "first_name")
    var firstName: String? = firstName

    /** Design Sprint 1: optional contact phone (nullable, backward compatible). */
    @field:Column(name = "phone")
    var phone: String? = phone

    /** Sprint 6: user-level channel switches (profile settings Push On/Off). */
    @field:Column(name = "push_notifications_enabled", nullable = false)
    var pushNotificationsEnabled: Boolean = true

    /** Sprint 6: opt-in email notifications (off by default — emails are only for important events). */
    @field:Column(name = "email_notifications_enabled", nullable = false)
    var emailNotificationsEnabled: Boolean = false

    @field:Column(name = "created_at", nullable = false, updatable = false)
    lateinit var createdAt: Instant
        protected set

    @field:Column(name = "recovery_token_hash", length = 64)
    private var recoveryTokenHash: String? = null

    @field:Column(name = "recovery_token_expires_at")
    private var recoveryTokenExpiresAt: Instant? = null

    @field:Column(name = "password_reset_token_hash", length = 64)
    private var passwordResetTokenHash: String? = null

    @field:Column(name = "password_reset_token_expires_at")
    private var passwordResetTokenExpiresAt: Instant? = null

    @field:Column(name = "session_version", nullable = false)
    var sessionVersion: Int = 0
        protected set

    @field:Column(name = "hour_reminder_enabled", nullable = false)
    var hourReminderEnabled: Boolean = true

    @field:Column(name = "day_reminder_enabled", nullable = false)
    var dayReminderEnabled: Boolean = false

    @field:Column(name = "overdue_reminder_enabled", nullable = false)
    var overdueReminderEnabled: Boolean = false

    @field:Column(name = "low_stock_notification_enabled", nullable = false)
    var lowStockNotificationEnabled: Boolean = false

    constructor(email: String, passwordHash: String) : this(email, passwordHash, null, null)

    fun isDeactivated(): Boolean = recoveryTokenHash != null

    fun deactivate(tokenHash: String, expiresAt: Instant) {
        setRecoveryToken(tokenHash, expiresAt)
        passwordResetTokenHash = null
        passwordResetTokenExpiresAt = null
        sessionVersion++
    }

    internal fun setRecoveryToken(tokenHash: String, expiresAt: Instant) {
        recoveryTokenHash = tokenHash
        recoveryTokenExpiresAt = expiresAt
    }

    internal fun setPasswordResetToken(tokenHash: String, expiresAt: Instant) {
        passwordResetTokenHash = tokenHash
        passwordResetTokenExpiresAt = expiresAt
    }

    fun emailLinkExpiresAt(): Instant? = if (isDeactivated()) recoveryTokenExpiresAt else passwordResetTokenExpiresAt

    @PrePersist
    fun onCreate() {
        if (!::createdAt.isInitialized) {
            createdAt = Instant.now()
        }
    }

    fun isDayReminderEnabled(): Boolean = dayReminderEnabled

    fun isOverdueReminderEnabled(): Boolean = overdueReminderEnabled

    fun isLowStockNotificationEnabled(): Boolean = lowStockNotificationEnabled

    fun isHourReminderEnabled(): Boolean = hourReminderEnabled

    fun isPushNotificationsEnabled(): Boolean = pushNotificationsEnabled

    fun isEmailNotificationsEnabled(): Boolean = emailNotificationsEnabled
}
