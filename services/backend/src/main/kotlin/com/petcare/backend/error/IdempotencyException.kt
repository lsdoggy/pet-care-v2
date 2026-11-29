package com.petcare.backend.error

import org.springframework.http.HttpStatus

class IdempotencyException(val status: HttpStatus, message: String) : RuntimeException(message)
