package com.petcare.backend.vet.dto

import com.petcare.backend.vet.AppointmentStatus
import com.petcare.backend.vet.VetAppointmentEntity
import java.math.BigDecimal
import java.time.Instant

@JvmRecord
data class AppointmentDto(
    val id: Long,
    val petId: Long,
    val petName: String,
    val clinicName: String,
    val doctorName: String?,
    /** UTC instant — clients convert to local time for display. */
    val scheduledAt: Instant,
    val durationMinutes: Int,
    val status: AppointmentStatus,
    val address: String?,
    val cost: BigDecimal?,
    val currency: String?,
    val notes: String?,
    val reason: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        @JvmStatic
        fun from(entity: VetAppointmentEntity, petName: String): AppointmentDto = AppointmentDto(
            requireNotNull(entity.id),
            entity.petId,
            petName,
            entity.clinicName,
            entity.doctorName,
            entity.scheduledAt,
            entity.durationMinutes,
            entity.status,
            entity.address,
            entity.cost,
            entity.currency,
            entity.notes,
            entity.reason,
            entity.createdAt,
            entity.updatedAt,
        )
    }
}
