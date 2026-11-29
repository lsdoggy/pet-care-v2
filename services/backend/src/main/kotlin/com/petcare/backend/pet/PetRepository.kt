package com.petcare.backend.pet

import java.util.Optional
import org.springframework.data.jpa.repository.JpaRepository

interface PetRepository : JpaRepository<PetEntity, Long> {
    fun findByOwnerIdAndDeletedFalseOrderByCreatedAtAsc(ownerId: Long): List<PetEntity>

    fun findByIdAndDeletedFalse(id: Long): Optional<PetEntity>

    fun existsByOwnerIdAndDeletedFalseAndPhotoUrlIn(ownerId: Long, photoUrls: List<String>): Boolean
}
