package com.ghostalex07.kirkify.data.remote

import java.util.UUID
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import com.ghostalex07.kirkify.core.network.awaitResponse
import com.ghostalex07.kirkify.domain.model.Effect
import com.ghostalex07.kirkify.domain.model.PhotoUpload

/**
 * Raw response data. No domain types, no exception leaking past this boundary.
 */
internal data class HttpExchange(
    val code: Int,
    val body: String,
    val retryAfterSeconds: Long?,
)

/**
 * The verified backend surface. There is exactly one upload route and one
 * health route; a Retrofit-style interface would add a dynamic proxy and a
 * converter for two calls, so this class stays explicit.
 */
internal class KirkifyApi(
    private val client: OkHttpClient,
    baseUrl: String,
) {
    private val base = baseUrl.toHttpUrl()

    suspend fun upload(
        photo: PhotoUpload,
        effect: Effect,
        requestId: String = UUID.randomUUID().toString(),
    ): HttpExchange {
        val fileBody = photo.bytes.toRequestBody(
            photo.mimeType.trim().lowercase(java.util.Locale.US).toMediaType(),
        )
        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("image", photo.safeFileName(), fileBody)
            .addFormDataPart("effect", effect.id)
            .build()

        val request = Request.Builder()
            .url(base.newBuilder().addPathSegments(UPLOAD_PATH).build())
            .post(multipart)
            .header("Accept", "application/json")
            .header("X-Request-Id", requestId)
            .build()

        return execute(request)
    }

    suspend fun health(requestId: String = UUID.randomUUID().toString()): HttpExchange {
        val request = Request.Builder()
            .url(base.newBuilder().addPathSegments(HEALTH_PATH).build())
            .get()
            .header("Accept", "application/json")
            .header("X-Request-Id", requestId)
            .build()

        return execute(request)
    }

    private suspend fun execute(request: Request): HttpExchange {
        client.newCall(request).awaitResponse().use { response ->
            val body = response.peekBody(MAX_BODY_BYTES).string()
            return HttpExchange(
                code = response.code,
                body = body,
                retryAfterSeconds = parseRetryAfter(response.header("Retry-After")),
            )
        }
    }

    private fun parseRetryAfter(raw: String?): Long? =
        raw?.trim()?.toLongOrNull()?.takeIf { it >= 0 }

    private companion object {
        const val UPLOAD_PATH = "api/upload"
        const val HEALTH_PATH = "healthz"

        // Responses are tiny JSON documents. Capping the read protects the app
        // from a compromised endpoint streaming an unbounded body.
        const val MAX_BODY_BYTES = 64L * 1024L
    }
}
