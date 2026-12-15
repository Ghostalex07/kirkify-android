package com.ghostalex07.kirkify.core.inference

/**
 * Typed failures for the isolated Phase 5.1 ONNX/ GHOST proof of concept.
 *
 * No filesystem path, user data, model metadata or raw native exception text is
 * embedded in these errors. A later UI phase can map these to user messages.
 */
sealed interface GhostPocError {
    data object ModelNotConfigured : GhostPocError
    data class InvalidModelConfig(val reason: String) : GhostPocError
    data object ModelMissing : GhostPocError
    data class ModelUnreadable(val reason: String) : GhostPocError
    data class ModelSizeMismatch(val expectedBytes: Long, val actualBytes: Long) : GhostPocError
    data class ModelIntegrityMismatch(
        val expectedSha256: String,
        val actualSha256: String,
    ) : GhostPocError
    data class InsufficientStorage(
        val requiredBytes: Long,
        val availableBytes: Long,
    ) : GhostPocError
    data class ModelSourceUnavailable(val reason: String) : GhostPocError
    data class StorageFailure(val reason: String) : GhostPocError
    data class RuntimeInitializationFailed(val reason: String) : GhostPocError
    data class ModelLoadFailed(val reason: String) : GhostPocError
    data class ModelMetadataFailed(val reason: String) : GhostPocError
    data class InvalidInput(val reason: String) : GhostPocError
    data class UnsupportedOutput(val reason: String) : GhostPocError
    data class InferenceFailed(val reason: String) : GhostPocError
    data object SessionClosed : GhostPocError
    data object OutOfMemory : GhostPocError
}

sealed interface GhostPocResult<out T> {
    data class Success<T>(val value: T) : GhostPocResult<T>
    data class Failure(val error: GhostPocError) : GhostPocResult<Nothing>
}

internal fun quietClose(closeable: AutoCloseable?) {
    if (closeable == null) return
    try {
        closeable.close()
    } catch (_: Exception) {
        // Best-effort cleanup; the original operation's result/error is preserved.
    }
}

internal fun Throwable.safeDetail(): String {
    val name = this::class.java.simpleName.ifBlank { "Error" }
    val suffix = when (this) {
        is java.io.IOException -> "IO"
        is SecurityException -> "Security"
        is IllegalArgumentException -> "InvalidArgument"
        is IllegalStateException -> "IllegalState"
        is LinkageError -> "Linkage"
        else -> null
    }
    return if (suffix == null) name else "$name($suffix)"
}
