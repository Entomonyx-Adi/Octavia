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

/** Crops a photo to the cover shape, shrinks it to [COVER_W] × [COVER_H] and saves it as [dest]. */
fun saveCover(resolver: ContentResolver, uri: Uri, dest: java.io.File) {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IllegalArgumentException("That file isn't a picture Octavia can read.")
    val opts = BitmapFactory.Options().apply { inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, COVER_H) }
    val full = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        ?: throw IllegalArgumentException("That file isn't a picture Octavia can read.")
    val (x, y, w, h) = centreCover(full.width, full.height).let { listOf(it[0], it[1], it[2], it[3]) }
    val out = Bitmap.createScaledBitmap(Bitmap.createBitmap(full, x, y, w, h), COVER_W, COVER_H, true)
    val tmp = java.io.File(dest.parentFile, dest.name + ".tmp")
    tmp.outputStream().use { out.compress(Bitmap.CompressFormat.JPEG, 88, it) }
    if (!tmp.renameTo(dest)) { tmp.copyTo(dest, overwrite = true); tmp.delete() }
}
