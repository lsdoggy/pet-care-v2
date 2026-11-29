package com.petcare.backend.food

import java.util.Optional
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface FoodProductRepository : JpaRepository<FoodProductEntity, Long> {
    /** "My stock" page listing. */
    fun findByOwnerIdOrderByNameAsc(ownerId: Long): List<FoodProductEntity>

    fun findByIdAndOwnerId(id: Long, ownerId: Long): Optional<FoodProductEntity>

    /** Case-insensitive exact-name lookup used by the simplified feeding-task linkage. */
    @Query("select p from FoodProductEntity p where p.ownerId = :ownerId and lower(p.name) = lower(:name)")
    fun findByOwnerAndNameIgnoreCase(
        @Param("ownerId") ownerId: Long,
        @Param("name") name: String,
    ): List<FoodProductEntity>
}
