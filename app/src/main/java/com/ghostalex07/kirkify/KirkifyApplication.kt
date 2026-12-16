package com.ghostalex07.kirkify

import android.app.Application
import com.ghostalex07.kirkify.core.di.AppContainer
import com.ghostalex07.kirkify.core.di.DefaultAppContainer

class KirkifyApplication : Application() {

    val container: AppContainer by lazy {
        DefaultAppContainer(appContext = applicationContext)
    }
}
