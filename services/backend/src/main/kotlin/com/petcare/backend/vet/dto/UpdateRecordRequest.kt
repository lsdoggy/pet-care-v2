package com.petcare.backend.vet.dto

import jakarta.validation.constraints.PastOrPresent
import jakarta.validation.constraints.Size
import java.time.LocalDate

/**
 * PATCH semantics: every field is optional; `null` means "keep current value".
 * petId/appointmentId are not updatable — use DELETE + POST to re-link a record.
 */
@JvmRecord
data class UpdateRecordRequest(
    @field:PastOrPresent(message = "Visit date cannot be in the future")
    val visitDate: LocalDate?,
    @field:Size(max = 4000, message = "Diagnosis must be at most 4000 characters")
    val diagnosisText: String?,
    @field:Size(max = 4000, message = "Recommendations must be at most 4000 characters")
    val recommendationsText: String?,
    @field:Size(max = 4000, message = "Prescriptions must be at most 4000 characters")
    val prescriptionsText: String?,
)
