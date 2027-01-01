package com.adishura.octavia.data

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Saves repository and release files from GitHub to this device with the token, so private ones work too. Runs outside any
 * screen, so moving around Octavia doesn't stop it. Android 10 and newer save straight to Downloads;
 * older versions ask where, which keeps Octavia free of the storage permission.
 */
object Downloads {
    /** True where files go to Downloads without asking. */
    val direct get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Starts saving [url] as [name]. [to] is the place picked on Android 9 and older. Main thread only. */
    fun start(context: Context, gh: GitHub, url: String, name: String, to: Uri? = null) {
        val app = context.applicationContext
        var id = 0
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                Transfers.begin(id)
                withContext(Dispatchers.IO) { save(app, gh, url, safeFileName(name), to, id) }
                Transfers.finish(id)
                Toast.makeText(app, if (to == null) "Saved $name to Downloads" else "Saved $name", Toast.LENGTH_LONG).show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Transfers.finish(id, friendly(e))
                Toast.makeText(app, "Couldn't save $name. ${friendly(e)}", Toast.LENGTH_LONG).show()
            }
        }
        id = Transfers.add(Transfers.Kind.Download, name, if (to == null) "To Downloads" else "To the folder you picked", -1) { job.cancel() }
        job.start()
    }

    private suspend fun save(context: Context, gh: GitHub, url: String, name: String, to: Uri?, id: Int) {
        val resolver = context.contentResolver
        val target = to ?: create(context, name)
        try {
            val out = resolver.openOutputStream(target) ?: throw GitHubException(0, "The file couldn't be created.")
            out.use { stream -> gh.download(url, stream) { done, total -> Transfers.progress(id, done, total) } }
            if (to == null) finish(context, target)
        } catch (e: Throwable) {
            // Never leave half a file behind, whether it failed or was cancelled.
            runCatching {
                if (to == null) resolver.delete(target, null, null) else DocumentsContract.deleteDocument(resolver, target)
            }
            throw e
        }
    }

    @SuppressLint("InlinedApi", "NewApi") // only reached when [direct]
    private fun create(context: Context, name: String): Uri {
        if (!direct) throw IOException("No place to save was picked")
        // A type that doesn't match the ending would make Android add a second one ("Main.kt.txt").
        val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, type ?: "application/octet-stream")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        return context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw GitHubException(0, "The file couldn't be created in Downloads.")
    }

    @SuppressLint("InlinedApi")
    private fun finish(context: Context, uri: Uri) {
        context.contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
    }
}
