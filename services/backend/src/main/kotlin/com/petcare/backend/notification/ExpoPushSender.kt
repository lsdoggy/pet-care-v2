package com.petcare.backend.notification

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import com.petcare.backend.isJavaBlank
import java.net.http.HttpClient
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty
import org.springframework.http.MediaType
import org.springframework.http.client.JdkClientHttpRequestFactory
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient

/** Sends through Expo Push Service, which forwards notifications via FCM v1 or APNs. */
@Component
@ConditionalOnProperty(name = ["app.notifications.expo.enabled"], havingValue = "true", matchIfMissing = true)
class ExpoPushSender(
    private val sendUrl: String,
    private val receiptsUrl: String,
    private val jdbc: JdbcTemplate,
    private val http: RestClient,
) : PushSender {
    @Autowired
    constructor(
        @Value("\${app.notifications.expo.url:https://exp.host/--/api/v2/push/send}") sendUrl: String,
        @Value("\${app.notifications.expo.receipts-url:https://exp.host/--/api/v2/push/getReceipts}") receiptsUrl: String,
        @Value("\${app.notifications.expo.access-token:}") accessToken: String,
        jdbc: JdbcTemplate,
    ) : this(sendUrl, receiptsUrl, jdbc, client(accessToken))

    private val mapper = ObjectMapper()

    override fun supports(token: String?): Boolean =
        token != null && (token.startsWith("ExponentPushToken[") || token.startsWith("ExpoPushToken["))

    override fun send(tokens: List<String>, title: String, body: String, payloadJson: String?): List<String> {
        val failed = mutableListOf<String>()
        for (start in 0 until tokens.size step SEND_BATCH_SIZE) {
            val batch = tokens.subList(start, Math.min(start + SEND_BATCH_SIZE, tokens.size))
            try {
                failed.addAll(sendBatch(batch, payloadJson))
            } catch (e: Exception) {
                log.warn("Expo push send failed for {} device(s): {}", batch.size, e.javaClass.simpleName)
                failed.addAll(batch)
            }
        }
        return failed
    }

    @Throws(Exception::class)
    private fun sendBatch(tokens: List<String>, payloadJson: String?): List<String> {
        val data = pushData(payloadJson)
        val messages = tokens.map { token ->
            mapOf(
                "to" to token,
                "title" to "Pet Care",
                "body" to "Откройте приложение, чтобы посмотреть напоминание.",
                "channelId" to "reminders",
                "data" to data,
            )
        }
        val sentAt = Instant.now().atOffset(ZoneOffset.UTC)
        val tickets = post(sendUrl, messages)
        val failed = mutableListOf<String>()
        for (i in 0 until tokens.size) {
            val ticket = tickets.path(i)
            val token = tokens.get(i)
            if ("ok" == ticket.path("status").asText() && ticket.hasNonNull("id")) {
                jdbc.update("INSERT INTO expo_push_receipts (id, token, sent_at) VALUES (?, ?, ?)", ticket.path("id").asText(), token, sentAt)
            } else {
                handleError(ticket, token, sentAt)
                failed.add(token)
            }
        }
        return failed
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 60_000)
    fun checkReceipts() {
        val now = OffsetDateTime.now(ZoneOffset.UTC)
        jdbc.update("DELETE FROM expo_push_receipts WHERE sent_at <= ?", now.minusHours(24))
        val receipts = jdbc.query("""
                        SELECT id, token, sent_at FROM expo_push_receipts
                        WHERE sent_at <= ? ORDER BY sent_at FETCH FIRST ? ROWS ONLY
                        """, { row, _ -> Receipt(row.getString("id"), row.getString("token"), row.getObject("sent_at", OffsetDateTime::class.java)) }, now.minusMinutes(15), RECEIPT_BATCH_SIZE)
        if (receipts.isEmpty()) {
            return
        }
        try {
            val results = post(receiptsUrl, mapOf("ids" to receipts.stream().map(Receipt::id).toList()))
            for (receipt in receipts) {
                val result = results.path(receipt.id)
                if (!result.isMissingNode) {
                    handleError(result, receipt.token, receipt.sentAt)
                    jdbc.update("DELETE FROM expo_push_receipts WHERE id = ?", receipt.id)
                }
            }
        } catch (e: Exception) {
            log.warn("Expo push receipt check failed: {}", e.javaClass.simpleName)
        }
    }

    @Throws(Exception::class)
    private fun post(url: String, body: Any): JsonNode {
        val response = http.post().uri(url).contentType(MediaType.APPLICATION_JSON)
            .body(mapper.writeValueAsBytes(body))
            .retrieve().body(String::class.java)
        return mapper.readTree(requireNotNull(response)).path("data")
    }

    private fun handleError(response: JsonNode, token: String, sentAt: OffsetDateTime) {
        val error = response.path("details").path("error").asText()
        if ("DeviceNotRegistered" == error) {
            jdbc.update("UPDATE user_devices SET push_enabled = FALSE WHERE token = ? AND last_seen_at <= ?", token, sentAt)
        } else if ("ok" != response.path("status").asText()) {
            log.warn("Expo push rejected a notification (provider status {})", when (error) {
                "MessageTooBig", "MessageRateExceeded", "MismatchSenderId", "InvalidCredentials" -> error
                else -> "unknown"
            })
        }
    }

    @Throws(Exception::class)
    private fun pushData(payloadJson: String?): Map<String, Any> {
        if (payloadJson == null || payloadJson.isJavaBlank()) {
            return emptyMap()
        }
        val payload = mapper.readTree(payloadJson)
        if ("low_stock" == payload.path("type").asText()) {
            return mapOf("route" to "stock")
        }
        val task = payload.path("careTaskId")
        return if (task.isIntegralNumber && task.canConvertToLong()) mapOf("route" to "tasks", "careTaskId" to task.longValue()) else emptyMap()
    }

    private data class Receipt(
        val id: String,
        val token: String,
        val sentAt: OffsetDateTime,
    )

    companion object {
        private val log: Logger = LoggerFactory.getLogger(ExpoPushSender::class.java)

        private const val SEND_BATCH_SIZE: Int = 100

        private const val RECEIPT_BATCH_SIZE: Int = 1000

        private fun client(accessToken: String): RestClient {
            val requestFactory = JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build())
            requestFactory.setReadTimeout(Duration.ofSeconds(15))
            return RestClient.builder()
                .requestFactory(requestFactory)
                .defaultHeaders { headers ->
                if (!accessToken.isJavaBlank()) {
                    headers.setBearerAuth(accessToken)
                }
            }
                .build()
        }
    }
}
