package com.ghostalex07.kirkify.core.server

import java.net.URI

enum class ServerEnvironment {
    DEVELOPMENT,
    PRODUCTION,
    ;

    companion object {
        fun fromRaw(raw: String): ServerEnvironment = when (raw.trim().lowercase()) {
            "development", "debug" -> DEVELOPMENT
            "production", "release" -> PRODUCTION
            else -> PRODUCTION
        }
    }
}

/**
 * A typed endpoint. Production ships without a guessed URL: an independent
 * backend must be supplied at build time in a later phase.
 */
sealed interface ServerEndpoint {
    data class Configured(val baseUrl: String) : ServerEndpoint
    data class Unconfigured(val reason: String) : ServerEndpoint
    data class Invalid(val reason: String) : ServerEndpoint
}

data class ServerConfig(
    val environment: ServerEnvironment,
    val endpoint: ServerEndpoint,
) {
    val isConfigured: Boolean get() = endpoint is ServerEndpoint.Configured

    companion object {
        private val loopbackHosts = setOf("localhost", "127.0.0.1", "::1", "10.0.2.2")

        fun fromBuildConfig(rawEnvironment: String, rawBaseUrl: String): ServerConfig {
            val environment = ServerEnvironment.fromRaw(rawEnvironment)
            val raw = rawBaseUrl.trim()
            if (raw.isEmpty()) {
                return ServerConfig(
                    environment = environment,
                    endpoint = ServerEndpoint.Unconfigured(
                        "No backend base URL is configured for this build.",
                    ),
                )
            }
            return ServerConfig(environment, parseEndpoint(environment, raw))
        }

        fun parseEndpoint(environment: ServerEnvironment, raw: String): ServerEndpoint {
            val uri = runCatching { URI(raw) }.getOrNull()
                ?: return ServerEndpoint.Invalid("Malformed backend URL.")
            val scheme = uri.scheme?.lowercase()
            val host = uri.host
            if (scheme !in setOf("http", "https") || host.isNullOrBlank()) {
                return ServerEndpoint.Invalid("Backend URL must be an absolute HTTP(S) URL.")
            }
            if (uri.query != null || uri.fragment != null) {
                return ServerEndpoint.Invalid("Backend URL must not contain a query or fragment.")
            }
            if (scheme == "http" && environment == ServerEnvironment.PRODUCTION) {
                return ServerEndpoint.Invalid("Production requires HTTPS.")
            }
            if (scheme == "http" && host !in loopbackHosts) {
                return ServerEndpoint.Invalid("Cleartext HTTP is only allowed for loopback hosts.")
            }
            val path = uri.path.orEmpty().ifEmpty { "/" }.let {
                if (it.endsWith('/')) it else "$it/"
            }
            val port = if (uri.port == -1) "" else ":${uri.port}"
            return ServerEndpoint.Configured("$scheme://$host$port$path")
        }
    }
}
