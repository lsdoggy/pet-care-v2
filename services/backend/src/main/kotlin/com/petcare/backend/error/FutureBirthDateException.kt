package com.petcare.backend.error

import java.time.LocalDate

class FutureBirthDateException(birthDate: LocalDate) : RuntimeException("Birth date cannot be in the future: $birthDate")
