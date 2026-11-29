package com.petcare.backend.pet

import com.petcare.backend.error.AccessDeniedForResourceException
import com.petcare.backend.error.FutureBirthDateException
import com.petcare.backend.error.InvalidPetWeightException
import com.petcare.backend.error.PetNotFoundException
import com.petcare.backend.file.FileStorageService
import com.petcare.backend.isJavaBlank
import com.petcare.backend.pet.dto.CreatePetRequest
import com.petcare.backend.pet.dto.PetDto
import com.petcare.backend.pet.dto.UpdatePetRequest
import com.petcare.backend.user.UserEntity
import com.petcare.backend.user.UserRepository
import java.io.InputStream
import java.math.BigDecimal
import java.time.LocalDate
import org.springframework.core.io.Resource
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PetService(
    private val petRepository: PetRepository,
    private val userRepository: UserRepository,
    private val fileStorageService: FileStorageService,
) {
    @Transactional(readOnly = true)
    fun listMyPets(email: String): List<PetDto> {
        val user = resolveUser(email)
        return petRepository.findByOwnerIdAndDeletedFalseOrderByCreatedAtAsc(user.persistedId)
            .map(PetDto::from)
    }

    @Transactional(readOnly = true)
    fun getPet(id: Long, email: String): PetDto = PetDto.from(loadOwnedPet(id, email))

    @Transactional
    fun createPet(request: CreatePetRequest, email: String): PetDto {
        val user = resolveUser(email)
        validateBirthDate(request.birthDate)
        val pet = PetEntity(
            user.persistedId,
            requireNotNull(request.name).trim { it <= ' ' },
            requireNotNull(request.species),
            request.birthDate,
        )
        pet.sex = request.sex ?: PetSex.UNKNOWN
        pet.breed = normalizeBreed(request.breed)
        pet.weightKg = request.weightKg
        return PetDto.from(petRepository.save(pet))
    }

    @Transactional
    fun updatePet(id: Long, request: UpdatePetRequest, email: String): PetDto {
        val pet = loadOwnedPet(id, email)
        if (request.name != null && !request.name.isJavaBlank()) {
            pet.name = request.name.trim { it <= ' ' }
        }
        if (request.species != null) {
            pet.species = request.species
        }
        if (request.birthDate != null) {
            validateBirthDate(request.birthDate)
            pet.birthDate = request.birthDate
        }
        if (request.sex != null) {
            pet.sex = request.sex
        }

        // PATCH semantics: null = keep current value; empty string = clear breed.
        if (request.breed != null) {
            pet.breed = normalizeBreed(request.breed)
        }
        if (request.weightKg != null) {
            validateWeight(request.weightKg)
            pet.weightKg = request.weightKg
        }
        return PetDto.from(pet)
    }

    /** Soft delete: sets deleted = true. Row stays in DB for future audit features. */
    @Transactional
    fun deletePet(id: Long, email: String) {
        val pet = loadOwnedPet(id, email)
        pet.deleted = true
    }

    @Transactional
    fun attachPhoto(
        id: Long,
        data: InputStream,
        originalFilename: String?,
        size: Long,
        email: String,
    ): PetDto {
        val pet = loadOwnedPet(id, email)
        pet.photoUrl = fileStorageService.storePetPhoto(data, originalFilename, size)
        return PetDto.from(pet)
    }

    @Transactional(readOnly = true)
    fun loadPhoto(filename: String, email: String): Resource {
        val ownerId = resolveUser(email).persistedId
        val photoUrls = listOf("/files/uploads/pets/$filename", "/files/pets/$filename")
        if (!petRepository.existsByOwnerIdAndDeletedFalseAndPhotoUrlIn(ownerId, photoUrls)) {
            throw AccessDeniedForResourceException("Photo not found")
        }
        return fileStorageService.loadPetPhoto(filename)
    }

    private fun loadOwnedPet(id: Long, email: String): PetEntity {
        val user = resolveUser(email)
        val pet = petRepository.findByIdAndDeletedFalse(id)
            .orElseThrow { PetNotFoundException(id) }
        if (pet.ownerId != user.persistedId) {
            // Do not leak existence of other users' pets.
            throw AccessDeniedForResourceException("Pet not found: " + id)
        }
        return pet
    }

    private fun resolveUser(email: String): UserEntity = userRepository.findByEmailIgnoreCase(email)
        .orElseThrow { AccessDeniedForResourceException("User not found") }

    private fun validateBirthDate(birthDate: LocalDate?) {
        if (birthDate != null && birthDate.isAfter(LocalDate.now())) {
            throw FutureBirthDateException(birthDate)
        }
    }

    /** Design Sprint 3: trim breed; blank string becomes null (no empty strings in DB). */
    private fun normalizeBreed(breed: String?): String? {
        if (breed == null || breed.isJavaBlank()) {
            return null
        }
        val trimmed = breed.trim { it <= ' ' }
        if (trimmed.length > 80) {
            throw InvalidPetWeightException("Breed must be at most 80 characters")
        }
        return trimmed
    }

    /** Design Sprint 3: server-side guard mirroring bean validation (weight must be > 0, <= 200). */
    private fun validateWeight(weightKg: BigDecimal) {
        if (weightKg.signum() <= 0 || weightKg.compareTo(BigDecimal("200")) > 0) {
            throw InvalidPetWeightException("Weight must be greater than 0 and at most 200 kg")
        }
    }
}
