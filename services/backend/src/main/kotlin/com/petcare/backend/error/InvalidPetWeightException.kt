package com.petcare.backend.error

/** Design Sprint 3: raised when pet weight/breed fails service-level validation. */
class InvalidPetWeightException(message: String) : RuntimeException(message)
