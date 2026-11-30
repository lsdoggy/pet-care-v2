package com.petcare.backend.error

/**
 * Thrown when a purchase request is semantically invalid, e.g. asking to restock
 * a custom shopping item that is not linked to a catalog product. Mapped to 400.
 */
class InvalidPurchaseOperationException(message: String) : RuntimeException(message)
