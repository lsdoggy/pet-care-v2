package com.petcare.backend.error

class EmailAlreadyRegisteredException(email: String) : RuntimeException("Email already registered: $email")
