package com.petcare.backend.error

class DeviceNotFoundException(id: Long) : RuntimeException("Device not found: $id")
