package com.petcare.backend.vet.dto

/** A single file attached to a veterinary record (stored inside attachments_jsonb). */
@JvmRecord
data class AttachmentDto(
    /** Protected relative URL, e.g. /api/v1/record-attachments/{filename} */
    val url: String,
    /** Original file name as uploaded by the client. */
    val name: String,
    /** Extension without dot: pdf | jpg | jpeg | png | webp */
    val type: String,
    /** Size in bytes. */
    val size: Long,
)
