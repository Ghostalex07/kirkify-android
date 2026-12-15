package com.ghostalex07.kirkify.core.inference

import java.io.File
import java.io.InputStream
import java.security.MessageDigest

/** Streaming SHA-256 utilities for model integrity checks; no model is ever loaded into memory. */
object Sha256 {
    const val BUFFER_SIZE = 64 * 1024

    fun hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString("") { "%02x".format(it) }

    fun isValidHex64(value: String): Boolean =
        value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }

    fun normalizeHex(value: String): String = value.trim().lowercase()

    fun hex(input: InputStream, onChunk: (Long) -> Unit = {}): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            if (read > 0) {
                digest.update(buffer, 0, read)
                total += read
                onChunk(total)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun hex(file: File, onChunk: (Long) -> Unit = {}): String =
        file.inputStream().buffered(BUFFER_SIZE).use { input -> hex(input, onChunk) }
}
