package com.ghostalex07.kirkify

import android.app.Application
import android.util.Log
import com.ghostalex07.kirkify.core.di.AppContainer
import com.ghostalex07.kirkify.core.di.DefaultAppContainer
import com.ghostalex07.kirkify.core.network.HttpLogger
import com.ghostalex07.kirkify.core.server.ServerConfig

class KirkifyApplication : Application() {

    val container: AppContainer by lazy {
        DefaultAppContainer(
            appContext = applicationContext,
            serverConfig = ServerConfig.fromBuildConfig(
                rawEnvironment = BuildConfig.SERVER_ENVIRONMENT,
                rawBaseUrl = BuildConfig.SERVER_BASE_URL,
            ),
            appVersion = BuildConfig.VERSION_NAME,
            httpLogger = if (BuildConfig.DEBUG) {
                HttpLogger { line -> Log.d("KirkifyHttp", line) }
            } else {
                HttpLogger.None
            },
        )
    }
}
