package io.github.faiqunnabil.fleureau.platform

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import java.io.IOException

private const val QUALITY = 95

/** Adds a picture to the gallery, in an album named after the app. Older phones would need a storage permission. */
@RequiresApi(Build.VERSION_CODES.Q)
@Throws(IOException::class)
fun Context.saveToGallery(picture: Bitmap, name: String): Uri {
    val details = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "$name.jpg")
        put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Fleureau")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val uri = contentResolver.insert(collection, details) ?: throw IOException("The gallery took no new picture")
    try {
        val written = contentResolver.openOutputStream(uri)?.use {
            picture.compress(Bitmap.CompressFormat.JPEG, QUALITY, it)
        }
        if (written != true) throw IOException("The picture could not be written")
        contentResolver.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    } catch (e: IOException) {
        contentResolver.delete(uri, null, null)
        throw e
    }
    return uri
}
