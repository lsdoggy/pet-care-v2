package com.petcare.backend.error

class NotificationNotFoundException(id: Long?) : RuntimeException("Notification not found: $id")
