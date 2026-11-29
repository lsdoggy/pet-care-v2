package com.petcare.backend.error

class PetNotFoundException(id: Long?) : RuntimeException("Pet not found: $id")
