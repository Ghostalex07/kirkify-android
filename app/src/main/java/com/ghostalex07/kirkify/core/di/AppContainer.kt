package com.ghostalex07.kirkify.core.di

import android.content.Context
import com.ghostalex07.kirkify.core.network.HttpClientFactory
import com.ghostalex07.kirkify.core.network.HttpLogger
import com.ghostalex07.kirkify.core.server.ServerConfig
import com.ghostalex07.kirkify.core.server.ServerEnvironment
import com.ghostalex07.kirkify.data.repository.HttpBackendStatusRepository
import com.ghostalex07.kirkify.data.repository.HttpUploadRepository
import com.ghostalex07.kirkify.data.repository.UnconfiguredBackendStatusRepository
import com.ghostalex07.kirkify.data.repository.UnconfiguredUploadRepository
import com.ghostalex07.kirkify.data.photo.AndroidCameraCaptureStore
import com.ghostalex07.kirkify.data.photo.AndroidPhotoPreparer
import com.ghostalex07.kirkify.domain.photo.CameraCaptureStore
import com.ghostalex07.kirkify.domain.photo.PhotoPreparer
import com.ghostalex07.kirkify.domain.repository.BackendStatusRepository
import com.ghostalex07.kirkify.domain.repository.UploadRepository

/**
 * Manual dependency container.
 *
 * The HTTP client is created once (connection pool + dispatcher) and is only
 * touched when a repository is actually used. No framework is needed for two
 * repositories.
 */
interface AppContainer {
    val serverConfig: ServerConfig
    val uploadRepository: UploadRepository
    val backendStatusRepository: BackendStatusRepository
    val photoPreparer: PhotoPreparer
    val cameraCaptureStore: CameraCaptureStore
}

class DefaultAppContainer(
    override val serverConfig: ServerConfig,
    private val appContext: Context,
    private val appVersion: String,
    private val httpLogger: HttpLogger = HttpLogger.None,
) : AppContainer {

    val environment: ServerEnvironment get() = serverConfig.environment

    private val client by lazy {
        HttpClientFactory.create(appVersion = appVersion, logger = httpLogger)
    }

    override val uploadRepository: UploadRepository by lazy {
        if (serverConfig.configuredBaseUrl() == null) {
            UnconfiguredUploadRepository()
        } else {
            HttpUploadRepository(client, serverConfig)
        }
    }

    override val backendStatusRepository: BackendStatusRepository by lazy {
        if (serverConfig.configuredBaseUrl() == null) {
            UnconfiguredBackendStatusRepository()
        } else {
            HttpBackendStatusRepository(client, serverConfig)
        }
    }

    override val photoPreparer: PhotoPreparer by lazy {
        AndroidPhotoPreparer(appContext)
    }

    override val cameraCaptureStore: CameraCaptureStore by lazy {
        AndroidCameraCaptureStore(appContext)
    }
}
