package com.example.kmandelbrot

import android.content.ContentResolver
import android.content.ContentValues
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/** Folder under the shared storage root where images are saved. */
const val IMAGE_FOLDER = "Pictures/KMandelbrot"

private const val LOG_TAG = "ImageSaver"
private const val PNG_MIME_TYPE = "image/png"

/** PNG is lossless, so the quality is ignored, but it must be in 0..100. */
private const val PNG_QUALITY = 100

/**
 * Writes [bitmap] as a PNG named [fileName] to [IMAGE_FOLDER] through MediaStore, on Dispatchers.IO.
 * Returns the name MediaStore gave the file ("name (1).png" when the name is taken), or null if saving
 * failed, in which case the unfinished entry is deleted. [bitmap] must not change while it is saved.
 */
suspend fun savePngToPictures(contentResolver: ContentResolver, bitmap: Bitmap, fileName: String): String? =
    withContext(Dispatchers.IO) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, PNG_MIME_TYPE)
            put(MediaStore.Images.Media.RELATIVE_PATH, IMAGE_FOLDER)
            // Hidden from other apps until it is completely written.
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = contentResolver.insert(collection, values) ?: return@withContext null
        try {
            val written = contentResolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it)
            }
            if (written != true) throw IOException("could not write $uri")
            val published = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            contentResolver.update(uri, published, null, null)
            savedDisplayName(contentResolver, uri) ?: fileName
        } catch (e: IOException) {
            Log.w(LOG_TAG, "Could not save $fileName", e)
            contentResolver.delete(uri, null, null)
            null
        }
    }

/** The file name MediaStore stored for [uri]. */
private fun savedDisplayName(contentResolver: ContentResolver, uri: Uri): String? =
    contentResolver.query(uri, arrayOf(MediaStore.Images.Media.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
