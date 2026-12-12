package com.petcare.backend.food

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
@Table(name = "food_products")
class FoodProductEntity(
    ownerId: Long,
    name: String,
    category: FoodCategory,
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

    @field:Column(nullable = false)
    var name: String = name

    @field:Column
    var brand: String? = null

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 20)
    var category: FoodCategory = category

    @field:Column(name = "package_size_grams")
    var packageSizeGrams: Int? = null

    @field:Column(name = "daily_portion_grams")
    var dailyPortionGrams: Int? = null

    @field:Column(name = "stock_quantity", nullable = false)
    var stockQuantity: Int = 0

    @field:Column(name = "reorder_threshold", nullable = false)
    var reorderThreshold: Int = 0

    @field:Enumerated(EnumType.STRING)
    @field:Column(nullable = false, length = 10)
    var unit: StockUnit = unit

    @field:Column(name = "legacy_stock_quantity")
    var legacyStockQuantity: Int? = null

    @field:Column(name = "legacy_reorder_threshold")
    var legacyReorderThreshold: Int? = null

    @field:Column(columnDefinition = "text")
    var notes: String? = null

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

    /** True when the remaining stock is at or below the reorder threshold. */
    fun isLowStock(): Boolean = stockQuantity <= reorderThreshold
}
