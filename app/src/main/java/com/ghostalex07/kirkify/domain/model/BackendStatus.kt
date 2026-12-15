package com.ghostalex07.kirkify.domain.model

/** Readiness as reported by the backend's verified `GET /healthz` endpoint. */
sealed interface BackendStatus {
    data class Ready(val version: String?) : BackendStatus
    data object Starting : BackendStatus
    data object NotConfigured : BackendStatus
    data object Unreachable : BackendStatus
}
