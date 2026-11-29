package com.petcare.backend.notification

/**
 * Sprint 6: transport abstraction for push delivery.
 * Implementations: [ExpoPushSender] (primary, via Expo Push Service -> FCM/APNs)
 * and [FcmPushSender] (fallback for raw FCM tokens, firebase-admin HTTP v1).
 */
interface PushSender {
    /** True when this sender can handle the given device token. */
    fun supports(token: String?): Boolean

    /**
     * Sends a push to all supplied tokens. Returns the tokens that were NOT delivered
     * (exception-free API so the scheduler can mark notifications failed and retry later).
     */
    fun send(tokens: List<String>, title: String, body: String, payloadJson: String?): List<String>
}
