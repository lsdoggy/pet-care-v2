package com.petcare.backend.error

class AppointmentNotFoundException(id: Long?) : RuntimeException("Veterinary appointment not found: $id")
