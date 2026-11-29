package com.petcare.backend.food

import com.petcare.backend.food.dto.CreateFoodProductRequest
import com.petcare.backend.food.dto.FoodProductDto
import com.petcare.backend.food.dto.UpdateFoodProductRequest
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
 * Sprint 5: Food Products (stock) CRUD.
 * Layering: Controller -> [FoodProductService] -> Repository; no business logic here.
 */
@RestController
@RequestMapping("/api/v1/food-products")
class FoodProductController(
    private val foodProductService: FoodProductService,
) {
    /** All products of the currently authenticated user, ordered by name. */
    @GetMapping
    fun list(authentication: Authentication): List<FoodProductDto> = foodProductService.listMyProducts(authentication.name)

    @GetMapping("/{id}")
    fun get(@PathVariable id: Long, authentication: Authentication): FoodProductDto =
        foodProductService.getProduct(id, authentication.name)

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun create(
        @Valid @RequestBody request: CreateFoodProductRequest,
        authentication: Authentication,
    ): FoodProductDto = foodProductService.createProduct(request, authentication.name)

    @PatchMapping("/{id}")
    fun update(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateFoodProductRequest,
        authentication: Authentication,
    ): FoodProductDto = foodProductService.updateProduct(id, request, authentication.name)

    /** Hard delete; shopping items that referenced the product are unlinked, not deleted. */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    fun delete(@PathVariable id: Long, authentication: Authentication) {
        foodProductService.deleteProduct(id, authentication.name)
    }
}
