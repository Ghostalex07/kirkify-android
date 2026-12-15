package com.ghostalex07.kirkify.domain.repository

import com.ghostalex07.kirkify.domain.model.BackendStatus

/** Read-only readiness probe for the configured backend. */
interface BackendStatusRepository {
    suspend fun check(): BackendStatus
}
