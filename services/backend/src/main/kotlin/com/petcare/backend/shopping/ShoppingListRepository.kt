package com.petcare.backend.shopping

import java.util.Optional
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface ShoppingListRepository : JpaRepository<ShoppingListItemEntity, Long> {
    /** Checklist page listing: open items first (is_purchased ASC), oldest added first. */
    fun findByOwnerIdOrderByPurchasedAscCreatedAtAsc(ownerId: Long): List<ShoppingListItemEntity>

    fun findByIdAndOwnerId(id: Long, ownerId: Long): Optional<ShoppingListItemEntity>

    /** Duplicate guard: an OPEN item for the same product must not be created twice. */
    fun findByOwnerIdAndProductIdAndPurchasedFalse(ownerId: Long, productId: Long): List<ShoppingListItemEntity>

    /** All items (open + purchased) referencing a product — used when the product is deleted. */
    fun findByProductId(productId: Long): List<ShoppingListItemEntity>

    /** Case-insensitive exact-name lookup of open items (feeding-task linkage). */
    @Query("select i from ShoppingListItemEntity i where i.ownerId = :ownerId "
                + "and lower(i.customName) = lower(:name) and i.purchased = false")
    fun findOpenByNameIgnoreCase(
        @Param("ownerId") ownerId: Long,
        @Param("name") name: String,
    ): List<ShoppingListItemEntity>
}
