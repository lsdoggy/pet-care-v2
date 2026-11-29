package com.petcare.backend.vet

import org.springframework.data.jpa.repository.JpaRepository

interface VetAppointmentRepository : JpaRepository<VetAppointmentEntity, Long> {
    /** "My appointments" — soonest first. */
    fun findByOwnerIdOrderByScheduledAtAsc(ownerId: Long): List<VetAppointmentEntity>

    /** Per-pet chronology for the history endpoint. */
    fun findByPetIdOrderByScheduledAtDesc(petId: Long): List<VetAppointmentEntity>
}
