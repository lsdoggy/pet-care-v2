package com.petcare.backend.file

import com.petcare.backend.error.AccessDeniedForResourceException
import com.petcare.backend.error.InvalidFileException
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.core.io.FileSystemResource
import org.springframework.core.io.Resource
import org.springframework.stereotype.Service
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.Locale
import java.util.UUID

/** Stores uploaded files under the configured upload directory and returns protected relative URLs. */
@Service
class FileStorageService(@Value("\${app.upload.dir:uploads}") uploadDir: String) {
    private val rootDir = Path.of(uploadDir).toAbsolutePath().normalize()

    fun storePetPhoto(data: InputStream, originalFilename: String?, size: Long): String {
        if (size <= 0) {
            throw InvalidFileException("Uploaded file is empty")
        }
        if (size > MAX_SIZE_BYTES) {
            throw InvalidFileException("File too large. Max size is 5 MB")
        }
        val ext = extractExtension(originalFilename)
        if (ext !in ALLOWED_IMAGE_EXTENSIONS) {
            throw InvalidFileException("Unsupported file type '$ext'. Allowed: jpg, jpeg, png, webp")
        }
        return "/files/uploads/pets/" + storeFile(rootDir.resolve("pets"), data, ext)
    }

    fun loadPetPhoto(filename: String): Resource {
        val petsDir = rootDir.resolve("pets")
        val target = petsDir.resolve(filename).normalize()
        if (target.parent != petsDir || filename != target.fileName.toString() ||
            extractExtension(filename) !in ALLOWED_IMAGE_EXTENSIONS ||
            !Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)
        ) {
            throw AccessDeniedForResourceException("Photo not found")
        }
        return FileSystemResource(target)
    }

    fun storeRecordAttachment(data: InputStream, originalFilename: String?, size: Long): StoredAttachment {
        if (size <= 0) {
            throw InvalidFileException("Uploaded file is empty")
        }
        if (size > MAX_ATTACHMENT_SIZE_BYTES) {
            throw InvalidFileException("File too large. Max size is 10 MB")
        }
        val ext = extractExtension(originalFilename)
        if (ext !in ALLOWED_ATTACHMENT_EXTENSIONS) {
            throw InvalidFileException("Unsupported file type '$ext'. Allowed: pdf, jpg, jpeg, png, webp")
        }
        val filename = storeFile(rootDir.resolve("records"), data, ext)
        return StoredAttachment(RECORD_ATTACHMENT_PREFIX + filename, sanitizeName(originalFilename), ext, size)
    }

    fun loadRecordAttachment(storedUrl: String): Resource {
        val filename = generatedAttachmentName(storedUrl)
            ?: throw AccessDeniedForResourceException("Attachment not found")
        val recordsDir = rootDir.resolve("records")
        val target = recordsDir.resolve(filename).normalize()
        if (target.parent != recordsDir ||
            !Files.isDirectory(recordsDir, LinkOption.NOFOLLOW_LINKS) ||
            !Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)
        ) {
            throw AccessDeniedForResourceException("Attachment not found")
        }
        return FileSystemResource(target)
    }

    /** Best-effort cleanup of generated attachment files after deleting their records. */
    fun deleteRecordAttachment(url: String?) {
        val filename = url?.let(::generatedAttachmentName) ?: return
        try {
            val recordsDir = rootDir.resolve("records")
            val target = recordsDir.resolve(filename).normalize()
            if (target.startsWith(recordsDir)) {
                Files.deleteIfExists(target)
            }
        } catch (ex: IOException) {
            log.warn("Failed to delete attachment {}: {}", url, ex.message)
        }
    }

    private fun storeFile(directory: Path, data: InputStream, ext: String): String {
        try {
            Files.createDirectories(directory)
            val filename = "${UUID.randomUUID()}-${java.lang.Long.toHexString(System.nanoTime())}.$ext"
            val target = directory.resolve(filename).normalize()
            if (!target.startsWith(directory)) {
                throw InvalidFileException("Illegal file name")
            }
            Files.copy(data, target, StandardCopyOption.REPLACE_EXISTING)
            return filename
        } catch (ex: IOException) {
            throw InvalidFileException("Failed to store file: ${ex.message}")
        }
    }

    private fun generatedAttachmentName(url: String): String? {
        val filename = when {
            url.startsWith(RECORD_ATTACHMENT_PREFIX) -> url.removePrefix(RECORD_ATTACHMENT_PREFIX)
            url.startsWith(LEGACY_RECORD_ATTACHMENT_PREFIX) -> url.removePrefix(LEGACY_RECORD_ATTACHMENT_PREFIX)
            else -> return null
        }
        return filename.takeIf(GENERATED_ATTACHMENT_NAME::matches)
    }

    /** Strips path and control characters from the name stored in attachment metadata. */
    private fun sanitizeName(originalFilename: String?): String {
        if (originalFilename == null || originalFilename.javaIsBlank()) {
            return "attachment"
        }
        val base = Path.of(originalFilename).fileName.toString()
        return base.replace(UNSAFE_NAME_CHARACTERS, "_").takeLast(150)
    }

    private fun String.javaIsBlank(): Boolean = codePoints().allMatch(Character::isWhitespace)

    private fun extractExtension(filename: String?): String =
        filename?.substringAfterLast('.', "")?.lowercase(Locale.ROOT).orEmpty()

    @JvmRecord
    data class StoredAttachment(val url: String, val name: String, val type: String, val size: Long)

    companion object {
        const val RECORD_ATTACHMENT_PREFIX = "/api/v1/record-attachments/"
        const val LEGACY_RECORD_ATTACHMENT_PREFIX = "/files/records/"

        private val log = LoggerFactory.getLogger(FileStorageService::class.java)
        private val ALLOWED_IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp")
        private val ALLOWED_ATTACHMENT_EXTENSIONS = ALLOWED_IMAGE_EXTENSIONS + "pdf"
        private const val MAX_SIZE_BYTES = 5L * 1024 * 1024
        private const val MAX_ATTACHMENT_SIZE_BYTES = 10L * 1024 * 1024
        private val GENERATED_ATTACHMENT_NAME = Regex(
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}-[0-9a-f]+\\.(pdf|jpg|jpeg|png|webp)$",
        )
        private val UNSAFE_NAME_CHARACTERS = Regex("[\\p{Cntrl}\"'\\\\/]")
    }
}
