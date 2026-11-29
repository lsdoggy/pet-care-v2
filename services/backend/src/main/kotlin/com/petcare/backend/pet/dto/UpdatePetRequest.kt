package com.petcare.backend.pet.dto

import com.petcare.backend.pet.PetSex
import com.petcare.backend.pet.PetSpecies
import jakarta.validation.constraints.DecimalMax
import jakarta.validation.constraints.DecimalMin
import jakarta.validation.constraints.Size
import java.math.BigDecimal
import java.time.LocalDate

/**
 * PATCH semantics: every field is optional; `null` means "keep current value".
 * In this sprint birthDate can only be set or replaced, never unset.
 */
@JvmRecord
data class UpdatePetRequest(
    @field:Size(min = 1, max = 100, message = "Name must be between 1 and 100 characters")
    val name: String?,
    val species: PetSpecies?,
    val sex: PetSex?,
    val birthDate: LocalDate?,
    /** Design Sprint 3: optional breed (PATCH semantics: null = keep). */
    @field:Size(max = 80, message = "Breed must be at most 80 characters")
    val breed: String?,
    /** Design Sprint 3: optional weight in kg (PATCH semantics: null = keep). */
    @field:DecimalMin(value = "0.0", inclusive = false, message = "Weight must be greater than 0")
    @field:DecimalMax(value = "200.0", message = "Weight must be at most 200 kg")
    val weightKg: BigDecimal?,
)
