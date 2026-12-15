package com.ghostalex07.kirkify.data.photo

import android.content.Context
import androidx.core.net.toUri
import java.io.InputStream

/**
 * Reads source images through ContentResolver. Production never treats a URI
 * as a file path and requires no broad storage permission.
 */
interface PhotoSourceStore {
    /** Throws IOException/SecurityException when the URI cannot be opened. */
    fun open(uri: String): InputStream?

    /** Optional resolver MIME hint, used only as a secondary signal. */
    fun mimeType(uri: String): String?
}

class AndroidPhotoSourceStore(context: Context) : PhotoSourceStore {

    private val resolver = context.applicationContext.contentResolver

    override fun open(uri: String): InputStream? =
        resolver.openInputStream(uri.toUri())

    override fun mimeType(uri: String): String? =
        runCatching { resolver.getType(uri.toUri()) }.getOrNull()
}
