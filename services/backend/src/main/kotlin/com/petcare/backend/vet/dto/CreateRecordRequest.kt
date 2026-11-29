package com.petcare.backend.vet.dto

import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.PastOrPresent
import jakarta.validation.constraints.Size
import java.time.LocalDate

@JvmRecord
data class CreateRecordRequest(
    @field:NotNull(message = "Pet id is required")
    val petId: Long?,
    /** Optional link to an existing appointment of the same owner & pet. */
    val appointmentId: Long?,
    @field:NotNull(message = "Visit date is required")
    @field:PastOrPresent(message = "Visit date cannot be in the future")
    val visitDate: LocalDate?,
    @field:Size(max = 4000, message = "Diagnosis must be at most 4000 characters")
    val diagnosisText: String?,
    @field:Size(max = 4000, message = "Recommendations must be at most 4000 characters")
    val recommendationsText: String?,
    @field:Size(max = 4000, message = "Prescriptions must be at most 4000 characters")
    val prescriptionsText: String?,
)
