package com.petcare.backend.vet

import com.petcare.backend.error.AccessDeniedForResourceException
import com.petcare.backend.error.AppointmentNotFoundException
import com.petcare.backend.error.InvalidFileException
import com.petcare.backend.error.PetNotFoundException
import com.petcare.backend.error.RecordNotFoundException
import com.petcare.backend.file.FileStorageService
import com.petcare.backend.isJavaBlank
import com.petcare.backend.pet.PetEntity
import com.petcare.backend.pet.PetRepository
import com.petcare.backend.user.UserEntity
import com.petcare.backend.user.UserRepository
import com.petcare.backend.vet.dto.AppointmentDto
import com.petcare.backend.vet.dto.AttachmentDto
import com.petcare.backend.vet.dto.CreateAppointmentRequest
import com.petcare.backend.vet.dto.CreateClinicAppointmentRequest
import com.petcare.backend.vet.dto.CreateRecordRequest
import com.petcare.backend.vet.dto.HistoryEventDto
import com.petcare.backend.vet.dto.RecordDto
import com.petcare.backend.vet.dto.UpdateAppointmentRequest
import com.petcare.backend.vet.dto.UpdateRecordRequest
import java.io.IOException
import java.math.BigDecimal
import java.time.ZoneOffset
import java.util.Comparator
import java.util.stream.Collectors
import java.util.stream.Stream
import org.springframework.core.io.Resource
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionSynchronization
import org.springframework.transaction.support.TransactionSynchronizationManager
import org.springframework.web.multipart.MultipartFile

/**
 * Sprint 4 business logic: veterinary appointments, medical records and the merged
 * per-pet chronology. Ownership model mirrors CareTaskService (denormalized owner_id).
 */
