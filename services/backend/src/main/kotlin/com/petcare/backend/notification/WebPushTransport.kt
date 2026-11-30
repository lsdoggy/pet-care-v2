package com.petcare.backend.notification

import com.petcare.backend.isJavaBlank
import io.jsonwebtoken.Jwts
import java.math.BigInteger
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.AlgorithmParameters
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPrivateKeySpec
import java.security.spec.ECPublicKeySpec
import java.time.Duration
import java.time.Instant
import java.util.Arrays
import java.util.Base64
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

@Component
class WebPushTransport(
    @param:Value("\${WEB_PUSH_VAPID_PUBLIC_KEY:}") private val publicKey: String,
    @Value("\${WEB_PUSH_VAPID_PRIVATE_KEY:}") privateKey: String,
    @param:Value("\${WEB_PUSH_VAPID_SUBJECT:}") private val subject: String,
) {
    private val http: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build()

    private val tokens: ConcurrentHashMap<String, VapidToken> = ConcurrentHashMap()

    private val privateKey: ECPrivateKey?

    init {
        this.privateKey = if (publicKey.isJavaBlank() && privateKey.isJavaBlank() && subject.isJavaBlank()) {
            null
        } else {
            loadPrivateKey(privateKey)
        }
    }

    private fun loadPrivateKey(privateKey: String): ECPrivateKey {
        try {
            val parameters = AlgorithmParameters.getInstance("EC")
            parameters.init(ECGenParameterSpec("secp256r1"))
            val curve = parameters.getParameterSpec(ECParameterSpec::class.java)
            val keyFactory = KeyFactory.getInstance("EC")
            val point = Base64.getUrlDecoder().decode(publicKey)
            val scalar = Base64.getUrlDecoder().decode(privateKey)
            val contact = URI.create(subject)
            val validSubject = contact.scheme == "mailto" || (contact.scheme == "https" && contact.host != null)
            if (publicKey.length != 87 || privateKey.length != 43 || point.size != 65 ||
                point[0] != 4.toByte() || scalar.size != 32 || !validSubject
            ) {
                throw IllegalArgumentException()
            }
            val coordinates = ECPoint(BigInteger(1, Arrays.copyOfRange(point, 1, 33)), BigInteger(1, Arrays.copyOfRange(point, 33, 65)))
            val verificationKey = (keyFactory.generatePublic(ECPublicKeySpec(coordinates, curve)) as ECPublicKey)
            val signingKey = keyFactory.generatePrivate(ECPrivateKeySpec(BigInteger(1, scalar), curve)) as ECPrivateKey

            // Reject a mismatched key pair before reporting Web Push as available.
            Jwts.parser().verifyWith(verificationKey).build()
                .parseSignedClaims(createToken("https://web.push.apple.com", Instant.now(), signingKey).jwt)
            return signingKey
        } catch (e: GeneralSecurityException) {
            throw IllegalStateException("Invalid Web Push VAPID configuration")
        } catch (e: IllegalArgumentException) {
            throw IllegalStateException("Invalid Web Push VAPID configuration")
        } catch (e: io.jsonwebtoken.JwtException) {
            throw IllegalStateException("Invalid Web Push VAPID configuration")
        }
    }

    fun enabled(): Boolean = privateKey != null

    fun publicKey(): String = publicKey

    @Throws(java.io.IOException::class, InterruptedException::class)
    fun send(value: String): Int {
        val endpoint = validateEndpoint(value)
        val audience = "https://" + endpoint.getHost()
        val now = Instant.now()
        val token = tokens.compute(audience) { key, existing ->
            if (existing != null && existing.expiry.isAfter(now.plusSeconds(60))) {
                existing
            } else {
                createToken(key, now, requireNotNull(privateKey))
            }
        }
        // Payloadless Web Push: the service worker supplies neutral text and a fixed route.
        val request = HttpRequest.newBuilder(endpoint)
            .timeout(Duration.ofSeconds(10))
            .header("Authorization", "vapid t=" + requireNotNull(token).jwt + ", k=" + publicKey)
            .header("TTL", "300")
            .POST(HttpRequest.BodyPublishers.noBody())
            .build()
        return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode()
    }

    private fun createToken(audience: String, now: Instant, privateKey: ECPrivateKey): VapidToken {
        val expiry = now.plus(TOKEN_LIFETIME)
        val jwt = Jwts.builder().subject(subject).audience().add(audience).and()
            .expiration(Date.from(expiry)).signWith(privateKey, Jwts.SIG.ES256).compact()
        return VapidToken(jwt, expiry)
    }

    private data class VapidToken(
        val jwt: String,
        val expiry: Instant,
    )

    companion object {
        private val TOKEN_LIFETIME: Duration = Duration.ofHours(12)

        @JvmStatic
        fun validateEndpoint(value: String): URI {
            val endpoint = URI.create(value)
            val host = endpoint.getHost()
            if (endpoint.scheme != "https" || host == null || !host.endsWith(".push.apple.com") ||
                host != host.lowercase(Locale.ROOT) || endpoint.toASCIIString() != value ||
                endpoint.rawUserInfo != null || endpoint.port != -1 || endpoint.rawFragment != null ||
                endpoint.rawQuery != null || endpoint.rawPath.length < 2
            ) {
                throw IllegalArgumentException("Invalid Apple Web Push endpoint")
            }
            return endpoint
        }
    }
}
