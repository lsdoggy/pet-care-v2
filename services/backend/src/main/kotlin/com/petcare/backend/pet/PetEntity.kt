package com.petcare.backend.pet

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
import java.time.LocalDate

@Entity
@Table(name = "pets")
class PetEntity(
    ownerId: Long,
    name: String,
    species: PetSpecies,
    birthDate: LocalDate?,
) {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    @field:Column(name = "owner_id", nullable = false)
    var ownerId: Long = ownerId
        protected set

    @field:Column(nullable = false)
    var name: String = name

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 20)
    var species: PetSpecies = species

    @field:Column(name = "birth_date")
    var birthDate: LocalDate? = birthDate

    @field:Column(name = "photo_url")
    var photoUrl: String? = null

    /** Design Sprint 3: optional breed, max 80 chars (V10 migration). */
    @field:Column(length = 80)
    var breed: String? = null

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 7)
    var sex: PetSex = PetSex.UNKNOWN

    /** Design Sprint 3: optional weight in kilograms, must be > 0 when set (V10 migration). */
    @field:Column(name = "weight_kg", precision = 6, scale = 2)
    var weightKg: BigDecimal? = null

    @field:Column(nullable = false)
    var deleted: Boolean = false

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
