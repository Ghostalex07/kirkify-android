package com.ghostalex07.kirkify.core.inference

import java.io.ByteArrayInputStream
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class Sha256Test {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun `known SHA-256 vectors match stdlib digests`() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Sha256.hex(ByteArray(0)),
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Sha256.hex("abc".toByteArray()),
        )
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Sha256.hex(ByteArrayInputStream(ByteArray(0))),
        )
    }

    @Test
    fun `stream and file hashing are chunk-safe and match byte hashing`() {
        val bytes = ByteArray(200_000) { index -> (index % 251).toByte() }
        val expected = Sha256.hex(bytes)
        val streamed = Sha256.hex(ByteArrayInputStream(bytes))
        val file = temp.newFile("chunked.bin").apply { writeBytes(bytes) }
        assertEquals(expected, streamed)
        assertEquals(expected, Sha256.hex(file))
    }

    @Test
    fun `hex validation and normalization`() {
        val lower = "abcdef0123456789".repeat(4)
        assertTrue(Sha256.isValidHex64(lower))
        assertTrue(Sha256.isValidHex64(lower.uppercase()))
        assertFalse(Sha256.isValidHex64("abc"))
        assertFalse(Sha256.isValidHex64("z".repeat(64)))
        assertEquals(lower, Sha256.normalizeHex("  ${lower.uppercase()}  "))
    }

    @Test
    fun `file hashing streams without requiring model-sized allocation`() {
        val file = temp.newFile("large-pattern.bin")
        file.outputStream().use { out ->
            val chunk = ByteArray(64 * 1024) { 0x5A }
            repeat(16) { out.write(chunk) }
        }
        val digest = Sha256.hex(file)
        assertEquals(64, digest.length)
        assertTrue(Sha256.isValidHex64(digest))
    }
}
