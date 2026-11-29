package com.petcare.backend.vet

import com.petcare.backend.error.IdempotencyException
import com.petcare.backend.error.InvalidFileException
import com.petcare.backend.vet.dto.RecordDto
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.security.NoSuchAlgorithmException
import java.util.HexFormat
import java.util.function.Supplier
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Component
import tools.jackson.databind.json.JsonMapper

@Component
class VetRecordIdempotency(
    private val jdbc: JdbcTemplate,
    private val json: JsonMapper,
) {
    enum class Operation {
        CREATE,
        ATTACH,
    }

    // The caller's transaction holds this lock through both the mutation and response insert.
    fun lockOwner(ownerId: Long) {
        jdbc.queryForObject("SELECT id FROM users WHERE id = ? FOR UPDATE", Long::class.javaObjectType, ownerId)
    }

    fun execute(
        ownerId: Long,
        operation: Operation,
        key: String,
        fingerprint: String,
        mutation: Supplier<RecordDto>,
    ): RecordDto {
        if (!key.matches(Regex("[!-~]{1,128}"))) {
            throw IdempotencyException(HttpStatus.BAD_REQUEST, "Invalid Idempotency-Key")
        }
        val previous = jdbc.query("""
                        SELECT fingerprint, response FROM vet_record_idempotency
                        WHERE owner_id = ? AND operation = ? AND request_key = ?
                        """, { rs, _ -> StoredResponse(rs.getString(1), rs.getString(2)) }, ownerId, operation.name, key)
        if (!previous.isEmpty()) {
            val stored = previous.first()
            if (stored.fingerprint != fingerprint) {
                throw IdempotencyException(HttpStatus.CONFLICT, "Idempotency-Key was already used with different content")
            }
            return json.readValue(stored.response, RecordDto::class.java)
        }

        val response = mutation.get()
        jdbc.update("""
                        INSERT INTO vet_record_idempotency (owner_id, operation, request_key, fingerprint, response)
                        VALUES (?, ?, ?, ?, ?)
                        """, ownerId, operation.name, key, fingerprint, json.writeValueAsString(response))
        return response
    }

    fun fingerprint(metadata: Any, content: InputStream?): String {
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            digest.update(json.writeValueAsBytes(metadata))
            if (content != null) {
                digest.update(0.toByte())
                DigestOutputStream(OutputStream.nullOutputStream(), digest).use { sink ->
                    content.transferTo(sink)
                }
            }
            return HexFormat.of().formatHex(digest.digest())
        } catch (e: IOException) {
            throw InvalidFileException("Failed to read uploaded file")
        } catch (e: NoSuchAlgorithmException) {
            throw IllegalStateException(e)
        }
    }

    @JvmRecord
    private data class StoredResponse(
        val fingerprint: String,
        val response: String,
    )
}
