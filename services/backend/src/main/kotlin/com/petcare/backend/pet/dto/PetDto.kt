package com.petcare.backend.pet.dto

import com.petcare.backend.pet.PetEntity
import com.petcare.backend.pet.PetSex
import com.petcare.backend.pet.PetSpecies
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

@JvmRecord
data class PetDto(
    val id: Long,
    val ownerId: Long,
    val name: String,
    val species: PetSpecies,
    val sex: PetSex,
    val birthDate: LocalDate?,
    val photoUrl: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
    /** Design Sprint 3: optional breed (nullable, backward compatible). */
    val breed: String?,
    /** Design Sprint 3: optional weight in kg (> 0 when set, nullable). */
    val weightKg: BigDecimal?,
) {
    companion object {
        @JvmStatic
        fun from(entity: PetEntity): PetDto = PetDto(
            requireNotNull(entity.id),
            entity.ownerId,
            entity.name,
            entity.species,
            entity.sex,
            entity.birthDate,
            entity.photoUrl,
            entity.createdAt,
            entity.updatedAt,
            entity.breed,
            entity.weightKg,
        )
    }
}
