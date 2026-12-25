package com.khataglass.offline.data.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Manages receipt photo attachments in app-private storage (`filesDir/receipts/`).
 * Compresses images (max 1600px, JPEG 80%) and caches decoded thumbnails in a small LruCache
 * to stay fast and memory-safe on low-end Android devices.
 */
class ReceiptStorage(private val context: Context) {

    val receiptsDir: File by lazy {
        File(context.filesDir, RECEIPTS_FOLDER).apply { if (!exists()) mkdirs() }
    }

    val cameraCacheDir: File by lazy {
        File(context.cacheDir, "camera").apply { if (!exists()) mkdirs() }
    }

    // Small bounded cache (~6 MB max) for crisp scrolling without OOM on 2GB RAM phones
    private val maxCacheBytes = (Runtime.getRuntime().maxMemory() / 16L)
        .toInt()
        .coerceIn(2 * 1024 * 1024, 8 * 1024 * 1024)

    private val thumbnailCache = object : LruCache<String, Bitmap>(maxCacheBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    fun getReceiptFile(fileName: String): File? {
        val safe = sanitizeFileName(fileName) ?: return null
        val file = File(receiptsDir, safe)
        return if (file.exists() && file.canonicalPath.startsWith(receiptsDir.canonicalPath)) {
            file
        } else {
            null
        }
    }

    fun createTempCameraFile(): File {
        return File(cameraCacheDir, "capture_${UUID.randomUUID()}.jpg")
    }

    suspend fun importFromUri(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val fileName = "rcpt_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
            val target = File(receiptsDir, fileName)

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION, MAX_DIMENSION)
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@runCatching null

            val oriented = applyExifOrientation(uri, decoded)
            val finalBitmap = scaleDownIfNeeded(oriented, MAX_DIMENSION)

            FileOutputStream(target).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
            }

            if (finalBitmap !== oriented) finalBitmap.recycle()
            if (oriented !== decoded) oriented.recycle()
            decoded.recycle()

            fileName
        }.getOrNull()
    }

    suspend fun importFromFile(sourceFile: File): String? = withContext(Dispatchers.IO) {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return@withContext null
        val result = importFromUri(Uri.fromFile(sourceFile))
        runCatching { sourceFile.delete() }
        result
    }

    suspend fun loadThumbnail(fileName: String, reqSizePx: Int = 220): Bitmap? = withContext(Dispatchers.IO) {
        val safe = sanitizeFileName(fileName) ?: return@withContext null
        val cacheKey = "${safe}_$reqSizePx"
        thumbnailCache.get(cacheKey)?.let { return@withContext it }

        val file = getReceiptFile(safe) ?: return@withContext null
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqSizePx, reqSizePx)
                inPreferredConfig = Bitmap.Config.RGB_565 // Half memory footprint for thumbnails
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.also { bmp ->
                thumbnailCache.put(cacheKey, bmp)
            }
        }.getOrNull()
    }

    suspend fun loadFullImage(fileName: String, maxDimPx: Int = 1800): Bitmap? = withContext(Dispatchers.IO) {
        val file = getReceiptFile(fileName) ?: return@withContext null
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
            val opts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimPx, maxDimPx)
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    fun deleteReceipt(fileName: String) {
        val safe = sanitizeFileName(fileName) ?: return
        runCatching {
            File(receiptsDir, safe).delete()
            // Remove matching cache entries
            val snapshot = thumbnailCache.snapshot()
            snapshot.keys.filter { it.startsWith("${safe}_") }.forEach { thumbnailCache.remove(it) }
        }
    }

    fun clearAllReceipts() {
        thumbnailCache.evictAll()
        receiptsDir.listFiles()?.forEach { runCatching { it.delete() } }
    }

    fun listAllReceiptFiles(): List<File> {
        return receiptsDir.listFiles()?.filter { it.isFile }.orEmpty()
    }

    fun totalStorageBytes(): Long {
        return listAllReceiptFiles().sumOf { it.length() }
    }

    private fun applyExifOrientation(uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val w = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val h = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, w, h, true)
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    companion object {
        const val RECEIPTS_FOLDER = "receipts"
        private const val MAX_DIMENSION = 1600
        private const val JPEG_QUALITY = 80

        fun sanitizeFileName(raw: String): String? {
            if (raw.contains("..") || raw.contains('\u0000')) return null
            val trimmed = raw.trim().removePrefix("receipts/")
            if (trimmed.contains('/') || trimmed.contains('\\')) return null
            if (trimmed.isEmpty() || trimmed == ".") return null
            if (!SAFE_NAME_REGEX.matches(trimmed)) return null
            return trimmed
        }

        private val SAFE_NAME_REGEX = Regex("^[A-Za-z0-9._-]+$")
    }
}
