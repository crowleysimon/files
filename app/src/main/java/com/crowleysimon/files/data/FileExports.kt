package com.crowleysimon.files.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import com.crowleysimon.files.di.IoDispatcher
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

@Singleton
class FileExports @Inject constructor(
    @ApplicationContext private val context: Context,
    private val roots: StorageRootPolicy,
    @IoDispatcher private val io: CoroutineDispatcher,
) {
    /** Grant only a disposable cache export, not a raw shared-storage path. */
    suspend fun uriFor(source: File): Uri = withContext(io) {
        val checked = roots.contain(source)
        if (!checked.isFile) throw IllegalArgumentException("Not a regular file")
        val directory = File(context.cacheDir, "exports").apply {
            if (!mkdirs() && !isDirectory) throw IllegalStateException("Export directory unavailable")
        }
        val output = File(directory, UUID.randomUUID().toString())
        val pending = File(directory, ".${UUID.randomUUID()}.pending")
        try {
            checked.inputStream().buffered().use { input ->
                pending.outputStream().buffered().use { outputStream ->
                    input.copyTo(outputStream)
                    outputStream.flush()
                }
            }
            if (!pending.renameTo(output)) throw IllegalStateException("Export failed")
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", output)
        } finally {
            pending.delete()
        }
    }
}
