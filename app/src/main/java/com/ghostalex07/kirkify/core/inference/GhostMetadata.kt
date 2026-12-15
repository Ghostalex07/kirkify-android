package com.ghostalex07.kirkify.core.inference

import ai.onnxruntime.NodeInfo
import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo

data class GhostTensorSpec(
    val name: String,
    val javaType: String,
    val onnxType: String,
    /** Null entries denote dynamic/symbolic dimensions. */
    val shape: List<Long?>,
) {
    val isFloat32: Boolean get() = javaType == OnnxJavaType.FLOAT.name
    val hasDynamicDimensions: Boolean get() = shape.any { it == null }

    fun matchesShape(actual: List<Long>): Boolean {
        if (shape.size != actual.size) return false
        return shape.zip(actual).all { (expected, value) ->
            value > 0 && (expected == null || expected == value)
        }
    }

    fun displayShape(): String =
        shape.joinToString(prefix = "[", postfix = "]") { dim -> dim?.toString() ?: "?" }

    companion object {
        internal fun fromTensorInfo(name: String, info: TensorInfo): GhostTensorSpec =
            GhostTensorSpec(
                name = name,
                javaType = info.type.name,
                onnxType = info.onnxType.name,
                shape = info.getShape().map { if (it < 0) null else it },
            )
    }
}

data class GhostInferenceInput(
    val name: String,
    val shape: List<Long>,
    val values: FloatArray,
) {
    val elementCount: Long
        get() = shape.fold(1L) { acc, dim -> if (dim > 0) acc * dim else -1L }
}

data class GhostInferenceOutput(
    val name: String,
    val spec: GhostTensorSpec,
    val shape: List<Long>,
    val values: FloatArray,
    val nonFiniteCount: Int,
) {
    override fun toString(): String =
        "GhostInferenceOutput(name=$name, shape=$shape, values=${values.size}, nonFiniteCount=$nonFiniteCount)"
}

data class GhostModelMetadata(
    val inputs: List<GhostTensorSpec>,
    val outputs: List<GhostTensorSpec>,
    val producerName: String,
    val graphName: String,
    val domain: String,
    val description: String,
    val modelVersion: Long,
    val customMetadata: Map<String, String>,
) {
    val inputNames: Set<String> get() = inputs.map { it.name }.toSet()
    val outputNames: Set<String> get() = outputs.map { it.name }.toSet()

    fun validateInputs(provided: List<GhostInferenceInput>): GhostPocError? {
        if (provided.isEmpty()) {
            return GhostPocError.InvalidInput("No input tensors provided")
        }
        val duplicate = provided.groupBy { it.name }.entries.firstOrNull { it.value.size > 1 }
            ?: return validateInputsByName(provided)
        return GhostPocError.InvalidInput("Duplicate input tensor: ${duplicate.key}")
    }

    private fun validateInputsByName(provided: List<GhostInferenceInput>): GhostPocError? {
        val providedByName = provided.associateBy { it.name }
        val unknown = providedByName.keys.firstOrNull { it !in inputNames }
        if (unknown != null) return GhostPocError.InvalidInput("Unknown input tensor: $unknown")
        val missing = inputs.map { it.name }.firstOrNull { it !in providedByName }
        if (missing != null) return GhostPocError.InvalidInput("Missing input tensor: $missing")

        for (expected in inputs) {
            val actual = providedByName.getValue(expected.name)
            if (!expected.isFloat32) {
                return GhostPocError.InvalidInput(
                    "Only float32 inputs are supported; input ${expected.name} is ${expected.javaType}",
                )
            }
            if (!expected.matchesShape(actual.shape)) {
                return GhostPocError.InvalidInput(
                    "Input ${expected.name} shape ${actual.shape} does not match ${expected.displayShape()}",
                )
            }
            val elements = actual.elementCount
            if (elements <= 0 || elements != actual.values.size.toLong()) {
                return GhostPocError.InvalidInput(
                    "Input ${expected.name} data length does not match shape ${actual.shape}",
                )
            }
            if (actual.values.any { !it.isFinite() }) {
                return GhostPocError.InvalidInput("Input ${expected.name} contains NaN or Inf")
            }
        }
        return null
    }

    companion object {
        fun fromSession(session: OrtSession): GhostPocResult<GhostModelMetadata> = try {
            val metadata = session.metadata
            val inputs = mapNodes(session.inputInfo, "input")
            val outputs = mapNodes(session.outputInfo, "output")
            if (inputs.isEmpty() || outputs.isEmpty()) {
                GhostPocResult.Failure(
                    GhostPocError.ModelMetadataFailed("Model exposes no tensor inputs or outputs"),
                )
            } else if (inputs.map { it.name }.toSet().size != inputs.size ||
                outputs.map { it.name }.toSet().size != outputs.size
            ) {
                GhostPocResult.Failure(
                    GhostPocError.ModelMetadataFailed("Duplicate input or output tensor names"),
                )
            } else {
                GhostPocResult.Success(
                    GhostModelMetadata(
                        inputs = inputs,
                        outputs = outputs,
                        producerName = metadata.producerName,
                        graphName = metadata.graphName,
                        domain = metadata.domain,
                        description = metadata.description,
                        modelVersion = metadata.version,
                        customMetadata = metadata.customMetadata,
                    ),
                )
            }
        } catch (error: OrtException) {
            GhostPocResult.Failure(GhostPocError.ModelMetadataFailed(error.safeDetail()))
        } catch (error: OutOfMemoryError) {
            GhostPocResult.Failure(GhostPocError.OutOfMemory)
        } catch (error: Exception) {
            GhostPocResult.Failure(GhostPocError.ModelMetadataFailed(error.safeDetail()))
        }

        private fun mapNodes(
            nodes: Map<String, NodeInfo>,
            kind: String,
        ): List<GhostTensorSpec> = nodes.map { (key, node) ->
            val name = node.name.ifBlank { key }
            val info = node.info
            if (info !is TensorInfo) {
                throw IllegalStateException("Unsupported non-tensor $kind: $name")
            }
            GhostTensorSpec.fromTensorInfo(name, info)
        }.sortedBy { it.name }
    }
}
