package com.petcare.backend.shopping

import com.petcare.backend.food.StockUnit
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
import java.time.Instant

@Entity
@Table(name = "shopping_list_items")
class ShoppingListItemEntity(
    ownerId: Long,
    customName: String,
    quantity: Int,
    unit: StockUnit,
) {
    @field:Id
    @field:GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null
        protected set

    /** Denormalized for ownership checks and per-user listings (same pattern as care_tasks). */
    @field:Column(name = "owner_id", nullable = false)
    var ownerId: Long = ownerId
        protected set

    /** Optional link to a catalog product; custom one-off items keep it null. */
    @field:Column(name = "product_id")
    var productId: Long? = null

    /** Display name: copied from the linked product or typed manually for custom items. */
    @field:Column(name = "custom_name", nullable = false)
    var customName: String = customName

    @field:Column(nullable = false)
    var quantity: Int = quantity

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 10)
    var unit: StockUnit = unit

    @field:Column(name = "is_purchased", nullable = false)
    var purchased: Boolean = false
        set(purchased) {
            field = purchased
            // Keep the DB CHECK consistent: purchased_at exists iff is_purchased is true.
            purchasedAt = if (purchased) purchasedAt ?: Instant.now() else null
        }

    @field:Column(name = "purchased_at")
    var purchasedAt: Instant? = null
        protected set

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
