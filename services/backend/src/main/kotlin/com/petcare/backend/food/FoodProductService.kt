package com.petcare.backend.food

import com.petcare.backend.error.AccessDeniedForResourceException
import com.petcare.backend.error.FoodProductNotFoundException
import com.petcare.backend.error.InvalidStockException
import com.petcare.backend.food.dto.CreateFoodProductRequest
import com.petcare.backend.food.dto.FoodProductDto
import com.petcare.backend.food.dto.UpdateFoodProductRequest
import com.petcare.backend.isJavaBlank
import com.petcare.backend.notification.NotificationService
import com.petcare.backend.shopping.ShoppingListService
import com.petcare.backend.user.UserEntity
import com.petcare.backend.user.UserRepository
import java.util.Optional
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * Sprint 5 business logic: food product catalog (stock tracking).
 * Layering: Controller -> Service -> Repository. Ownership checks follow the CareTaskService pattern.
 */
@Service
class FoodProductService(
    private val foodProductRepository: FoodProductRepository,
    private val userRepository: UserRepository,
    private val shoppingListService: ShoppingListService,
    private val notificationService: NotificationService,
) {
    @Transactional(readOnly = true)
    fun listMyProducts(email: String): List<FoodProductDto> {
        val user = resolveUser(email)
        return foodProductRepository.findByOwnerIdOrderByNameAsc(user.persistedId).stream()
            .map(FoodProductDto::from)
            .toList()
    }

    @Transactional(readOnly = true)
    fun getProduct(id: Long, email: String): FoodProductDto = FoodProductDto.from(loadOwnedProduct(id, email))

    @Transactional
    fun createProduct(request: CreateFoodProductRequest, email: String): FoodProductDto {
        val user = resolveUser(email)
        val unit = requireNotNull(request.unit)
        val product = FoodProductEntity(
            user.persistedId,
            requireNotNull(request.name).trim { it <= ' ' },
            requireNotNull(request.category),
            unit.base,
        )
        applyFields(
            product, request.brand,
            request.packageSizeGrams?.let(::wholeQuantity),
            request.dailyPortionGrams?.let(::wholeQuantity),
            request.stockQuantity?.let(unit::toBase), request.reorderThreshold?.let(unit::toBase), request.notes,
        )
        return FoodProductDto.from(foodProductRepository.save(product))
    }

    /**
     * PATCH semantics: null fields keep their current values.
     * If after the update the stock drops to/below the reorder threshold, the service
     * suggests adding the product to the shopping list (MVP: suggestion only — the response's
     * `lowStock` flag drives the UI prompt; no silent row creation here).
     */
    @Transactional
    fun updateProduct(id: Long, request: UpdateFoodProductRequest, email: String): FoodProductDto {
        val product = loadOwnedProduct(id, email)
        val wasLowStock = product.isLowStock()
        if (request.name != null && !request.name.isJavaBlank()) {
            product.name = request.name.trim { it <= ' ' }
        }
        if (request.brand != null) {
            product.brand = blankToNull(request.brand)
        }
        if (request.category != null) {
            product.category = request.category
        }
        if (request.unit == null &&
            (request.stockQuantity != null || request.reorderThreshold != null)) {
            throw InvalidStockException("Specify the unit for stock and threshold updates")
        }
        // Old KG rows require an explicit pair of confirmed gram values. Never scale twice.
        if (product.unit == StockUnit.KG && request.unit == StockUnit.G &&
            request.stockQuantity != null && request.reorderThreshold != null) {
            product.legacyStockQuantity = product.stockQuantity
            product.legacyReorderThreshold = product.reorderThreshold
            product.unit = StockUnit.G
        } else if (request.unit != null && request.unit != product.unit) {
            throw InvalidStockException("Stock unit does not match product")
        }
        if (request.packageSizeGrams != null && product.unit != StockUnit.PCS) {
            product.packageSizeGrams = wholeQuantity(request.packageSizeGrams)
        }
        if (request.dailyPortionGrams != null && product.unit != StockUnit.PCS) {
            product.dailyPortionGrams = wholeQuantity(request.dailyPortionGrams)
        }
        if (request.stockQuantity != null) {
            product.stockQuantity = wholeQuantity(request.stockQuantity)
        }
        if (request.reorderThreshold != null) {
            product.reorderThreshold = wholeQuantity(request.reorderThreshold)
        }
        if (request.notes != null) {
            product.notes = blankToNull(request.notes)
        }
        notifyIfStockBecameLow(product, wasLowStock)
        return FoodProductDto.from(product)
    }

    @Transactional
    fun deleteProduct(id: Long, email: String) {
        val product = loadOwnedProduct(id, email)
        // Unlink shopping items first (belt & braces alongside ON DELETE SET NULL),
        // so purchased history rows survive the product deletion.
        shoppingListService.unlinkProductReferences(requireNotNull(product.id))
        foodProductRepository.delete(product)
    }

    @Transactional(readOnly = true)
    fun findOwned(productId: Long, ownerId: Long): Optional<FoodProductEntity> =
        foodProductRepository.findByIdAndOwnerId(productId, ownerId)

    /** Case-insensitive exact-name lookup (simplified feeding-task linkage, approved in plan item 3). */
    @Transactional(readOnly = true)
    fun findByOwnerAndExactName(ownerId: Long, name: String): List<FoodProductEntity> =
        foodProductRepository.findByOwnerAndNameIgnoreCase(ownerId, name.trim { it <= ' ' })

    /** Adds delta to the stock counter, clamped at 0 (never negative — DB CHECK mirrors this). */
    @Transactional
    fun addStockQuantity(product: FoodProductEntity, delta: Int): Int {
        val wasLowStock = product.isLowStock()
        val next = Math.max(0, product.stockQuantity + delta)
        product.stockQuantity = next
        notifyIfStockBecameLow(product, wasLowStock)
        return next
    }

    private fun notifyIfStockBecameLow(product: FoodProductEntity, wasLowStock: Boolean) {
        if (wasLowStock || !product.isLowStock()) {
            return
        }
        userRepository.findById(product.ownerId)
            .filter(UserEntity::isLowStockNotificationEnabled)
            .ifPresent { owner ->
                val title = "Мало корма"
                val body = "Остаток «${product.name}» достиг порога закупки."
                val payload = mapOf(
                    "foodProductId" to requireNotNull(product.id),
                    "type" to "low_stock",
                    "productName" to product.name,
                )
                notificationService.push(owner, title, body, payload)
                notificationService.email(owner, title, body, payload)
            }
    }

    /**
     * Low-stock products that have NO open shopping item yet — drives the
     * "Add to Shopping List?" suggestions banner on web/mobile (MVP simplification:
     * we suggest instead of silently creating rows).
     */
    @Transactional(readOnly = true)
    fun listLowStockSuggestions(email: String): List<FoodProductDto> {
        val user = resolveUser(email)
        return foodProductRepository.findLowStockSuggestions(user.persistedId)
            .map(FoodProductDto::from)
    }

    fun loadOwnedProduct(id: Long, email: String): FoodProductEntity {
        val user = resolveUser(email)
        // findByIdAndOwnerId: one query, and no existence leak for other users' products.
        return foodProductRepository.findByIdAndOwnerId(id, user.persistedId)
            .orElseThrow { FoodProductNotFoundException(id) }
    }

    private fun resolveUser(email: String): UserEntity = userRepository.findByEmailIgnoreCase(email)
        .orElseThrow { AccessDeniedForResourceException("User not found") }

    companion object {
        private fun blankToNull(value: String?): String? =
            if (value == null || value.isJavaBlank()) null else value.trim { it <= ' ' }

        private fun applyFields(
            product: FoodProductEntity,
            brand: String?,
            packageSize: Int?,
            dailyPortion: Int?,
            stock: Int?,
            threshold: Int?,
            notes: String?,
        ) {
            product.brand = blankToNull(brand)
            product.packageSizeGrams = packageSize.takeUnless { product.unit == StockUnit.PCS }
            product.dailyPortionGrams = dailyPortion.takeUnless { product.unit == StockUnit.PCS }
            product.stockQuantity = if (stock != null) Math.max(0, stock) else 0
            product.reorderThreshold = if (threshold != null) Math.max(0, threshold) else 0
            product.notes = blankToNull(notes)
        }
    }
}
