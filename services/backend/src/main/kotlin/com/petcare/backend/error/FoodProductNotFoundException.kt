package com.petcare.backend.error

class FoodProductNotFoundException(id: Long?) : RuntimeException("Food product not found: $id")
