package com.petcare.backend.notification

/**
 * Delivery state of a notification row (V6 CHECK constraint keeps these four values).
 * pending -> sent | failed is set by the sender; read is set when the user opens the push.
 */
enum class ChannelStatus(
    private val value: String,
) {
    PENDING("pending"),
    SENT("sent"),
    FAILED("failed"),
    READ("read");

    fun getValue(): String = value

    companion object {
        @JvmStatic
        fun fromValue(raw: String): ChannelStatus {
            for (status in values()) {
                if (status.value.equals(raw, ignoreCase = true)) {
                    return status
                }
            }
            throw IllegalArgumentException("Unknown channel status: " + raw)
        }
    }
}
