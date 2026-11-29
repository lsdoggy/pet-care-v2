package com.petcare.backend.task

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.Instant

@Entity
@Table(name = "care_tasks")
class CareTaskEntity(
    petId: Long,
    ownerId: Long,
    title: String,
    type: CareTaskType,
    dueAt: Instant,
    recurrenceRule: String?,
) {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @field:Column(name = "pet_id", nullable = false)
    var petId: Long = petId
        protected set

    /** Denormalized for fast "upcoming tasks" queries and ownership checks. */
    @field:Column(name = "owner_id", nullable = false)
    var ownerId: Long = ownerId
        protected set

    @field:Column(nullable = false)
    var title: String = title

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 30)
    var type: CareTaskType = type

    /** Due moment stored in UTC (Instant is timezone-agnostic). */
    @field:Column(name = "due_at", nullable = false)
    var dueAt: Instant = dueAt
        set(dueAt) {
            if (field != dueAt) {
                reminderSent = false
                dayReminderSent = false
                overdueReminderSent = false
            }
            field = dueAt
        }

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 20)
    var status: CareTaskStatus = CareTaskStatus.PENDING

    /** Optional recurrence rule, e.g. "MONTHLY:1", "WEEKLY:2", "DAILY:1", "YEARLY:1". */
    @field:Column(name = "recurrence_rule", length = 50)
    var recurrenceRule: String? = recurrenceRule

    /** Sprint 6: set by the reminder scheduler so a task is notified only once. */
    @field:Column(name = "reminder_sent", nullable = false)
    var reminderSent: Boolean = false

    @field:Column(name = "created_at", nullable = false, updatable = false)
    lateinit var createdAt: Instant
        protected set

    @field:Column(name = "updated_at", nullable = false)
    lateinit var updatedAt: Instant
        protected set

    @field:Column(name = "day_reminder_sent", nullable = false)
    var dayReminderSent: Boolean = false
        protected set

    @field:Column(name = "overdue_reminder_sent", nullable = false)
    var overdueReminderSent: Boolean = false
        protected set

    @PrePersist
    fun onCreate() {
        val now = Instant.now()
        if (!::createdAt.isInitialized) {
            createdAt = now
        }
        updatedAt = now
    }

    @PreUpdate
    fun onUpdate() {
        updatedAt = Instant.now()
    }

    fun markDayReminderSent() {
        dayReminderSent = true
    }

    fun markOverdueReminderSent() {
        overdueReminderSent = true
    }

    fun isReminderSent(): Boolean = reminderSent
}
