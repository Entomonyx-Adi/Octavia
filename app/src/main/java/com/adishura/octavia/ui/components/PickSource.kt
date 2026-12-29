package com.adishura.octavia.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/** Opens either the gallery (photos and videos) or the file manager, for picking several items. */
class PickSource(private val photos: () -> Unit, private val files: () -> Unit) {
    fun photos() = photos.invoke()
    fun files() = files.invoke()
}

@Composable
fun rememberPickSource(onPicked: (List<Uri>) -> Unit): PickSource {
    // Android's photo picker: the gallery, with no storage permission needed.
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { if (it.isNotEmpty()) onPicked(it) }
    val documents = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { if (it.isNotEmpty()) onPicked(it) }
    return PickSource(
        photos = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
        files = { documents.launch(arrayOf("*/*")) },
    )
}

/** The small "Photos and videos / Files" menu shown under an Upload or Attach button. */
@Composable
fun PickSourceMenu(expanded: Boolean, onDismiss: () -> Unit, source: PickSource) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Photos and videos") },
            leadingIcon = { Icon(OctaviaIcons.Photos, null) },
            onClick = { onDismiss(); source.photos() },
        )
        DropdownMenuItem(
            text = { Text("Files") },
            leadingIcon = { Icon(OctaviaIcons.Folder, null) },
            onClick = { onDismiss(); source.files() },
        )
    }
}
