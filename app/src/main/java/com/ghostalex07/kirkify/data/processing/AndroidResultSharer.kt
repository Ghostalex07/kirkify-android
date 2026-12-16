package com.ghostalex07.kirkify.data.processing

import android.app.Activity
import android.content.ClipData
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.ghostalex07.kirkify.R
import com.ghostalex07.kirkify.domain.processing.ProcessedPhoto
import java.io.File

/**
 * Shares an already-generated local result JPEG through the Android share
 * sheet using a temporary read grant on the app-private FileProvider URI.
 * No network permission or upload is added; the receiving app is chosen by
 * the user.
 */
object AndroidResultSharer {
    fun shareResult(context: Context, result: ProcessedPhoto): Boolean {
        val source = File(result.localPath)
        if (!source.isFile) return false
        return try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                source,
            )
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newUri(context.contentResolver, "kirkify-result", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(
                send,
                context.getString(R.string.share_result_chooser_title),
            )
            if (context !is Activity) {
                chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
