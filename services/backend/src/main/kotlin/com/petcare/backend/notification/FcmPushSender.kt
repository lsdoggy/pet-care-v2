package com.petcare.backend.notification

import java.util.ArrayList
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.stereotype.Component

/**
 * Sprint 6: optional fallback transport for RAW FCM registration tokens (native builds).
 *
 * Per the approved plan the primary push path is [ExpoPushSender] (Expo Push Service
 * forwards to FCM/APNs), so the backend does not require Firebase credentials.
 * This bean only activates when `app.notifications.fcm.enabled=true`; without it the
 * application runs with zero Firebase credentials, which keeps dev/test environments clean.
 * A full firebase-admin HTTP v1 client can be dropped in here later without touching
 * [NotificationService] (the [PushSender] contract stays stable).
 */
@Component
@ConditionalOnProperty(name = ["app.notifications.fcm.enabled"], havingValue = "true")
class FcmPushSender : PushSender {
    init {
        log.warn("FcmPushSender enabled (app.notifications.fcm.enabled=true) but this MVP build "
                        + "ships no firebase-admin client; raw FCM tokens will be reported as failed. "
                        + "Use Expo push tokens or disable this flag.")
    }

    override fun supports(token: String?): Boolean =
        token != null && !token.startsWith("ExponentPushToken[") && !token.startsWith("ExpoPushToken[")

    override fun send(tokens: List<String>, title: String, body: String, payloadJson: String?): List<String> =
        ArrayList(tokens)

    companion object {
        private val log: Logger = LoggerFactory.getLogger(FcmPushSender::class.java)
    }
}
