package com.petcare.backend.task.dto

import com.petcare.backend.task.CareTaskEntity
import com.petcare.backend.task.CareTaskStatus
import com.petcare.backend.task.CareTaskType
import java.time.Instant

@JvmRecord
data class CareTaskDto(
    val id: Long,
    val petId: Long,
    val petName: String,
    val title: String,
    val type: CareTaskType,
    /** UTC instant — clients convert to local time for display. */
    val dueAt: Instant,
    val status: CareTaskStatus,
    val recurrenceRule: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        @JvmStatic
        fun from(entity: CareTaskEntity, petName: String): CareTaskDto = CareTaskDto(
            requireNotNull(entity.id),
            entity.petId,
            petName,
            entity.title,
            entity.type,
            entity.dueAt,
            entity.status,
            entity.recurrenceRule,
            entity.createdAt,
            entity.updatedAt,
        )
    }
}
