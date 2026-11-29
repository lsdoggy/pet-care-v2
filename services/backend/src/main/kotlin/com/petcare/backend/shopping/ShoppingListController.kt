package com.petcare.backend.shopping

import com.petcare.backend.food.FoodProductService
import com.petcare.backend.food.dto.FoodProductDto
import com.petcare.backend.shopping.dto.CreateShoppingItemRequest
import com.petcare.backend.shopping.dto.PurchaseItemRequest
import com.petcare.backend.shopping.dto.ShoppingItemDto
import com.petcare.backend.shopping.dto.UpdateShoppingItemRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.security.core.Authentication
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

/**
 * Sprint 5: Shopping list CRUD + purchase endpoint + low-stock suggestions.
 * Layering: Controller -> [ShoppingListService] -> Repository; no business logic here.
 */
@RestController
@RequestMapping("/api/v1/shopping-list")
class ShoppingListController(
    private val shoppingListService: ShoppingListService,
    private val foodProductService: FoodProductService,
) {
    /** Checklist of the current user: open items first, then purchased. */
    @GetMapping("/items")
    fun list(authentication: Authentication): List<ShoppingItemDto> = shoppingListService.listMyItems(authentication.name)

    @GetMapping("/items/{id}")
    fun get(@PathVariable id: Long, authentication: Authentication): ShoppingItemDto =
        shoppingListService.getItem(id, authentication.name)

    /** Creates a linked item ("Add to Shopping List" button) or a custom quick-add item. */
    @PostMapping("/items")
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @Valid @RequestBody request: CreateShoppingItemRequest,
        authentication: Authentication,
    ): ShoppingItemDto = shoppingListService.createItem(request, authentication.name)

    @PatchMapping("/items/{id}")
    fun update(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateShoppingItemRequest,
        authentication: Authentication,
    ): ShoppingItemDto = shoppingListService.updateItem(id, request, authentication.name)

    @DeleteMapping("/items/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: Long, authentication: Authentication) {
        shoppingListService.deleteItem(id, authentication.name)
    }

    /**
     * Marks an item purchased. Optional body { addStockQuantity } restocks the linked
     * product atomically (single @Transactional service call across both tables).
     */
    @PostMapping("/items/{id}/purchase")
    fun purchase(
        @PathVariable id: Long,
        @Valid @RequestBody(required = false) request: PurchaseItemRequest?,
        authentication: Authentication,
    ): ShoppingItemDto = shoppingListService.purchaseItem(id, request, authentication.name)

    /** Low-stock products without an open list entry — UI suggestion banner. */
    @GetMapping("/suggestions")
    fun suggestions(authentication: Authentication): List<FoodProductDto> =
        foodProductService.listLowStockSuggestions(authentication.name)
}
