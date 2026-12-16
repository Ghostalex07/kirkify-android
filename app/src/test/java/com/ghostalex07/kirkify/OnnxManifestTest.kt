package com.ghostalex07.kirkify

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OnnxManifestTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `onnx runtime 1_28 adds no network permission`() {
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val permissions = info.requestedPermissions?.toList().orEmpty()
        assertFalse(permissions.contains(android.Manifest.permission.INTERNET))
        assertFalse(permissions.contains(android.Manifest.permission.ACCESS_NETWORK_STATE))
        assertFalse(permissions.contains("android.permission.ACCESS_WIFI_STATE"))
    }

    @Test
    fun `onnx runtime 1_28 adds no telemetry provider`() {
        val provider = context.packageManager.resolveContentProvider(
            "${context.packageName}.onnxruntime_telemetry_initializer",
            0,
        )
        assertNull(provider)
        val info: PackageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PROVIDERS,
        )
        val providers = info.providers?.map { it.name }.orEmpty()
        assertFalse(providers.any { it.contains("TelemetryInitializer", ignoreCase = true) })
    }
}
