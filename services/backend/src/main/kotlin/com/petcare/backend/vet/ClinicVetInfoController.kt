package com.petcare.backend.vet

import com.petcare.backend.vet.dto.CreateClinicAppointmentRequest
import jakarta.validation.Valid
import org.springframework.beans.factory.annotation.Value
import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.server.ResponseStatusException

@RestController
class ClinicVetInfoController(
    private val vetService: VetService,
    @param:Value("\${petcare.vetinfo.pet-id:\${PETCARE_VETINFO_PET_ID:0}}") private val petId: Long,
    @Value("\${petcare.vetinfo.clinic-name:\${PETCARE_VETINFO_CLINIC_NAME:}}") clinicName: String,
) {
    private val clinicName: String

    init {
        this.clinicName = clinicName.trim { it <= ' ' }
    }

    @PostMapping(path = ["/api/v1/vetinfo"], consumes = ["application/json"])
    @ResponseStatus(HttpStatus.CREATED)
    fun createAppointment(@Valid @RequestBody request: CreateClinicAppointmentRequest): Map<String, Long> {
        if (petId <= 0 || clinicName.isEmpty() || clinicName.length > 150) {
            throw ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)
        }
        return mapOf("appointmentId" to vetService.createClinicAppointment(petId, clinicName, request))
    }
}
