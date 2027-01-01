package com.adishura.octavia.data

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri

/** Largest power-of-two step that still leaves the short side at least [target] pixels. Pure. */
fun sampleSizeFor(width: Int, height: Int, target: Int): Int {
    var s = 1
    while (minOf(width, height) / (s * 2) >= target) s *= 2
    return s
}

// ---- Cover photo: kept on this phone only (GitHub has no cover photos) ----

/** Width × height of the saved cover photo: wide, like a banner (8:3). */
const val COVER_W = 1600
const val COVER_H = 600

/** The centred part of a width × height picture with the cover's 8:3 shape: left, top, w, h. Pure. */
fun centreCover(width: Int, height: Int): IntArray {
    val wantH = width * COVER_H / COVER_W
    return if (wantH <= height) intArrayOf(0, (height - wantH) / 2, width, wantH)
    else { val w = height * COVER_W / COVER_H; intArrayOf((width - w) / 2, 0, w, height) }
}

/** Degrees to turn and whether to mirror for an EXIF orientation value (1 to 8). Pure. */
fun exifTurn(orientation: Int): Pair<Int, Boolean> = when (orientation) {
    2 -> 0 to true
    3 -> 180 to false
    4 -> 180 to true
    5 -> 90 to true
    6 -> 90 to false
    7 -> 270 to true
    8 -> 270 to false
    else -> 0 to false
}

/** Cameras store portrait photos sideways with a note saying how to turn them; this turns them. */
@android.annotation.SuppressLint("ExifInterface") // the built-in one is enough here and adds no library
private fun upright(resolver: ContentResolver, uri: Uri, photo: Bitmap): Bitmap {
    val orientation = runCatching {
        resolver.openInputStream(uri)?.use {
            android.media.ExifInterface(it).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1)
        }
    }.getOrNull() ?: 1
    val (degrees, mirror) = exifTurn(orientation)
    if (degrees == 0 && !mirror) return photo
    val m = android.graphics.Matrix().apply { if (mirror) postScale(-1f, 1f); postRotate(degrees.toFloat()) }
    return Bitmap.createBitmap(photo, 0, 0, photo.width, photo.height, m, true)
}

/** Crops a photo to the cover shape, shrinks it to [COVER_W] × [COVER_H] and saves it as [dest]. */
fun saveCover(resolver: ContentResolver, uri: Uri, dest: java.io.File) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IllegalArgumentException("That file isn't a picture Octavia can read.")
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, COVER_H) }
    val photo = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        ?: throw IllegalArgumentException("That file isn't a picture Octavia can read.")
    val full = upright(resolver, uri, photo)
    val (x, y, w, h) = centreCover(full.width, full.height).let { listOf(it[0], it[1], it[2], it[3]) }
    val out = Bitmap.createScaledBitmap(Bitmap.createBitmap(full, x, y, w, h), COVER_W, COVER_H, true)
    val tmp = java.io.File(dest.parentFile, dest.name + ".tmp")
    tmp.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    if (!tmp.renameTo(dest)) { tmp.copyTo(dest, overwrite = true); tmp.delete() }
}
