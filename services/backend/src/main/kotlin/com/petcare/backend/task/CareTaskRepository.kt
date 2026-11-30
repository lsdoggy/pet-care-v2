package com.petcare.backend.task

import java.time.Instant
import org.springframework.data.jpa.repository.JpaRepository

interface CareTaskRepository : JpaRepository<CareTaskEntity, Long> {
    /** Upcoming tasks of the current user: pending only, nearest first (uses idx_care_tasks_upcoming). */
    fun findByOwnerIdAndStatusOrderByDueAtAsc(ownerId: Long, status: CareTaskStatus): List<CareTaskEntity>

    fun findByOwnerIdOrderByDueAtAsc(ownerId: Long): List<CareTaskEntity>

    fun existsByPetIdAndStatus(petId: Long, status: CareTaskStatus): Boolean

    /**
     * Sprint 6 scheduler scan: pending, not-yet-reminded tasks due within [from, to].
     * Uses the partial index idx_care_tasks_due_reminder (V8 migration).
     */
    fun findByStatusAndReminderSentFalseAndDueAtBetweenOrderByDueAtAsc(
        status: CareTaskStatus,
        from: Instant,
        to: Instant,
    ): List<CareTaskEntity>

    fun findByStatusAndDayReminderSentFalseAndDueAtGreaterThanAndDueAtLessThanEqual(
        status: CareTaskStatus,
        from: Instant,
        to: Instant,
    ): List<CareTaskEntity>

    fun findByStatusAndOverdueReminderSentFalseAndDueAtLessThanEqual(
        status: CareTaskStatus,
        to: Instant,
    ): List<CareTaskEntity>
}
