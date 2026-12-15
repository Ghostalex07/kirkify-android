package com.ghostalex07.kirkify.core.inference

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostModelSpecTest {
    private val sha = "0123456789abcdef".repeat(4)

    @Test
    fun `absent private model is reported as not configured`() {
        val result = GhostModelSpec.fromBuildConfig(
            bundled = false,
            sha256 = "",
            sizeBytes = 0L,
        )
        assertTrue(result is GhostPocResult.Failure)
        assertEquals(GhostPocError.ModelNotConfigured, (result as GhostPocResult.Failure).error)
    }

    @Test
    fun `malformed bundled configuration fails closed`() {
        val badSha = GhostModelSpec.fromBuildConfig(true, "", 10L)
        val badSize = GhostModelSpec.fromBuildConfig(true, sha, 0L)
        val badHex = GhostModelSpec.fromBuildConfig(true, "not-hex", 10L)
        assertTrue(badSha is GhostPocResult.Failure)
        assertTrue(badSize is GhostPocResult.Failure)
        assertTrue(badHex is GhostPocResult.Failure)
        assertTrue((badSha as GhostPocResult.Failure).error is GhostPocError.InvalidModelConfig)
        assertTrue((badSize as GhostPocResult.Failure).error is GhostPocError.InvalidModelConfig)
        assertTrue((badHex as GhostPocResult.Failure).error is GhostPocError.InvalidModelConfig)
    }

    @Test
    fun `valid bundled configuration normalizes hash and keeps defaults`() {
        val result = GhostModelSpec.fromBuildConfig(
            bundled = true,
            sha256 = "  ${sha.uppercase()}  ",
            sizeBytes = 514_902_950L,
        )
        assertTrue(result is GhostPocResult.Success)
        val spec = (result as GhostPocResult.Success).value
        assertEquals(GhostModelSpec.DEFAULT_FILE_NAME, spec.fileName)
        assertEquals(GhostModelSpec.DEFAULT_ASSET_PATH, spec.assetPath)
        assertEquals(sha, spec.normalizedSha256)
        assertEquals(514_902_950L, spec.expectedSizeBytes)
    }

    @Test
    fun `unsafe file names and asset paths are rejected`() {
        val badNames = listOf("", "../ghost.onnx", "dir/ghost.onnx", "a\\b.onnx", "..")
        badNames.forEach { name ->
            runCatching {
                GhostModelSpec(name, GhostModelSpec.DEFAULT_ASSET_PATH, 1L, sha)
            }.onSuccess { throw AssertionError("Accepted unsafe file name: $name") }
        }
        val badPaths = listOf("", "/abs/ghost.onnx", "../private/ghost.onnx")
        badPaths.forEach { path ->
            runCatching {
                GhostModelSpec(GhostModelSpec.DEFAULT_FILE_NAME, path, 1L, sha)
            }.onSuccess { throw AssertionError("Accepted unsafe asset path: $path") }
        }
    }
}
