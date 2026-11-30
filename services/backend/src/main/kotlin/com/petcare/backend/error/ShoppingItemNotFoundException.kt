package com.petcare.backend.error

class ShoppingItemNotFoundException(id: Long?) : RuntimeException("Shopping list item not found: $id")
