package com.petcare.backend.notification

/** Delivery channel of a notification (stored lowercase in the DB, see V6 migration). */
enum class NotificationType(
    private val value: String,
) {
    PUSH("push"),
    EMAIL("email");

    fun getValue(): String = value

    companion object {
        @JvmStatic
        fun fromValue(raw: String): NotificationType {
            for (type in values()) {
                if (type.value.equals(raw, ignoreCase = true)) {
                    return type
                }
            }
            throw IllegalArgumentException("Unknown notification type: " + raw)
        }
    }
}
