package com.crowleysimon.files.data

import android.content.ClipData
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import com.crowleysimon.files.provider.DocumentIds

/** Builds the caller-facing result for the custom document picker. */
object PickerDelivery {
    fun uris(paths: List<String>, authority: String): List<Uri> =
        paths.map { path -> DocumentsContract.buildDocumentUri(authority, DocumentIds.encode(path)) }

    fun resultIntent(
        action: String?,
        uris: List<Uri>,
        contentResolver: ContentResolver,
    ): Intent {
        val result = Intent().addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (action == Intent.ACTION_OPEN_DOCUMENT) {
            result.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        val first = uris.firstOrNull() ?: return result
        result.data = first
        val clip = ClipData.newUri(contentResolver, "Files", first)
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        result.clipData = clip
        return result
    }

    fun resultIntent(
        action: String?,
        paths: List<String>,
        authority: String,
        contentResolver: ContentResolver,
    ): Intent = resultIntent(action, uris(paths, authority), contentResolver)
}
