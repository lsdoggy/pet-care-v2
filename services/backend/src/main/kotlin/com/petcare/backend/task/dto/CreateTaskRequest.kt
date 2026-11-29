package com.petcare.backend.task.dto

import com.petcare.backend.task.CareTaskType
import jakarta.validation.constraints.Future
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.time.Instant

@JvmRecord
data class CreateTaskRequest(
    @field:NotNull(message = "Pet id is required")
    val petId: Long?,
    @field:NotNull(message = "Title is required")
    @field:Size(min = 1, max = 150, message = "Title must be between 1 and 150 characters")
    val title: String?,
    @field:NotNull(message = "Type is required")
    val type: CareTaskType?,
    @field:NotNull(message = "Due date is required")
    @field:Future(message = "Due date must be in the future")
    val dueAt: Instant?,
    /**
     * Optional recurrence rule, e.g. "MONTHLY:1", "WEEKLY:2", "DAILY:3", "YEARLY:1".
     * Case-insensitive on the backend; an empty string means "no recurrence".
     */
    @field:Size(max = 50, message = "Recurrence rule must be at most 50 characters")
    @field:Pattern(regexp = "^\$|^(?i:DAILY|WEEKLY|MONTHLY|YEARLY):[1-9][0-9]{0,3}\$",
                    message = "Recurrence rule must look like MONTHLY:1, WEEKLY:2, DAILY:1 or YEARLY:1")
    val recurrenceRule: String?,
)
