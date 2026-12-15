package com.ghostalex07.kirkify.core.inference

/**
 * Describes the owner-provided GHOST 1-block model.
 *
 * The expected size and SHA-256 come from the local private build configuration
 * computed from the file outside version control. No personal host path is
 * stored in this type or in versioned source.
 */
data class GhostModelSpec(
    val fileName: String,
    val assetPath: String,
    val expectedSizeBytes: Long,
    val expectedSha256: String,
) {
    init {
        require(fileName.isNotBlank() && !fileName.contains('/') && !fileName.contains('\\') && !fileName.contains("..")) {
            "Invalid model file name"
        }
        require(assetPath.isNotBlank() && !assetPath.startsWith("/") && !assetPath.contains("..")) {
            "Invalid model asset path"
        }
        require(expectedSizeBytes > 0) { "Expected model size must be positive" }
        require(Sha256.isValidHex64(expectedSha256)) { "Expected SHA-256 must be 64 hex characters" }
    }

    val normalizedSha256: String get() = Sha256.normalizeHex(expectedSha256)

    companion object {
        const val DEFAULT_FILE_NAME = "ghost_1_256.onnx"
        const val DEFAULT_ASSET_PATH = "private-models/ghost_1_256.onnx"

        fun fromBuildConfig(
            bundled: Boolean,
            sha256: String,
            sizeBytes: Long,
            fileName: String = DEFAULT_FILE_NAME,
            assetPath: String = DEFAULT_ASSET_PATH,
        ): GhostPocResult<GhostModelSpec> {
            if (!bundled) return GhostPocResult.Failure(GhostPocError.ModelNotConfigured)
            val normalized = Sha256.normalizeHex(sha256)
            if (!Sha256.isValidHex64(normalized)) {
                return GhostPocResult.Failure(
                    GhostPocError.InvalidModelConfig("Private model SHA-256 is missing or malformed"),
                )
            }
            if (sizeBytes <= 0L) {
                return GhostPocResult.Failure(
                    GhostPocError.InvalidModelConfig("Private model size is missing or invalid"),
                )
            }
            return try {
                GhostPocResult.Success(
                    GhostModelSpec(
                        fileName = fileName,
                        assetPath = assetPath,
                        expectedSizeBytes = sizeBytes,
                        expectedSha256 = normalized,
                    ),
                )
            } catch (error: IllegalArgumentException) {
                GhostPocResult.Failure(
                    GhostPocError.InvalidModelConfig(error.message ?: "Invalid private model configuration"),
                )
            }
        }
    }
}
