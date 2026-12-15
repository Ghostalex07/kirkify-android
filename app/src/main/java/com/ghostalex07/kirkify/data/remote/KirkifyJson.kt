package com.ghostalex07.kirkify.data.remote

import kotlinx.serialization.json.Json

/**
 * Tolerant of additive backend fields, strict about missing required ones.
 */
internal object KirkifyJson {
    val instance: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }
}
