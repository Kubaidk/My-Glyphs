package io.github.kubaidk.myglyphs.library

import android.content.Context
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads/writes documents the user picked with the system file picker or shares. Takes the uri as a
 * String so ViewModels stay free of android.net.Uri and can be unit-tested on the JVM.
 */
interface DocumentIo {
    suspend fun readText(uri: String): String
    suspend fun writeText(uri: String, text: String)

    /** Stores [text] as a temporary file other apps can be given access to. @return its uri */
    suspend fun createShareable(fileName: String, text: String): String
}

class ContentResolverDocumentIo @Inject constructor(
    @ApplicationContext private val context: Context,
) : DocumentIo {

    override suspend fun readText(uri: String): String = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openInputStream(uri.toUri())
            ?: throw IOException("Cannot open $uri")
        stream.use {
            val bytes = it.readNBytes(MAX_FILE_BYTES + 1)
            if (bytes.size > MAX_FILE_BYTES) throw IOException("File is larger than $MAX_FILE_BYTES bytes")
            bytes.decodeToString()
        }
    }

    override suspend fun writeText(uri: String, text: String) = withContext(Dispatchers.IO) {
        val stream = context.contentResolver.openOutputStream(uri.toUri(), "wt")
            ?: throw IOException("Cannot write $uri")
        stream.use { it.write(text.encodeToByteArray()) }
    }

    override suspend fun createShareable(fileName: String, text: String): String = withContext(Dispatchers.IO) {
        // In the cache, so the system cleans it up. The folder is listed in res/xml/file_paths.xml.
        val folder = File(context.cacheDir, "shared").apply { mkdirs() }
        val file = File(folder, fileName).apply { writeText(text) }
        FileProvider.getUriForFile(context, "${context.packageName}.files", file).toString()
    }

    private companion object {
        /** Generous for an animation (~1 MB ≈ 4000 frames); protects against picking huge files. */
        const val MAX_FILE_BYTES = 8 * 1024 * 1024
    }
}
