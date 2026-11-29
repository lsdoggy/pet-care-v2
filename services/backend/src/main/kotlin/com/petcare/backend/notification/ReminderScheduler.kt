package com.petcare.backend.notification

import com.petcare.backend.pet.PetEntity
import com.petcare.backend.pet.PetRepository
import com.petcare.backend.task.CareTaskEntity
import com.petcare.backend.task.CareTaskRepository
import com.petcare.backend.task.CareTaskStatus
import com.petcare.backend.task.CareTaskType
import com.petcare.backend.user.UserEntity
import com.petcare.backend.user.UserRepository
import java.time.Instant
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** Sends enabled day, hour and overdue care-task reminders. */
@Component
class ReminderScheduler(
    private val careTaskRepository: CareTaskRepository,
    private val petRepository: PetRepository,
    private val userRepository: UserRepository,
    private val notificationService: NotificationService,
    @param:Value("\${app.notifications.reminder-window-minutes:60}") private val reminderWindowMinutes: Int,
) {
    /** Runs every minute; scans tasks due within the next hour (V8 partial index backs the query). */
    @Scheduled(fixedDelayString = "\${app.notifications.scan-interval-ms:60000}",
                   initialDelayString = "\${app.notifications.initial-delay-ms:15000}")
    @Transactional
    fun remindUpcomingTasks() {
        val now = Instant.now()
        val to = now.plusSeconds(reminderWindowMinutes * 60L)
        val dueTasks = careTaskRepository
            .findByStatusAndReminderSentFalseAndDueAtBetweenOrderByDueAtAsc(CareTaskStatus.PENDING, now, to)
        for (task in dueTasks) {
            userRepository.findById(task.ownerId).filter { owner -> !owner.isDeactivated() }.filter(UserEntity::isHourReminderEnabled).ifPresent { owner ->
                sendReminder(task, owner, false, formatDue(task.dueAt, now))
                task.reminderSent = true
            }
        }

        for (task in careTaskRepository
            .findByStatusAndDayReminderSentFalseAndDueAtGreaterThanAndDueAtLessThanEqual(CareTaskStatus.PENDING, to, now.plusSeconds(86400))) {
            userRepository.findById(task.ownerId).filter { owner -> !owner.isDeactivated() }.filter(UserEntity::isDayReminderEnabled).ifPresent { owner ->
                sendReminder(task, owner, false, formatDue(task.dueAt, now))
                task.markDayReminderSent()
            }
        }

        for (task in careTaskRepository
            .findByStatusAndOverdueReminderSentFalseAndDueAtLessThanEqual(CareTaskStatus.PENDING, now)) {
            userRepository.findById(task.ownerId).filter { owner -> !owner.isDeactivated() }.filter(UserEntity::isOverdueReminderEnabled).ifPresent { owner ->
                sendReminder(task, owner, true, "просрочена")
                task.markOverdueReminderSent()
            }
        }
    }

    private fun sendReminder(task: CareTaskEntity, owner: UserEntity, overdue: Boolean, status: String) {
        val petName = petRepository.findById(task.petId)
            .map(PetEntity::name).orElse("Питомец")
        val title = if (overdue) "Задача просрочена" else "Напоминание об уходе"
        val body = "Задача «${task.title}» ($petName) $status"
        val payload = mapOf(
            "careTaskId" to requireNotNull(task.id),
            "taskTitle" to task.title,
            "petName" to petName,
            "overdue" to overdue,
            "petId" to task.petId,
            "type" to task.type.name.lowercase(java.util.Locale.getDefault()),
            "dueAt" to task.dueAt.toString(),
        )

        notificationService.push(owner, title, body, payload)
        if (IMPORTANT_TYPES.contains(task.type)) {
            notificationService.email(owner, title, body, payload)
        }
    }

    /** Minimal retry logic: re-deliver pending/failed notifications once per minute. */
    @Scheduled(fixedDelayString = "\${app.notifications.retry-interval-ms:60000}",
                   initialDelayString = "\${app.notifications.initial-delay-ms:30000}")
    fun retryUndelivered() {
        val retried = notificationService.retryPendingAndFailed()
        if (retried > 0) {
            log.info("Notification retry pass: re-delivered {} row(s)", retried)
        }
    }

    companion object {
        private val log: Logger = LoggerFactory.getLogger(ReminderScheduler::class.java)

        /** Task types considered "important" — these additionally trigger an email. */
        private val IMPORTANT_TYPES: List<CareTaskType> = listOf(CareTaskType.MEDICATION, CareTaskType.VACCINATION)

        private fun formatDue(dueAt: Instant, now: Instant): String {
            val minutes = java.time.Duration.between(now, dueAt).toMinutes()
            if (minutes <= 0) {
                return "запланирована на сейчас"
            }
            if (minutes < 60) {
                return "запланирована через " + minutes + " мин."
            }
            val hours = minutes / 60
            return "запланирована через " + hours + " ч."
        }
    }
}
