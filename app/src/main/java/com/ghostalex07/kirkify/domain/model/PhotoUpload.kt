package com.ghostalex07.kirkify.domain.model

/**
 * A photo ready for multipart transport.
 *
 * Phase 2 deliberately keeps the payload as bytes: the image picker, decode,
 * HEIC conversion and downscale pipeline belong to Phase 3 and will produce
 * this object. The repository enforces the backend's verified 10 MiB limit
 * before any network call.
 */
class PhotoUpload(
    val fileName: String,
    val mimeType: String,
    val bytes: ByteArray,
) {
    val sizeBytes: Long get() = bytes.size.toLong()

    /** Drops directories and control characters before the name reaches a header. */
    fun safeFileName(): String = fileName
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .filterNot { it.isISOControl() }
        .trim()
        .take(120)
        .ifEmpty { "photo.jpg" }

    companion object {
        const val MAX_BYTES: Long = 10L * 1024 * 1024
        val SUPPORTED_MIME_TYPES: Set<String> = setOf(
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp",
        )
    }
}
