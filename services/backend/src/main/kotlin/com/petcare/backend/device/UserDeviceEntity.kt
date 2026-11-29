package com.petcare.backend.device

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "user_devices")
class UserDeviceEntity(userId: Long, token: String, platform: String) {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    private var id: Long? = null

    @field:Column(name = "user_id", nullable = false)
    private var userId: Long = userId

    @field:Column(nullable = false, length = 512)
    private var token: String = token

    @field:Column(nullable = false, length = 10)
    private var platform: String = platform

    @field:Column(name = "push_enabled", nullable = false)
    private var pushEnabled: Boolean = true

    @field:Column(name = "created_at", nullable = false, updatable = false)
    private lateinit var createdAt: Instant

    @field:Column(name = "last_seen_at", nullable = false)
    private lateinit var lastSeenAt: Instant

    fun getId(): Long? = id

    fun getUserId(): Long = userId

    fun getToken(): String = token

    fun getPlatform(): String = platform

    fun getCreatedAt(): Instant = createdAt

    fun getLastSeenAt(): Instant = lastSeenAt

    fun isPushEnabled(): Boolean = pushEnabled

    fun register(userId: Long, platform: String) {
        this.userId = userId
        this.platform = platform
        pushEnabled = true
        lastSeenAt = Instant.now()
    }

    @PrePersist
    private fun onCreate() {
        val now = Instant.now()
        if (!::createdAt.isInitialized) createdAt = now
        lastSeenAt = now
    }

    @PreUpdate
    private fun onUpdate() {
        lastSeenAt = Instant.now()
    }
}
