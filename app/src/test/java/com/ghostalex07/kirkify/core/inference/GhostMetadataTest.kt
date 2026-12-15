package com.ghostalex07.kirkify.core.inference

import ai.onnxruntime.OrtSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GhostMetadataTest {
    private val targetSpec = GhostTensorSpec(
        name = "target",
        javaType = "FLOAT",
        onnxType = "ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT",
        shape = listOf(1, 3, 256, 256),
    )
    private val sourceSpec = GhostTensorSpec(
        name = "source",
        javaType = "FLOAT",
        onnxType = "ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT",
        shape = listOf(1, 512),
    )
    private val outputSpec = GhostTensorSpec(
        name = "output",
        javaType = "FLOAT",
        onnxType = "ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT",
        shape = listOf(1, 3, 256, 256),
    )
    private val metadata = GhostModelMetadata(
        inputs = listOf(sourceSpec, targetSpec),
        outputs = listOf(outputSpec),
        producerName = "test",
        graphName = "g",
        domain = "",
        description = "",
        modelVersion = 0L,
        customMetadata = emptyMap(),
    )

    private fun targetInput(values: FloatArray = FloatArray(1 * 3 * 256 * 256) { 0.5f }) =
        GhostInferenceInput("target", listOf(1, 3, 256, 256), values)

    private fun sourceInput(values: FloatArray = FloatArray(512) { 0.1f }) =
        GhostInferenceInput("source", listOf(1, 512), values)

    @Test
    fun `tensor shape helpers preserve dynamic dimensions`() {
        val dynamic = GhostTensorSpec(
            name = "image",
            javaType = "FLOAT",
            onnxType = "ONNX_TENSOR_ELEMENT_DATA_TYPE_FLOAT",
            shape = listOf(1, 3, null, null),
        )
        assertTrue(dynamic.hasDynamicDimensions)
        assertEquals("[1, 3, ?, ?]", dynamic.displayShape())
        assertTrue(dynamic.matchesShape(listOf(1, 3, 640, 480)))
        assertFalse(dynamic.matchesShape(listOf(1, 3, 0, 480)))
        assertFalse(dynamic.matchesShape(listOf(1, 640, 480)))
        assertFalse(targetSpec.hasDynamicDimensions)
        assertTrue(targetSpec.matchesShape(listOf(1, 3, 256, 256)))
        assertFalse(targetSpec.matchesShape(listOf(1, 3, 128, 128)))
    }

    @Test
    fun `valid float32 inputs satisfy metadata contract`() {
        assertNull(metadata.validateInputs(listOf(targetInput(), sourceInput())))
        assertEquals(setOf("target", "source"), metadata.inputNames)
        assertEquals(setOf("output"), metadata.outputNames)
    }

    @Test
    fun `missing unknown and duplicate inputs are rejected`() {
        val missing = metadata.validateInputs(listOf(targetInput()))
        val unknown = metadata.validateInputs(listOf(targetInput(), sourceInput(), GhostInferenceInput("extra", listOf(1), floatArrayOf(0f))))
        val duplicate = metadata.validateInputs(listOf(targetInput(), targetInput(), sourceInput()))
        assertNotNull(missing)
        assertTrue(missing is GhostPocError.InvalidInput)
        assertNotNull(unknown)
        assertTrue(unknown is GhostPocError.InvalidInput)
        assertNotNull(duplicate)
        assertTrue(duplicate is GhostPocError.InvalidInput)
        assertTrue((metadata.validateInputs(emptyList()) as GhostPocError.InvalidInput).reason.contains("No input"))
    }

    @Test
    fun `wrong shape type length and non-finite values are rejected`() {
        val wrongShape = metadata.validateInputs(
            listOf(GhostInferenceInput("target", listOf(1, 3, 128, 128), FloatArray(1 * 3 * 128 * 128)), sourceInput()),
        )
        val wrongLength = metadata.validateInputs(
            listOf(GhostInferenceInput("target", listOf(1, 3, 256, 256), FloatArray(10)), sourceInput()),
        )
        val nan = targetInput(FloatArray(1 * 3 * 256 * 256) { if (it == 0) Float.NaN else 0f })
        val inf = sourceInput(FloatArray(512) { if (it == 0) Float.POSITIVE_INFINITY else 0f })
        val nonFloat = GhostModelMetadata(
            inputs = listOf(GhostTensorSpec("x", "INT64", "ONNX_TENSOR_ELEMENT_DATA_TYPE_INT64", listOf(1))),
            outputs = listOf(outputSpec),
            producerName = "",
            graphName = "",
            domain = "",
            description = "",
            modelVersion = 0L,
            customMetadata = emptyMap(),
        )
        listOf(
            wrongShape,
            wrongLength,
            metadata.validateInputs(listOf(targetInput(), nan)),
            metadata.validateInputs(listOf(inf)),
            nonFloat.validateInputs(listOf(GhostInferenceInput("x", listOf(1), floatArrayOf(0f)))),
        ).forEach { error ->
            assertNotNull(error)
            assertTrue(error is GhostPocError.InvalidInput)
        }
    }

    @Test
    fun `runtime configuration rejects non-positive thread counts`() {
        assertEquals(2, GhostRuntimeConfig().intraOpNumThreads)
        assertEquals(OrtSession.SessionOptions.OptLevel.ALL_OPT, GhostRuntimeConfig().optimizationLevel)
        listOf(
            runCatching { GhostRuntimeConfig(intraOpNumThreads = 0) },
            runCatching { GhostRuntimeConfig(interOpNumThreads = 0) },
        ).forEach { result ->
            assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        }
    }
}
