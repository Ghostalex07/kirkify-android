package com.ghostalex07.kirkify.core.network

import java.util.concurrent.TimeUnit
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response

/**
 * Timeouts sized around the verified backend behaviour:
 *
 * - the worker request timeout is 30 s and the HTTP server's request timeout is
 *   60 s, so the client must outlive 60 s to receive the backend's 504 instead
 *   of aborting first;
 * - a 10 MiB multipart upload over a slow mobile link needs headroom;
 * - callTimeout bounds the entire exchange, including redirects (which are
 *   disabled) and body reads.
 */
data class NetworkTimeouts(
    val connectMillis: Long = 10_000,
    val writeMillis: Long = 30_000,
    val readMillis: Long = 75_000,
    val callMillis: Long = 90_000,
) {
    init {
        require(connectMillis > 0 && writeMillis > 0 && readMillis > 0 && callMillis > 0) {
            "All timeouts must be positive"
        }
    }
}

object HttpClientFactory {

    /**
     * One shared client owns the connection pool and dispatcher. Redirects are
     * disabled so a misconfigured or compromised endpoint cannot forward the
     * photo to a different origin; retries are disabled because the upload is
     * not idempotent and the backend performs its own queueing.
     */
    fun create(
        appVersion: String,
        logger: HttpLogger = HttpLogger.None,
        timeouts: NetworkTimeouts = NetworkTimeouts(),
    ): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(timeouts.connectMillis, TimeUnit.MILLISECONDS)
        .writeTimeout(timeouts.writeMillis, TimeUnit.MILLISECONDS)
        .readTimeout(timeouts.readMillis, TimeUnit.MILLISECONDS)
        .callTimeout(timeouts.callMillis, TimeUnit.MILLISECONDS)
        .retryOnConnectionFailure(false)
        .followRedirects(false)
        .followSslRedirects(false)
        .addInterceptor(UserAgentInterceptor(appVersion))
        .addInterceptor(SafeLoggingInterceptor(logger))
        .build()
}

internal class UserAgentInterceptor(private val appVersion: String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header("User-Agent", "Kirkify-Android/$appVersion")
            .build()
        return chain.proceed(request)
    }
}

/**
 * Debug diagnostics only. Never logs headers, bodies, query strings, file
 * names or exception messages: those can contain user content or infrastructure
 * detail. The backend echoes X-Request-Id, which is safe to correlate.
 */
internal class SafeLoggingInterceptor(private val logger: HttpLogger) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val requestId = request.header("X-Request-Id").orEmpty()
        val startedAt = System.nanoTime()

        return try {
            val response = chain.proceed(request)
            logger.log(
                "HTTP ${request.method} ${request.url.encodedPath} -> ${response.code} " +
                    "in ${elapsedMillis(startedAt)} ms" +
                    if (requestId.isEmpty()) "" else " id=$requestId",
            )
            response
        } catch (error: java.io.IOException) {
            logger.log(
                "HTTP ${request.method} ${request.url.encodedPath} failed " +
                    "(${error.javaClass.simpleName}) in ${elapsedMillis(startedAt)} ms" +
                    if (requestId.isEmpty()) "" else " id=$requestId",
            )
            throw error
        }
    }

    private fun elapsedMillis(startedAt: Long): Long =
        TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
}
