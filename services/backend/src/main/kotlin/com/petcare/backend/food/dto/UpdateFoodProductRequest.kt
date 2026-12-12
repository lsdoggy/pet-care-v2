package com.petcare.backend.food.dto

import com.petcare.backend.food.FoodCategory
import com.petcare.backend.food.StockUnit
import java.math.BigDecimal
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.Size

/**
 * PATCH semantics: every field is optional; `null` means "keep current value".
 * ownerId is intentionally not updatable.
 */
@JvmRecord
data class UpdateFoodProductRequest(
    @field:Size(min = 1, max = 150, message = "Name must be between 1 and 150 characters")
    val name: String?,
    @field:Size(max = 150, message = "Brand must be at most 150 characters")
    val brand: String?,
    val category: FoodCategory?,
    @field:Min(value = 1, message = "Package size must be positive")
    @field:Max(value = 1000000, message = "Package size is too large")
    val packageSizeGrams: BigDecimal?,
    @field:Min(value = 0, message = "Daily portion cannot be negative")
    @field:Max(value = 100000, message = "Daily portion is too large")
    val dailyPortionGrams: BigDecimal?,
    @field:Min(value = 0, message = "Stock quantity cannot be negative")
    @field:Max(value = 1000000, message = "Stock quantity is too large")
    val stockQuantity: BigDecimal?,
    @field:Min(value = 0, message = "Reorder threshold cannot be negative")
    @field:Max(value = 1000000, message = "Reorder threshold is too large")
    val reorderThreshold: BigDecimal?,
    val unit: StockUnit?,
    @field:Size(max = 2000, message = "Notes must be at most 2000 characters")
    val notes: String?,
)
