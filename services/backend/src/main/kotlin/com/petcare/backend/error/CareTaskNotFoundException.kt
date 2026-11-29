package com.petcare.backend.error

class CareTaskNotFoundException(id: Long?) : RuntimeException("Care task not found: $id")
