package com.kubrobe.orbi.data.receipts

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Receipt photos live in Orbi's private storage (not the gallery, not visible to other apps) and are
 * shrunk to about 300 KB. Re-encoding drops location and camera data from the photo. Only the file
 * name is stored in the database, and every name is validated before it is turned into a path.
 */
class ReceiptStore(private val context: Context) {
    private val dir: File get() = File(context.filesDir, "receipts").also { it.mkdirs() }

    /** A new empty cache file for the camera app to write into, and the URI to hand to it. */
    fun newCameraTarget(): Uri {
        val folder = File(context.cacheDir, "camera").also { it.mkdirs() }
        val file = File(folder, "capture.jpg")
        file.delete()
        return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    }

    /** Shrinks the picked or captured image and stores it. Returns the stored file name, or null on failure. */
    suspend fun save(source: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decode(source) ?: return@runCatching null
            val bytes = compress(bitmap)
            val name = UUID.randomUUID().toString() + ".jpg"
            File(dir, name).writeBytes(bytes)
            File(context.cacheDir, "camera/capture.jpg").delete()
            name
        }.getOrNull()
    }

    suspend fun load(name: String): Bitmap? = withContext(Dispatchers.IO) {
        val file = fileFor(name) ?: return@withContext null
        runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull()
    }

    fun delete(name: String) {
        fileFor(name)?.delete()
    }

    /** Receipts of expenses that no longer exist are removed (kept until now so Undo still works). */
    suspend fun cleanOrphans(referenced: Set<String>) = withContext(Dispatchers.IO) {
        val cutoff = System.currentTimeMillis() - ONE_DAY
        dir.listFiles()?.forEach { f ->
            if (f.name !in referenced && f.lastModified() < cutoff) f.delete()
        }
    }

    /** All stored receipt files, for backups. */
    fun files(): List<File> = dir.listFiles()?.filter { isValidName(it.name) }.orEmpty()

    fun fileFor(name: String): File? = if (isValidName(name)) File(dir, name) else null

    /** Writes already-compressed bytes under a validated name (restoring a backup). */
    fun restore(name: String, bytes: ByteArray): Boolean {
        val file = fileFor(name) ?: return false
        file.writeBytes(bytes)
        return true
    }

    private fun decode(source: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(source)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE * 2) sample *= 2
        val raw = resolver.openInputStream(source)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val rotation = resolver.openInputStream(source)?.use { stream ->
            when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        val scale = MAX_SIDE.toFloat() / maxOf(raw.width, raw.height)
        val matrix = Matrix().apply {
            if (scale < 1f) postScale(scale, scale)
            if (rotation != 0f) postRotate(rotation)
        }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    }

    private fun compress(bitmap: Bitmap): ByteArray {
        var quality = 85
        var out: ByteArray
        do {
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            out = stream.toByteArray()
            quality -= 10
        } while (out.size > TARGET_BYTES && quality >= 35)
        return out
    }

    companion object {
        private const val MAX_SIDE = 1600
        private const val TARGET_BYTES = 300 * 1024
        private const val ONE_DAY = 24L * 60 * 60 * 1000
        private val NAME = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.jpg$")

        /** Only names this store created are accepted, so a name can never point outside the receipts folder. */
        fun isValidName(name: String): Boolean = NAME.matches(name)
    }
}
