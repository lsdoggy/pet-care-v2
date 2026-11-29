package com.petcare.backend.vet

/** Lifecycle of a veterinary appointment (stored as VARCHAR uppercase, like CareTaskStatus). */
enum class AppointmentStatus {
    SCHEDULED,
    COMPLETED,
    CANCELLED,
}
