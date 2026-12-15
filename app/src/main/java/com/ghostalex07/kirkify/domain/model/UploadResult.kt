package com.ghostalex07.kirkify.domain.model

/**
 * A successful backend response.
 *
 * [outputPath] is the value verified in the web contract (always
 * `/uploads/output/<file>`), while [resultUrl] is the same path resolved
 * against the configured backend origin for future image loading.
 */
data class UploadResult(
    val resultId: ResultId,
    val outputPath: String,
    val resultUrl: String,
    val originalName: String?,
)
