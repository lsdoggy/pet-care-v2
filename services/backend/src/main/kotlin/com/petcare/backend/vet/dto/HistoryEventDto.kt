package com.petcare.backend.vet.dto

import java.time.Instant

/**
 * One event in the merged per-pet chronology returned by GET /api/v1/pets/{id}/history.
 * Exactly one of `appointment`/`record` is non-null.
 */
@JvmRecord
data class HistoryEventDto(
    val kind: Kind,
    /** Appointment: scheduledAt instant; Record: visitDate at start of day UTC. */
    val eventAt: Instant,
    val appointment: AppointmentDto?,
    val record: RecordDto?,
) {
    enum class Kind {
        APPOINTMENT,
        RECORD,
    }
}
