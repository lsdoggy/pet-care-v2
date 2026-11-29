package com.petcare.backend.pet

import com.petcare.backend.error.InvalidFileException
import com.petcare.backend.pet.dto.CreatePetRequest
import com.petcare.backend.pet.dto.PetDto
import com.petcare.backend.pet.dto.UpdatePetRequest
import jakarta.validation.Valid
import java.io.IOException
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile

@RestController
@RequestMapping("/api/v1/pets")
class PetController(
    private val petService: PetService,
) {
    /** Returns pets of the currently authenticated user only. */
    @GetMapping
    fun list(authentication: Authentication): List<PetDto> = petService.listMyPets(authentication.name)

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long, authentication: Authentication): PetDto = petService.getPet(id, authentication.name)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(@Valid @RequestBody request: CreatePetRequest, authentication: Authentication): PetDto =
        petService.createPet(request, authentication.name)

    @PatchMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdatePetRequest,
        authentication: Authentication,
    ): PetDto = petService.updatePet(id, request, authentication.name)

    /** Soft delete — row remains in DB with deleted = true. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: Long, authentication: Authentication) {
        petService.deletePet(id, authentication.name)
    }

    @PostMapping("/{id}/photo")
    fun uploadPhoto(
        @PathVariable id: Long,
        @RequestParam("file") file: MultipartFile,
        authentication: Authentication,
    ): PetDto {
        if (file.isEmpty) {
            throw InvalidFileException("Uploaded file is empty")
        }
        try {
            file.inputStream.use { `in` ->
                return petService.attachPhoto(id, `in`, file.originalFilename, file.size, authentication.name)
            }
        } catch (e: IOException) {
            throw InvalidFileException("Failed to read uploaded file: " + e.message)
        }
    }
}
