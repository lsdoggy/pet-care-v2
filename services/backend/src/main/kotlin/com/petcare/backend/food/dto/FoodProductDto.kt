package com.petcare.backend.food.dto

import com.petcare.backend.food.FoodCategory
import com.petcare.backend.food.FoodProductEntity
import com.petcare.backend.food.StockUnit
import java.time.Instant

@JvmRecord
data class FoodProductDto(
    val id: Long,
    val name: String,
    val brand: String?,
    val category: FoodCategory,
    val packageSizeGrams: Int?,
    val dailyPortionGrams: Int?,
    val stockQuantity: Int,
    val reorderThreshold: Int,
    val unit: StockUnit,
    val notes: String?,
    /** True when stock_quantity <= reorder_threshold (drives the progress bar / suggestions). */
    val lowStock: Boolean,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        @JvmStatic
        fun from(entity: FoodProductEntity): FoodProductDto = FoodProductDto(
            requireNotNull(entity.id),
            entity.name,
            entity.brand,
            entity.category,
            entity.packageSizeGrams,
            entity.dailyPortionGrams,
            entity.stockQuantity,
            entity.reorderThreshold,
            entity.unit,
            entity.notes,
            entity.isLowStock(),
            entity.createdAt,
            entity.updatedAt,
        )
    }
}
