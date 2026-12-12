package com.petcare.backend.shopping

import com.petcare.backend.error.AccessDeniedForResourceException
import com.petcare.backend.error.FoodProductNotFoundException
import com.petcare.backend.error.InvalidPurchaseOperationException
import com.petcare.backend.error.ShoppingItemNotFoundException
import com.petcare.backend.food.FoodProductEntity
import com.petcare.backend.food.FoodProductRepository
import com.petcare.backend.food.StockUnit
import com.petcare.backend.food.wholeQuantity
import com.petcare.backend.isJavaBlank
import com.petcare.backend.shopping.dto.CreateShoppingItemRequest
import com.petcare.backend.shopping.dto.PurchaseItemRequest
import com.petcare.backend.shopping.dto.ShoppingItemDto
import com.petcare.backend.shopping.dto.UpdateShoppingItemRequest
import com.petcare.backend.user.UserEntity
import com.petcare.backend.user.UserRepository
import java.util.Optional
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * Sprint 5 business logic: shopping list checklist and the purchase transaction
 * (item + product stock updated atomically via `@Transactional`).
 */
@Service
class ShoppingListService(
    private val shoppingListRepository: ShoppingListRepository,
    private val foodProductRepository: FoodProductRepository,
    private val userRepository: UserRepository,
) {
    @Transactional(readOnly = true)
    fun listMyItems(email: String): List<ShoppingItemDto> {
        val user = resolveUser(email)
        return shoppingListRepository.findByOwnerIdOrderByPurchasedAscCreatedAtAsc(user.persistedId)
            .map(ShoppingItemDto::from)
    }

    @Transactional(readOnly = true)
    fun getItem(id: Long, email: String): ShoppingItemDto = ShoppingItemDto.from(loadOwnedItem(id, email))

    /**
     * Creates a list entry in one of two modes (see [CreateShoppingItemRequest]):
     * linked to a catalog product (dedup guard: an OPEN item for the same product is not created twice —
     * the existing one is returned), or a free-form custom item.
     */
    @Transactional
    fun createItem(request: CreateShoppingItemRequest, email: String): ShoppingItemDto {
        val user = resolveUser(email)

        if (request.isLinkedMode()) {
            val product = foodProductRepository
                .findByIdAndOwnerId(requireNotNull(request.productId), user.persistedId)
                .orElseThrow { FoodProductNotFoundException(request.productId) }
            val openDuplicate = findOpenItemForProduct(user.persistedId, requireNotNull(product.id))
            if (openDuplicate.isPresent()) {
                // Idempotent "Add to Shopping List": return the already-open item.
                return ShoppingItemDto.from(openDuplicate.get())
            }
            val quantity = request.quantity ?: 1
            val unit = request.unit ?: product.unit
            val item = ShoppingListItemEntity(
                user.persistedId,
                product.name.trim { it <= ' ' },
                quantity,
                unit,
            )
            item.productId = product.id
            return ShoppingItemDto.from(shoppingListRepository.save(item))
        }

        if (request.customName == null || request.customName.isJavaBlank()) {
            throw InvalidPurchaseOperationException("Either productId or customName is required")
        }
        val quantity = request.quantity ?: 1
        val unit = request.unit ?: StockUnit.PCS
        val item = ShoppingListItemEntity(
            user.persistedId,
            request.customName.trim { it <= ' ' },
            quantity,
            unit,
        )
        return ShoppingItemDto.from(shoppingListRepository.save(item))
    }

    /** PATCH semantics: null fields keep their current values. Purchase state changes only via /purchase. */
    @Transactional
    fun updateItem(id: Long, request: UpdateShoppingItemRequest, email: String): ShoppingItemDto {
        val item = loadOwnedItem(id, email)
        if (request.customName != null && !request.customName.isJavaBlank()) {
            item.customName = request.customName.trim { it <= ' ' }
        }
        if (request.quantity != null) {
            item.quantity = request.quantity
        }
        if (request.unit != null) {
            item.unit = request.unit
        }
        return ShoppingItemDto.from(item)
    }

    @Transactional
    fun deleteItem(id: Long, email: String) {
        loadOwnedItem(id, email)
        shoppingListRepository.deleteById(id)
    }

    /**
     * Marks an item purchased. Transactional across BOTH tables:
     * 1. shopping_list_items → is_purchased = true, purchased_at = now();
     * 2. optionally food_products.stock_quantity += addStockQuantity (linked products only).
     * Idempotent: re-purchasing keeps the original purchased_at and does not restock again.
     * Restocking a custom (unlinked) item is rejected with 400 (approved plan decision #2).
     */
    @Transactional
    fun purchaseItem(id: Long, request: PurchaseItemRequest?, email: String): ShoppingItemDto {
        val user = resolveUser(email)
        val item = shoppingListRepository.findByIdAndOwnerId(id, user.persistedId)
            .orElseThrow { ShoppingItemNotFoundException(id) }
        val addStock = request?.addStockQuantity

        if (addStock != null && item.productId == null) {
            throw InvalidPurchaseOperationException(
                "addStockQuantity can only be applied to items linked to a food product",
            )
        }

        // Load the product BEFORE flipping the flag so that any failure rolls back both rows.
        val product = item.productId?.let { productId ->
            foodProductRepository.findByIdAndOwnerId(productId, user.persistedId)
                .orElseThrow { FoodProductNotFoundException(productId) }
        }

        if (!item.purchased) {
            item.purchased = true

            if (addStock != null && product != null) {
                // Same transaction as the item update above — both rows commit or roll back together.
                val unit = requireNotNull(request.addStockUnit)
                if (unit.base != product.unit.base || (product.unit == StockUnit.KG && unit != StockUnit.KG)) {
                    throw InvalidPurchaseOperationException("Incompatible restock unit")
                }
                // Unconfirmed legacy KG counters still use whole kilograms.
                val delta = if (product.unit == StockUnit.KG) wholeQuantity(addStock) else unit.toBase(addStock)
                if (product.stockQuantity > 1_000_000 - delta) {
                    throw InvalidPurchaseOperationException("Stock limit exceeded")
                }
                product.stockQuantity += delta
            }
        }
        return ShoppingItemDto.from(item)
    }

    /** Duplicate guard used by createItem and the feeding-task linkage in CareTaskService. */
    @Transactional(readOnly = true)
    fun findOpenItemForProduct(ownerId: Long, productId: Long): Optional<ShoppingListItemEntity> =
        shoppingListRepository.findByOwnerIdAndProductIdAndPurchasedFalse(ownerId, productId)
        .stream().findFirst()

    /** Case-insensitive lookup of open items by display name (feeding-task linkage). */
    @Transactional(readOnly = true)
    fun findOpenItemsByName(ownerId: Long, name: String): List<ShoppingListItemEntity> =
        shoppingListRepository.findOpenByNameIgnoreCase(ownerId, name.trim { it <= ' ' })

    /** Adds an open item linked to the given product (used by auto-linkage; no dedup here — caller guards). */
    @Transactional
    fun addOpenItemForProduct(product: FoodProductEntity, quantity: Int): ShoppingItemDto {
        val item = ShoppingListItemEntity(
            product.ownerId,
            product.name.trim { it <= ' ' },
            quantity,
            product.unit,
        )
        item.productId = product.id
        return ShoppingItemDto.from(shoppingListRepository.save(item))
    }

    /**
     * Clears product_id on ALL items referencing a product that is being deleted
     * (open + purchased history rows). Called before the product row is removed.
     */
    @Transactional
    fun unlinkProductReferences(productId: Long) {
        shoppingListRepository.findByProductId(productId)
            .forEach { item -> item.productId = null }
    }

    private fun loadOwnedItem(id: Long, email: String): ShoppingListItemEntity {
        val user = resolveUser(email)
        return shoppingListRepository.findByIdAndOwnerId(id, user.persistedId)
            .orElseThrow { ShoppingItemNotFoundException(id) }
    }

    private fun resolveUser(email: String): UserEntity = userRepository.findByEmailIgnoreCase(email)
        .orElseThrow { AccessDeniedForResourceException("User not found") }
}
