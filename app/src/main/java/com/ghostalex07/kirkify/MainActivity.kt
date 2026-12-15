package com.ghostalex07.kirkify

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.graphics.toArgb
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.ghostalex07.kirkify.core.designsystem.Ink
import com.ghostalex07.kirkify.core.designsystem.KirkifyTheme
import com.ghostalex07.kirkify.presentation.navigation.KirkifyApp

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Ink.toArgb()),
        )
        val container = (application as KirkifyApplication).container
        setContent {
            KirkifyTheme {
                KirkifyApp(container = container)
            }
        }
    }
}
