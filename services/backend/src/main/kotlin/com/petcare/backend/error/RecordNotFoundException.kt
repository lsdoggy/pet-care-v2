package com.petcare.backend.error

class RecordNotFoundException(id: Long?) : RuntimeException("Veterinary record not found: $id")
