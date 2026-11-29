package com.petcare.backend.vet

import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query

interface VetRecordRepository : JpaRepository<VetRecordEntity, Long> {
    @Query("""
                select r.attachmentsJson from VetRecordEntity r
                where r.ownerId = :ownerId and r.attachmentsJson like concat('%', :filename, '%')
                """)
    fun findAttachmentCandidates(ownerId: Long, filename: String): List<String>

    /** "My records" — newest visit first. */
    fun findByOwnerIdOrderByVisitDateDesc(ownerId: Long): List<VetRecordEntity>

    /** Per-pet chronology for the history endpoint. */
    fun findByPetIdOrderByVisitDateDesc(petId: Long): List<VetRecordEntity>

    /** Records linked to an appointment (used when the appointment is deleted). */
    fun findByAppointmentId(appointmentId: Long): List<VetRecordEntity>
}
