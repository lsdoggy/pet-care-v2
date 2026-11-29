package com.petcare.backend.vet.dto

import com.petcare.backend.vet.AppointmentStatus
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.Instant

@JvmRecord
data class CreateAppointmentRequest(
    @field:NotNull(message = "Pet id is required")
    val petId: Long?,
    @field:NotNull(message = "Clinic name is required")
    @field:Size(min = 1, max = 150, message = "Clinic name must be between 1 and 150 characters")
    val clinicName: String?,
    @field:Size(max = 150, message = "Doctor name must be at most 150 characters")
    val doctorName: String?,
    @field:NotNull(message = "Scheduled date is required")
    val scheduledAt: Instant?,
    @field:Min(value = 5, message = "Duration must be at least 5 minutes")
    @field:Max(value = 480, message = "Duration must be at most 480 minutes")
    val durationMinutes: Int?,
    /** Optional; defaults to SCHEDULED on the backend. */
    val status: AppointmentStatus?,
    @field:Size(max = 255, message = "Address must be at most 255 characters")
    val address: String?,
    @field:DecimalMin(value = "0", message = "Cost cannot be negative")
    @field:DecimalMax(value = "99999999.99", message = "Cost is too large")
    val cost: BigDecimal?,
    @field:Pattern(regexp = "^[A-Za-z]{3}\$", message = "Currency must be a 3-letter ISO-4217 code, e.g. USD")
    val currency: String?,
    @field:Size(max = 2000, message = "Notes must be at most 2000 characters")
    val notes: String?,
    @field:Size(max = 2000, message = "Reason must be at most 2000 characters")
    val reason: String?,
)
