package com.ghostalex07.kirkify.core.inference

import ai.onnxruntime.OrtEnvironment

data class OnnxRuntimeDescriptor(
    val version: String,
    val availableProviders: List<String>,
)

/**
 * Initializes the official ONNX Runtime Java/Android environment.
 *
 * OrtEnvironment is a process-wide singleton in the ONNX Runtime Java API
 * (its close() is a no-op and it registers a JVM shutdown hook). This host
 * therefore never creates duplicate environments; sessions own and close their
 * native resources separately.
 */
class OnnxRuntimeHost {
    fun initialize(): GhostPocResult<OnnxRuntimeDescriptor> = try {
        val environment = environment()
        val providers = OrtEnvironment.getAvailableProviders()
            .map { it.getName() }
            .sorted()
        GhostPocResult.Success(
            OnnxRuntimeDescriptor(
                version = environment.version,
                availableProviders = providers,
            ),
        )
    } catch (error: OutOfMemoryError) {
        GhostPocResult.Failure(GhostPocError.OutOfMemory)
    } catch (error: LinkageError) {
        GhostPocResult.Failure(
            GhostPocError.RuntimeInitializationFailed(error.safeDetail()),
        )
    } catch (error: Exception) {
        GhostPocResult.Failure(
            GhostPocError.RuntimeInitializationFailed(error.safeDetail()),
        )
    }

    internal fun environment(): OrtEnvironment = OrtEnvironment.getEnvironment()
}
