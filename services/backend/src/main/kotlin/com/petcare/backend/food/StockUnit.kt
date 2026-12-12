package com.petcare.backend.food

import com.petcare.backend.error.InvalidStockException
import java.math.BigDecimal

/** Unit of a stock counter / requested quantity (shared by food_products and shopping_list_items). */
enum class StockUnit {
    PCS,
    KG,
    G;

    val base: StockUnit get() = if (this == KG) G else this

    /** Exact conversion only. Never truncate fractions of a gram or a piece. */
    fun toBase(value: BigDecimal): Int = wholeQuantity(if (this == KG) value.scaleByPowerOfTen(3) else value)
}

internal fun wholeQuantity(quantity: BigDecimal): Int {
    if (quantity.signum() < 0 || quantity > BigDecimal.valueOf(1_000_000) ||
        quantity.stripTrailingZeros().scale() > 0) {
        throw InvalidStockException("Expected 0 to 1000000 whole grams or pieces")
    }
    return quantity.intValueExact()
}