@Service
class VetService(
    private val appointmentRepository: VetAppointmentRepository,
    private val recordRepository: VetRecordRepository,
    private val petRepository: PetRepository,
    private val userRepository: UserRepository,
    private val fileStorageService: FileStorageService,
    private val idempotency: VetRecordIdempotency,
) {
    @Transactional(readOnly = true)
    fun loadAttachment(filename: String, email: String): Resource {
        if (!filename.matches(Regex("[a-fA-F0-9-]+\\.(pdf|jpg|jpeg|png|webp)"))) {
            throw AccessDeniedForResourceException("Attachment not found")
        }
        val path = FileStorageService.RECORD_ATTACHMENT_PREFIX + filename
        val legacyPath = FileStorageService.LEGACY_RECORD_ATTACHMENT_PREFIX + filename
        val storedUrl = recordRepository.findAttachmentCandidates(resolveUser(email).persistedId, filename)
            .stream()
            .flatMap { json -> RecordDto.parseAttachments(json).stream() }
            .map { attachment -> attachment.url }
            .filter { url -> path == url || legacyPath == url }
            .findFirst()
            .orElseThrow { AccessDeniedForResourceException("Attachment not found") }
        return fileStorageService.loadRecordAttachment(storedUrl)
    }

    @Transactional(readOnly = true)
    fun listMyAppointments(email: String): List<AppointmentDto> {
        val user = resolveUser(email)
        return toAppointmentDtoList(appointmentRepository.findByOwnerIdOrderByScheduledAtAsc(user.persistedId))
    }

    @Transactional(readOnly = true)
    fun getAppointment(id: Long, email: String): AppointmentDto = toAppointmentDto(loadOwnedAppointment(id, email))

    @Transactional
    fun createAppointment(request: CreateAppointmentRequest, email: String): AppointmentDto {
        val user = resolveUser(email)
        val pet = loadOwnedPet(requireNotNull(request.petId), user.persistedId)
        return saveAppointment(request, pet, user.persistedId)
    }

    @Transactional
    fun createClinicAppointment(
        petId: Long,
        clinicName: String,
        request: CreateClinicAppointmentRequest,
    ): Long {
        val pet = petRepository.findByIdAndDeletedFalse(petId)
            .orElseThrow { PetNotFoundException(petId) }
        val appointment = CreateAppointmentRequest(
            petId = petId,
            clinicName = clinicName,
            doctorName = request.doctorName,
            scheduledAt = request.scheduledAt,
            durationMinutes = request.durationMinutes,
            status = AppointmentStatus.SCHEDULED,
            address = request.address,
            cost = request.cost,
            currency = request.currency,
            notes = request.notes,
            reason = request.reason,
        )
        return saveAppointment(appointment, pet, pet.ownerId).id
    }

    private fun saveAppointment(request: CreateAppointmentRequest, pet: PetEntity, ownerId: Long): AppointmentDto {
        val appointment = VetAppointmentEntity(
            requireNotNull(pet.id),
            ownerId,
            requireNotNull(request.clinicName).trim { it <= ' ' },
            requireNotNull(request.scheduledAt),
        )
        applyAppointmentFields(
            appointment, request.doctorName, request.durationMinutes, request.status,
            request.address, request.cost, request.currency, request.notes,
        )
        appointment.reason = blankToNull(request.reason)
        return toAppointmentDto(appointmentRepository.save(appointment))
    }

    /** PATCH semantics: null fields keep their current values. */
    @Transactional
    fun updateAppointment(id: Long, request: UpdateAppointmentRequest, email: String): AppointmentDto {
        val appointment = loadOwnedAppointment(id, email)
        if (request.clinicName != null && !request.clinicName.isJavaBlank()) {
            appointment.clinicName = request.clinicName.trim { it <= ' ' }
        }
        if (request.doctorName != null) {
            appointment.doctorName = blankToNull(request.doctorName)
        }
        if (request.scheduledAt != null) {
            appointment.scheduledAt = request.scheduledAt
        }
        if (request.durationMinutes != null) {
            appointment.durationMinutes = request.durationMinutes
        }
        if (request.status != null) {
            appointment.status = request.status
        }
        if (request.address != null) {
            appointment.address = blankToNull(request.address)
        }
        if (request.cost != null) {
            appointment.cost = request.cost
        }
        if (request.currency != null) {
            appointment.currency = request.currency.uppercase(java.util.Locale.getDefault())
        }
        if (request.notes != null) {
            appointment.notes = blankToNull(request.notes)
        }
        if (request.reason != null) {
            appointment.reason = blankToNull(request.reason)
        }
        return toAppointmentDto(appointment)
    }

    /**
     * Hard delete of an appointment. Records that referenced it are kept but unlinked
     * (appointment_id -> null), so medical history is never lost with the booking.
     */
    @Transactional
    fun deleteAppointment(id: Long, email: String) {
        loadOwnedAppointment(id, email)
        for (record in recordRepository.findByAppointmentId(id)) {
            record.appointmentId = null
        }
        appointmentRepository.deleteById(id)
    }

    @Transactional(readOnly = true)
    fun listMyRecords(email: String): List<RecordDto> {
        val user = resolveUser(email)
        return toRecordDtoList(recordRepository.findByOwnerIdOrderByVisitDateDesc(user.persistedId))
    }

    @Transactional(readOnly = true)
    fun getRecord(id: Long, email: String): RecordDto = toRecordDto(loadOwnedRecord(id, resolveUser(email).persistedId))

    @Transactional
    fun createRecord(request: CreateRecordRequest, email: String, key: String?): RecordDto {
        val user = resolveUser(email)
        if (key == null) {
            return insertRecord(request, user, email)
        }
        val fingerprint = idempotency.fingerprint(request, null)
        idempotency.lockOwner(user.persistedId)
        return idempotency.execute(user.persistedId, VetRecordIdempotency.Operation.CREATE, key, fingerprint) { insertRecord(request, user, email) }
    }

    private fun insertRecord(request: CreateRecordRequest, user: UserEntity, email: String): RecordDto {
        val pet = loadOwnedPet(requireNotNull(request.petId), user.persistedId)
        val appointmentId = request.appointmentId
        if (appointmentId != null) {
            // Optional link: the appointment must exist and belong to the same owner & pet.
            val appointment = loadOwnedAppointment(appointmentId, email)
            if (appointment.petId != pet.id) {
                throw AccessDeniedForResourceException(
                    "Appointment " + appointmentId + " belongs to another pet",
                )
            }
        }
        val record = VetRecordEntity(
            appointmentId,
            requireNotNull(pet.id),
            user.persistedId,
            requireNotNull(request.visitDate),
        )
        record.diagnosisText = blankToNull(request.diagnosisText)
        record.recommendationsText = blankToNull(request.recommendationsText)
        record.prescriptionsText = blankToNull(request.prescriptionsText)
        record.attachmentsJson = "[]"
        return toRecordDto(recordRepository.save(record))
    }

    /** PATCH semantics: null fields keep their current values. Attachments are managed via upload/delete. */
    @Transactional
    fun updateRecord(id: Long, request: UpdateRecordRequest, email: String): RecordDto {
        val ownerId = resolveUser(email).persistedId
        idempotency.lockOwner(ownerId)
        val record = loadOwnedRecord(id, ownerId)
        if (request.visitDate != null) {
            record.visitDate = request.visitDate
        }
        if (request.diagnosisText != null) {
            record.diagnosisText = blankToNull(request.diagnosisText)
        }
        if (request.recommendationsText != null) {
            record.recommendationsText = blankToNull(request.recommendationsText)
        }
        if (request.prescriptionsText != null) {
            record.prescriptionsText = blankToNull(request.prescriptionsText)
        }
        return toRecordDto(record)
    }

    /** Deletes the record row and best-effort removes its attachment files from disk. */
    @Transactional
    fun deleteRecord(id: Long, email: String) {
        val ownerId = resolveUser(email).persistedId
        idempotency.lockOwner(ownerId)
        val record = loadOwnedRecord(id, ownerId)
        for (attachment in RecordDto.parseAttachments(record.attachmentsJson)) {
            fileStorageService.deleteRecordAttachment(attachment.url)
        }
        recordRepository.deleteById(id)
    }

    /** Stores a PDF/image under ./uploads/records/ and appends it to attachments_jsonb. */
    @Transactional
    fun addRecordAttachment(recordId: Long, file: MultipartFile, email: String, key: String?): RecordDto {
        val user = resolveUser(email)
        if (file.isEmpty) {
            throw InvalidFileException("Uploaded file is empty")
        }
        val fingerprint = if (key == null) {
            null
        } else {
            try {
                file.inputStream.use { content ->
                    idempotency.fingerprint(listOf(recordId, file.originalFilename), content)
                }
            } catch (e: IOException) {
                throw InvalidFileException("Failed to read uploaded file")
            }
        }

        idempotency.lockOwner(user.persistedId)
        if (key == null) {
            return storeAttachment(loadOwnedRecord(recordId, user.persistedId), file)
        }
        return idempotency.execute(
            user.persistedId, VetRecordIdempotency.Operation.ATTACH, key, requireNotNull(fingerprint),
        ) {
            storeAttachment(loadOwnedRecord(recordId, user.persistedId), file)
        }
    }

    private fun storeAttachment(record: VetRecordEntity, file: MultipartFile): RecordDto {
        val stored = try {
            file.inputStream.use { content ->
                val attachment = fileStorageService.storeRecordAttachment(content, file.originalFilename, file.size)
                TransactionSynchronizationManager.registerSynchronization(object : TransactionSynchronization {
                    override fun afterCompletion(status: Int) {
                        if (status == TransactionSynchronization.STATUS_ROLLED_BACK) {
                            fileStorageService.deleteRecordAttachment(attachment.url())
                        }
                    }
                })
                attachment
            }
        } catch (e: IOException) {
            throw InvalidFileException("Failed to read uploaded file")
        }
        val attachments = RecordDto.parseAttachments(record.attachmentsJson).toMutableList()
        attachments.add(AttachmentDto(stored.url(), stored.name(), stored.type(), stored.size()))
        record.attachmentsJson = RecordDto.writeAttachments(attachments)
        return toRecordDto(record)
    }

    /** Combined timeline of appointments + records for one pet, newest event first. */
    @Transactional(readOnly = true)
    fun getPetHistory(petId: Long, email: String): List<HistoryEventDto> {
        val user = resolveUser(email)
        val pet = loadOwnedPet(petId, user.persistedId)

        val appointments = appointmentRepository.findByPetIdOrderByScheduledAtDesc(requireNotNull(pet.id)).stream()
            .map { appointment ->
                HistoryEventDto(
                    HistoryEventDto.Kind.APPOINTMENT, appointment.scheduledAt,
                    toAppointmentDto(appointment, pet.name), null,
                )
            }
        val records = recordRepository.findByPetIdOrderByVisitDateDesc(requireNotNull(pet.id)).stream()
            .map { record ->
                HistoryEventDto(
                    HistoryEventDto.Kind.RECORD, record.visitDate.atStartOfDay(ZoneOffset.UTC).toInstant(),
                    null, toRecordDto(record, pet.name),
                )
            }

        return Stream.concat(appointments, records)
            .sorted(Comparator.comparing(HistoryEventDto::eventAt).reversed())
            .toList()
    }

    private fun applyAppointmentFields(
        appointment: VetAppointmentEntity,
        doctorName: String?,
        durationMinutes: Int?,
        status: AppointmentStatus?,
        address: String?,
        cost: BigDecimal?,
        currency: String?,
        notes: String?,
    ) {
        appointment.doctorName = blankToNull(doctorName)
        appointment.durationMinutes = durationMinutes ?: 30
        appointment.status = status ?: AppointmentStatus.SCHEDULED
        appointment.address = blankToNull(address)
        appointment.cost = cost
        appointment.currency = if (currency != null) currency.uppercase(java.util.Locale.getDefault()) else null
        appointment.notes = blankToNull(notes)
    }

    private fun loadOwnedAppointment(id: Long, email: String): VetAppointmentEntity {
        val user = resolveUser(email)
        val appointment = appointmentRepository.findById(id)
            .orElseThrow { AppointmentNotFoundException(id) }
        if (appointment.ownerId != user.persistedId) {
            // Do not leak existence of other users' appointments.
            throw AccessDeniedForResourceException("Veterinary appointment not found: " + id)
        }
        return appointment
    }

    private fun loadOwnedRecord(id: Long, ownerId: Long): VetRecordEntity {
        val record = recordRepository.findById(id)
            .orElseThrow { RecordNotFoundException(id) }
        if (record.ownerId != ownerId) {
            throw AccessDeniedForResourceException("Veterinary record not found: " + id)
        }
        return record
    }

    private fun loadOwnedPet(petId: Long, userId: Long): PetEntity {
        val pet = petRepository.findByIdAndDeletedFalse(petId)
            .orElseThrow { PetNotFoundException(petId) }
        if (pet.ownerId != userId) {
            throw AccessDeniedForResourceException("Pet not found: " + petId)
        }
        return pet
    }

    private fun resolveUser(email: String): UserEntity = userRepository.findByEmailIgnoreCase(email)
        .orElseThrow { AccessDeniedForResourceException("User not found") }

    private fun toAppointmentDtoList(entities: List<VetAppointmentEntity>): List<AppointmentDto> {
        if (entities.isEmpty()) {
            return emptyList()
        }
        val petNames = loadPetNames(entities.stream().map(VetAppointmentEntity::petId).toList())
        return entities.stream()
            .map { a -> AppointmentDto.from(a, petNames.getOrDefault(a.petId, "Unknown pet")) }
            .toList()
    }

    private fun toRecordDtoList(entities: List<VetRecordEntity>): List<RecordDto> {
        if (entities.isEmpty()) {
            return emptyList()
        }
        val petNames = loadPetNames(entities.stream().map(VetRecordEntity::petId).toList())
        return entities.stream()
            .map { r -> RecordDto.from(r, petNames.getOrDefault(r.petId, "Unknown pet")) }
            .toList()
    }

    /** Batch-load pet names to avoid N+1 queries. */
    private fun loadPetNames(petIds: List<Long>): Map<Long, String> = petRepository.findAllById(petIds.stream().distinct().toList()).stream()
        .collect(Collectors.toMap({ pet -> requireNotNull(pet.id) }, PetEntity::name) { a, b -> a })

    private fun toAppointmentDto(entity: VetAppointmentEntity): AppointmentDto {
        val petName = petRepository.findById(entity.petId)
            .map(PetEntity::name)
            .orElse("Unknown pet")
        return AppointmentDto.from(entity, petName)
    }

    private fun toAppointmentDto(entity: VetAppointmentEntity, petName: String): AppointmentDto =
        AppointmentDto.from(entity, petName)

    private fun toRecordDto(entity: VetRecordEntity): RecordDto {
        val petName = petRepository.findById(entity.petId)
            .map(PetEntity::name)
            .orElse("Unknown pet")
        return RecordDto.from(entity, petName)
    }

    private fun toRecordDto(entity: VetRecordEntity, petName: String): RecordDto = RecordDto.from(entity, petName)

    companion object {
        private fun blankToNull(value: String?): String? =
            if (value == null || value.isJavaBlank()) null else value.trim { it <= ' ' }
    }
}
