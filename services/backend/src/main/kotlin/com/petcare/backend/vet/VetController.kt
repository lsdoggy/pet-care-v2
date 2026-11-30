package com.petcare.backend.vet

import com.petcare.backend.vet.dto.AppointmentDto
import com.petcare.backend.vet.dto.CreateAppointmentRequest
import com.petcare.backend.vet.dto.CreateRecordRequest
import com.petcare.backend.vet.dto.HistoryEventDto
import com.petcare.backend.vet.dto.RecordDto
import com.petcare.backend.vet.dto.UpdateAppointmentRequest
import com.petcare.backend.vet.dto.UpdateRecordRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

/**
 * Sprint 4: Veterinary Appointments & Records CRUD.
 * Layering: Controller -> [VetService] -> Repositories; no business logic here.
 */
@RestController
@RequestMapping("/api/v1")
class VetController(
    private val vetService: VetService,
) {
    /** All appointments of the currently authenticated user, soonest first. */
    @GetMapping("/appointments")
    fun listAppointments(authentication: Authentication): List<AppointmentDto> =
        vetService.listMyAppointments(authentication.name)

    @GetMapping("/appointments/{id}")
    fun getAppointment(@PathVariable id: Long, authentication: Authentication): AppointmentDto =
        vetService.getAppointment(id, authentication.name)

    @PostMapping("/appointments")
    @ResponseStatus(HttpStatus.CREATED)
    fun createAppointment(
        @Valid @RequestBody request: CreateAppointmentRequest,
        authentication: Authentication,
    ): AppointmentDto = vetService.createAppointment(request, authentication.name)

    @PatchMapping("/appointments/{id}")
    fun updateAppointment(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateAppointmentRequest,
        authentication: Authentication,
    ): AppointmentDto = vetService.updateAppointment(id, request, authentication.name)

    /** Hard delete; linked records are kept but unlinked. */
    @DeleteMapping("/appointments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteAppointment(@PathVariable id: Long, authentication: Authentication) {
        vetService.deleteAppointment(id, authentication.name)
    }

    /** All records of the currently authenticated user, newest visit first. */
    @GetMapping("/records")
    fun listRecords(authentication: Authentication): List<RecordDto> = vetService.listMyRecords(authentication.name)

    @GetMapping("/records/{id}")
    fun getRecord(@PathVariable id: Long, authentication: Authentication): RecordDto =
        vetService.getRecord(id, authentication.name)

    @PostMapping("/records")
    @ResponseStatus(HttpStatus.CREATED)
    fun createRecord(
        @Valid @RequestBody request: CreateRecordRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) key: String?,
        authentication: Authentication,
    ): RecordDto = vetService.createRecord(request, authentication.name, key)

    @PatchMapping("/records/{id}")
    fun updateRecord(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateRecordRequest,
        authentication: Authentication,
    ): RecordDto = vetService.updateRecord(id, request, authentication.name)

    /** Deletes the record and its attachment files from disk. */
    @DeleteMapping("/records/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun deleteRecord(@PathVariable id: Long, authentication: Authentication) {
        vetService.deleteRecord(id, authentication.name)
    }

    /** Attaches a PDF/image (photo of a document etc.) to an existing record. */
    @PostMapping("/records/{id}/attachments")
    fun addAttachment(
        @PathVariable id: Long,
        @RequestParam("file") file: MultipartFile,
        @RequestHeader(value = "Idempotency-Key", required = false) key: String?,
        authentication: Authentication,
    ): RecordDto = vetService.addRecordAttachment(id, file, authentication.name, key)

    /** Combined timeline (appointments + records) for one pet, newest event first. */
    @GetMapping("/pets/{petId}/history")
    fun history(@PathVariable petId: Long, authentication: Authentication): List<HistoryEventDto> =
        vetService.getPetHistory(petId, authentication.name)
}
