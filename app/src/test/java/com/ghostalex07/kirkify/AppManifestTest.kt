package com.ghostalex07.kirkify

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AppManifestTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `version and label match the release identity`() {
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        assertEquals("0.1.0", info.versionName)
        assertEquals(1L, info.longVersionCode)
        assertEquals("Kirkify", context.applicationInfo.loadLabel(context.packageManager).toString())
        assertTrue(
            "Debug applicationId should only add a suffix to the release id",
            context.packageName == "com.ghostalex07.kirkify" ||
                context.packageName == "com.ghostalex07.kirkify.debug",
        )
    }

    @Test
    fun `manifest requests no network permission`() {
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val requested = info.requestedPermissions?.toList().orEmpty()
        assertFalse(requested.contains(Manifest.permission.INTERNET))
        assertFalse(requested.contains(Manifest.permission.ACCESS_NETWORK_STATE))
        assertFalse(requested.contains(Manifest.permission.ACCESS_WIFI_STATE))

        // Robolectric's test manifest adds a receiver permission and
        // REORDER_TASKS; the packaged app manifest only adds androidx's own
        // DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION, which is not a network
        // permission.
        val packagedPermissions = requested.filterNot {
            it == Manifest.permission.REORDER_TASKS ||
                it.endsWith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        }
        assertEquals(emptyList<String>(), packagedPermissions)

        val sensitive = listOf(
            Manifest.permission.INTERNET,
            Manifest.permission.ACCESS_NETWORK_STATE,
            Manifest.permission.ACCESS_WIFI_STATE,
            Manifest.permission.CAMERA,
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        sensitive.forEach { permission ->
            assertFalse("Unexpected permission: $permission", requested.contains(permission))
        }
    }

    @Test
    fun `backup is disabled`() {
        val appInfo = context.applicationInfo
        assertFalse(appInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
    }

    @Test
    fun `network security config is not bundled`() {
        val id = context.resources.getIdentifier(
            "network_security_config",
            "xml",
            context.packageName,
        )
        assertEquals(0, id)
    }

    @Test
    fun `camera fileprovider is non-exported with temporary grant and no permission`() {
        val provider = context.packageManager.resolveContentProvider(
            "${context.packageName}.fileprovider",
            0,
        )
        assertTrue("Camera FileProvider should be declared", provider != null)
        provider!!
        assertFalse(provider.exported)
        assertTrue(provider.grantUriPermissions)
        assertEquals(0, provider.readPermission?.length ?: 0)
        assertEquals(0, provider.writePermission?.length ?: 0)
    }

    @Test
    fun `launcher icon is a real adaptive icon`() {
        val drawable = context.getDrawable(R.mipmap.ic_launcher)
        assertTrue(drawable is AdaptiveIconDrawable)
    }
}
