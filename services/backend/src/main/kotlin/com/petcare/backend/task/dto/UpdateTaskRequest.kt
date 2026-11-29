package com.petcare.backend.task.dto

import com.petcare.backend.task.CareTaskStatus
import com.petcare.backend.task.CareTaskType
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.Instant

/**
 * PATCH semantics: every field is optional; `null` means "keep current value".
 * Status may be flipped manually (e.g. reopen a task); completing with recurrence
 * should go through POST /tasks/{id}/complete instead.
 */
@JvmRecord
data class UpdateTaskRequest(
    @field:Size(min = 1, max = 150, message = "Title must be between 1 and 150 characters")
    val title: String?,
    val type: CareTaskType?,
    val dueAt: Instant?,
    val status: CareTaskStatus?,
    /** Empty string clears the recurrence rule; case-insensitive unit is accepted. */
    @field:Size(max = 50, message = "Recurrence rule must be at most 50 characters")
    @field:Pattern(regexp = "^\$|^(?i:DAILY|WEEKLY|MONTHLY|YEARLY):[1-9][0-9]{0,3}\$",
                    message = "Recurrence rule must look like MONTHLY:1, WEEKLY:2, DAILY:1 or YEARLY:1")
    val recurrenceRule: String?,
)
