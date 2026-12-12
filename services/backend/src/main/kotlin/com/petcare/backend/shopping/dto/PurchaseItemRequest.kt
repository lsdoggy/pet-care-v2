package com.petcare.backend.shopping.dto

import com.petcare.backend.food.StockUnit
import java.math.BigDecimal
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive

/** Omit the body to purchase without restocking. Otherwise send both quantity and unit. */
@JvmRecord
data class PurchaseItemRequest(
    @field:NotNull(message = "Restock quantity is required")
    @field:Positive(message = "addStockQuantity must be positive")
    @field:Max(value = 1000000, message = "addStockQuantity is too large")
    val addStockQuantity: BigDecimal?,
    @field:NotNull(message = "Restock unit is required")
    val addStockUnit: StockUnit?,
)
