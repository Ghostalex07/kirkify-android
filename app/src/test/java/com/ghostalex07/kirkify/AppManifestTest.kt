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
import org.xmlpull.v1.XmlPullParser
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
    fun `manifest requests internet and nothing else`() {
        val info = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val requested = info.requestedPermissions?.toList().orEmpty()
        assertTrue(requested.contains(Manifest.permission.INTERNET))

        // Robolectric's test manifest adds a receiver permission and
        // REORDER_TASKS; the packaged app manifest only adds androidx's own
        // DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION beside INTERNET.
        val packagedPermissions = requested.filterNot {
            it == Manifest.permission.REORDER_TASKS ||
                it.endsWith(".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION")
        }
        assertEquals(listOf(Manifest.permission.INTERNET), packagedPermissions)

        val sensitive = listOf(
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
    fun `debug network security config denies cleartext except loopback`() {
        val parser = context.resources.getXml(R.xml.network_security_config)
        var baseCleartext: Boolean? = null
        val cleartextDomains = mutableMapOf<String, Boolean>()

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name) {
                    // Network-security attributes are unprefixed XML attributes.
                    "base-config" -> baseCleartext = parser.getAttributeBooleanValue(
                        null,
                        "cleartextTrafficPermitted",
                        true,
                    )
                    "domain" -> cleartextDomains[parser.nextText()] = true
                }
            }
            event = parser.next()
        }

        assertEquals(false, baseCleartext)
        assertEquals(
            setOf("localhost", "127.0.0.1", "10.0.2.2"),
            cleartextDomains.keys,
        )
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
