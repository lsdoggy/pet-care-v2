package com.petcare.backend.vet

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.PrePersist
import jakarta.persistence.PreUpdate
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.Instant

@Entity
@Table(name = "veterinary_appointments")
class VetAppointmentEntity(
    petId: Long,
    ownerId: Long,
    clinicName: String,
    scheduledAt: Instant,
) {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @field:Column(name = "pet_id", nullable = false)
    var petId: Long = petId
        protected set

    /** Denormalized for ownership checks and per-user listings (same pattern as care_tasks). */
    @field:Column(name = "owner_id", nullable = false)
    var ownerId: Long = ownerId
        protected set

    @field:Column(name = "clinic_name", nullable = false)
    var clinicName: String = clinicName

    @field:Column(name = "doctor_name")
    var doctorName: String? = null

    /** Scheduled moment stored in UTC (Instant is timezone-agnostic). */
    @field:Column(name = "scheduled_at", nullable = false)
    var scheduledAt: Instant = scheduledAt

    @field:Column(name = "duration_minutes", nullable = false)
    var durationMinutes: Int = 30

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 20)
    var status: AppointmentStatus = AppointmentStatus.SCHEDULED

    @field:Column(length = 255)
    var address: String? = null

    @field:Column(columnDefinition = "numeric(10,2)")
    var cost: BigDecimal? = null

    /** ISO-4217 code, e.g. USD. Stored as CHAR(3); columnDefinition keeps Hibernate schema-validation in sync with the migration. */
    @field:Column(columnDefinition = "char(3)")
    var currency: String? = null

    @field:Column(columnDefinition = "text")
    var notes: String? = null

    @field:Column(length = 2000)
    var reason: String? = null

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
