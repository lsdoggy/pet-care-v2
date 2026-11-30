package com.petcare.backend.vet

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.time.Instant
import java.time.LocalDate

@Entity
@Table(name = "veterinary_records")
class VetRecordEntity(
    appointmentId: Long?,
    petId: Long,
    ownerId: Long,
    visitDate: LocalDate,
) {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    /** Optional link to a veterinary appointment (nullable FK). */
    @field:Column(name = "appointment_id")
    var appointmentId: Long? = appointmentId

    @field:Column(name = "pet_id", nullable = false)
    var petId: Long = petId
        protected set

    /** Denormalized for ownership checks and per-user listings (same pattern as care_tasks). */
    @field:Column(name = "owner_id", nullable = false)
    var ownerId: Long = ownerId
        protected set

    @field:Column(name = "visit_date", nullable = false)
    var visitDate: LocalDate = visitDate

    @field:Column(name = "diagnosis_text", columnDefinition = "text")
    var diagnosisText: String? = null

    @field:Column(name = "recommendations_text", columnDefinition = "text")
    var recommendationsText: String? = null

    @field:Column(name = "prescriptions_text", columnDefinition = "text")
    var prescriptionsText: String? = null

    /**
     * Attachments payload: [{"url":"/files/records/x.pdf","name":"x.pdf","type":"pdf","size":123}].
     * Mapped as a plain String (serialization handled in RecordDto via Jackson) — no extra dependency.
     * The DB column is TEXT (see V4 migration): portable between PostgreSQL 17 and H2 (MODE=PostgreSQL),
     * and keeps Hibernate schema-validation happy (SqlTypes.JSON would expect a native json type).
     */
    @field:Column(name = "attachments_jsonb", nullable = false, columnDefinition = "text")
    var attachmentsJson: String = "[]"

    @field:Column(name = "created_at", nullable = false, updatable = false)
    lateinit var createdAt: Instant
        protected set

    @field:Column(name = "updated_at", nullable = false)
    lateinit var updatedAt: Instant
        protected set

    @PrePersist
    fun onCreate() {
        val now = Instant.now()
        if (!::createdAt.isInitialized) {
            createdAt = now
        }
        updatedAt = now
    }

    @PreUpdate
    fun onUpdate() {
        updatedAt = Instant.now()
    }
}
