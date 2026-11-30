package com.petcare.backend.shopping.dto

import com.petcare.backend.food.StockUnit
import com.petcare.backend.shopping.ShoppingListItemEntity
import java.time.Instant

@JvmRecord
data class ShoppingItemDto(
    val id: Long,
    /** Null for custom one-off items. */
    val productId: Long?,
    val customName: String,
    val quantity: Int,
    val unit: StockUnit,
    val isPurchased: Boolean,
    /** UTC instant, set when the item was marked purchased; null while open. */
    val purchasedAt: Instant?,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        @JvmStatic
        fun from(entity: ShoppingListItemEntity): ShoppingItemDto = ShoppingItemDto(
            requireNotNull(entity.id),
            entity.productId,
            entity.customName,
            entity.quantity,
            entity.unit,
            entity.purchased,
            entity.purchasedAt,
            entity.createdAt,
            entity.updatedAt,
        )
    }
}
