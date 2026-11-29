package com.petcare.backend.vet.dto

import com.fasterxml.jackson.core.type.TypeReference
import com.fasterxml.jackson.databind.ObjectMapper
import com.petcare.backend.error.InvalidFileException
import com.petcare.backend.isJavaBlank
import com.petcare.backend.vet.VetRecordEntity
import java.time.Instant
import java.time.LocalDate

@JvmRecord
data class RecordDto(
    val id: Long,
    val appointmentId: Long?,
    val petId: Long,
    val petName: String,
    val visitDate: LocalDate,
    val diagnosisText: String?,
    val recommendationsText: String?,
    val prescriptionsText: String?,
    val attachments: List<AttachmentDto>,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        private val MAPPER: ObjectMapper = ObjectMapper()

        private val ATTACHMENT_LIST: TypeReference<List<AttachmentDto>> = object : TypeReference<List<AttachmentDto>>() {}

        @JvmStatic
        fun from(entity: VetRecordEntity, petName: String): RecordDto = RecordDto(
            requireNotNull(entity.id),
            entity.appointmentId,
            entity.petId,
            petName,
            entity.visitDate,
            entity.diagnosisText,
            entity.recommendationsText,
            entity.prescriptionsText,
            parseAttachments(entity.attachmentsJson),
            entity.createdAt,
            entity.updatedAt,
        )

        /** Parses the stored attachment metadata. Malformed JSON is reported as an invalid file. */
        @JvmStatic
        fun parseAttachments(json: String?): List<AttachmentDto> {
            if (json == null || json.isJavaBlank()) {
                return emptyList()
            }
            try {
                return MAPPER.readValue(json, ATTACHMENT_LIST)
            } catch (e: Exception) {
                throw InvalidFileException("Corrupted attachments payload on record: " + e.message)
            }
        }

        @JvmStatic
        fun writeAttachments(attachments: List<AttachmentDto>): String {
            try {
                return MAPPER.writeValueAsString(attachments)
            } catch (e: Exception) {
                throw InvalidFileException("Failed to serialize attachments: " + e.message)
            }
        }
    }
}
