package com.ghostalex07.kirkify

import android.app.Application
import com.ghostalex07.kirkify.core.di.AppContainer
import com.ghostalex07.kirkify.core.di.DefaultAppContainer
import com.ghostalex07.kirkify.core.server.ServerConfig

class KirkifyApplication : Application() {

    val container: AppContainer by lazy {
        DefaultAppContainer(
            serverConfig = ServerConfig.fromBuildConfig(
                rawEnvironment = BuildConfig.SERVER_ENVIRONMENT,
                rawBaseUrl = BuildConfig.SERVER_BASE_URL,
            ),
        )
    }
}
