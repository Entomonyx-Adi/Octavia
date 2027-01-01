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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Saves repository and release files from GitHub to this device with the token, so private ones work too. Runs outside any
 * screen, so moving around Octavia doesn't stop it. Android 10 and newer save straight to Downloads;
 * older versions ask where, which keeps Octavia free of the storage permission.
 */
object Downloads {
    /** [progress] is 0..1, or null while the size isn't known. */
    data class Item(val id: Int, val name: String, val progress: Float? = null)

    /** True where files go to Downloads without asking. */
    val direct get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val jobs = HashMap<Int, Job>()
    private var nextId = 0
    private val _active = MutableStateFlow<List<Item>>(emptyList())
    val active: StateFlow<List<Item>> = _active

    /** Starts saving [url] as [name]. [to] is the place picked on Android 9 and older. Main thread only. */
    fun start(context: Context, gh: GitHub, url: String, name: String, to: Uri? = null) {
        val app = context.applicationContext
        val id = nextId++
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                withContext(Dispatchers.IO) { save(app, gh, url, safeFileName(name), to, id) }
                Toast.makeText(app, if (to == null) "Saved $name to Downloads" else "Saved $name", Toast.LENGTH_LONG).show()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(app, "Couldn't save $name. ${friendly(e)}", Toast.LENGTH_LONG).show()
            } finally {
                jobs.remove(id)
                _active.update { l -> l.filter { it.id != id } }
            }
        }
        jobs[id] = job
        _active.update { it + Item(id, name) }
        job.start()
    }

    fun cancel(id: Int) {
        jobs[id]?.cancel()
        _active.update { l -> l.filter { it.id != id } }
    }

    /** On sign-out: nothing more may be fetched with the old token. */
    fun cancelAll() = jobs.keys.toList().forEach(::cancel)

    private suspend fun save(context: Context, gh: GitHub, url: String, name: String, to: Uri?, id: Int) {
        val resolver = context.contentResolver
        val target = to ?: create(context, name)
        try {
            val out = resolver.openOutputStream(target) ?: throw GitHubException(0, "The file couldn't be created.")
            var shown = -1
            out.use { stream ->
                gh.download(url, stream) { done, total ->
                    val percent = if (total > 0) (done * 100 / total).toInt().coerceAtMost(100) else -1
                    if (percent != shown) {
                        shown = percent
                        _active.update { l -> l.map { if (it.id == id) it.copy(progress = if (percent < 0) null else percent / 100f) else it } }
                    }
                }
            }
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
