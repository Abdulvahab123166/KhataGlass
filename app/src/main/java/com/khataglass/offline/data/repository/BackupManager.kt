package com.khataglass.offline.data.repository

import android.content.Context
import android.net.Uri
import com.khataglass.offline.BuildConfig
import com.khataglass.offline.data.model.BackupPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Offline ZIP backup and restore manager including receipt image attachments.
 * Uses Android Storage Access Framework URIs (zero broad storage permissions required).
 * Includes SHA-256 integrity checks and Zip Slip path-traversal protection.
 */
class BackupManager(
    private val context: Context,
    private val repository: KhataRepository,
    private val receiptStorage: ReceiptStorage,
    private val preferences: PreferencesManager
) {
    /**
     * Exports complete local database + referenced receipts into the destination SAF URI.
     */
    suspend fun exportBackup(destUri: Uri): Result<BackupPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val parties = repository.getAllPartiesOnce()
            val transactions = repository.getAllTransactionsOnce()
            val bookName = preferences.bookName.value
            val createdAt = System.currentTimeMillis()

            val dataJson = BackupSerializer.serializeData(
                BackupSerializer.Payload(
                    parties = parties,
                    transactions = transactions,
                    bookName = bookName
                )
            )
            val dataBytes = dataJson.toByteArray(Charsets.UTF_8)
            val dataSha = BackupSerializer.sha256Hex(dataBytes)

            val receiptFiles = transactions
                .mapNotNull { it.receiptFileName }
                .distinct()
                .mapNotNull { name -> receiptStorage.getReceiptFile(name)?.let { name to it } }

            val metadata = BackupSerializer.Metadata(
                schemaVersion = BackupSerializer.SCHEMA_VERSION,
                appVersion = BuildConfig.VERSION_NAME,
                createdAtMillis = createdAt,
                bookName = bookName,
                partyCount = parties.size,
                transactionCount = transactions.size,
                receiptCount = receiptFiles.size,
                dataSha256 = dataSha
            )
            val metaBytes = BackupSerializer.serializeMetadata(metadata).toByteArray(Charsets.UTF_8)

            val outStream = context.contentResolver.openOutputStream(destUri)
                ?: error("Cannot open destination file for writing")

            outStream.use { rawOut ->
                ZipOutputStream(rawOut.buffered()).use { zos ->
                    zos.putNextEntry(ZipEntry(BackupSerializer.META_ENTRY_NAME))
                    zos.write(metaBytes)
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry(BackupSerializer.DATA_ENTRY_NAME))
                    zos.write(dataBytes)
                    zos.closeEntry()

                    for ((name, file) in receiptFiles) {
                        zos.putNextEntry(ZipEntry("${BackupSerializer.RECEIPTS_PREFIX}$name"))
                        FileInputStream(file).use { fis -> fis.copyTo(zos) }
                        zos.closeEntry()
                    }
                }
            }

            preferences.setLastBackupMillis(createdAt)
            BackupPreview(
                createdAtMillis = createdAt,
                bookName = bookName,
                partyCount = parties.size,
                transactionCount = transactions.size,
                receiptCount = receiptFiles.size,
                schemaVersion = BackupSerializer.SCHEMA_VERSION,
                checksumValid = true
            )
        }
    }

    /**
     * Validates and previews a backup file without modifying existing data.
     */
    suspend fun inspectBackup(sourceUri: Uri): Result<BackupPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val inStream = context.contentResolver.openInputStream(sourceUri)
                ?: error("Cannot open backup file")

            var metaBytes: ByteArray? = null
            var dataBytes: ByteArray? = null
            var receiptCount = 0

            inStream.use { rawIn ->
                ZipInputStream(rawIn.buffered()).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        val name = entry.name
                        if (!entry.isDirectory) {
                            when {
                                name == BackupSerializer.META_ENTRY_NAME -> {
                                    metaBytes = readLimited(zis, MAX_JSON_BYTES)
                                }
                                name == BackupSerializer.DATA_ENTRY_NAME -> {
                                    dataBytes = readLimited(zis, MAX_JSON_BYTES)
                                }
                                name.startsWith(BackupSerializer.RECEIPTS_PREFIX) -> {
                                    val fileName = name.removePrefix(BackupSerializer.RECEIPTS_PREFIX)
                                    if (ReceiptStorage.sanitizeFileName(fileName) != null) {
                                        receiptCount++
                                    }
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }

            val data = dataBytes ?: error("Invalid backup: missing data.json")
            val payload = BackupSerializer.deserializeData(String(data, Charsets.UTF_8))

            val meta = metaBytes?.let {
                runCatching { BackupSerializer.deserializeMetadata(String(it, Charsets.UTF_8)) }.getOrNull()
            }

            val actualHash = BackupSerializer.sha256Hex(data)
            val checksumValid = meta == null || meta.dataSha256.isEmpty() || meta.dataSha256 == actualHash

            BackupPreview(
                createdAtMillis = meta?.createdAtMillis ?: System.currentTimeMillis(),
                bookName = meta?.bookName?.ifBlank { payload.bookName } ?: payload.bookName,
                partyCount = payload.parties.size,
                transactionCount = payload.transactions.size,
                receiptCount = receiptCount,
                schemaVersion = meta?.schemaVersion ?: BackupSerializer.SCHEMA_VERSION,
                checksumValid = checksumValid
            )
        }
    }

    /**
     * Restores all parties, transactions, and receipt attachments atomically from a backup archive.
     */
    suspend fun restoreBackup(sourceUri: Uri): Result<BackupPreview> = withContext(Dispatchers.IO) {
        runCatching {
            val stagingDir = File(context.cacheDir, "restore_staging_${System.currentTimeMillis()}")
            stagingDir.mkdirs()

            try {
                val inStream = context.contentResolver.openInputStream(sourceUri)
                    ?: error("Cannot open backup file")

                var metaBytes: ByteArray? = null
                var dataBytes: ByteArray? = null
                val extractedReceipts = ArrayList<String>()

                inStream.use { rawIn ->
                    ZipInputStream(rawIn.buffered()).use { zis ->
                        var entry = zis.nextEntry
                        while (entry != null) {
                            val name = entry.name
                            if (!entry.isDirectory) {
                                when {
                                    name == BackupSerializer.META_ENTRY_NAME -> {
                                        metaBytes = readLimited(zis, MAX_JSON_BYTES)
                                    }
                                    name == BackupSerializer.DATA_ENTRY_NAME -> {
                                        dataBytes = readLimited(zis, MAX_JSON_BYTES)
                                    }
                                    name.startsWith(BackupSerializer.RECEIPTS_PREFIX) -> {
                                        val rawName = name.removePrefix(BackupSerializer.RECEIPTS_PREFIX)
                                        val safeName = ReceiptStorage.sanitizeFileName(rawName)
                                        if (safeName != null) {
                                            val dest = File(stagingDir, safeName)
                                            if (dest.canonicalPath.startsWith(stagingDir.canonicalPath)) {
                                                writeLimited(zis, dest, MAX_RECEIPT_BYTES)
                                                extractedReceipts.add(safeName)
                                            }
                                        }
                                    }
                                }
                            }
                            zis.closeEntry()
                            entry = zis.nextEntry
                        }
                    }
                }

                val data = dataBytes ?: error("Invalid backup archive: missing data.json")
                val meta = metaBytes?.let {
                    runCatching { BackupSerializer.deserializeMetadata(String(it, Charsets.UTF_8)) }.getOrNull()
                }
                if (meta != null && meta.dataSha256.isNotEmpty()) {
                    val actualHash = BackupSerializer.sha256Hex(data)
                    if (actualHash != meta.dataSha256) {
                        error("Backup checksum mismatch: file may be corrupted")
                    }
                }

                val payload = BackupSerializer.deserializeData(String(data, Charsets.UTF_8))

                // Replace receipts cleanly after payload deserialization succeeds
                receiptStorage.clearAllReceipts()
                for (name in extractedReceipts) {
                    val src = File(stagingDir, name)
                    val dst = File(receiptStorage.receiptsDir, name)
                    FileInputStream(src).use { input ->
                        FileOutputStream(dst).use { output ->
                            input.copyTo(output)
                        }
                    }
                }

                // Atomically swap Room database contents
                repository.replaceAllData(payload.parties, payload.transactions)

                if (payload.bookName.isNotBlank()) {
                    preferences.setBookName(payload.bookName)
                }

                BackupPreview(
                    createdAtMillis = meta?.createdAtMillis ?: System.currentTimeMillis(),
                    bookName = payload.bookName,
                    partyCount = payload.parties.size,
                    transactionCount = payload.transactions.size,
                    receiptCount = extractedReceipts.size,
                    schemaVersion = meta?.schemaVersion ?: BackupSerializer.SCHEMA_VERSION,
                    checksumValid = true
                )
            } finally {
                stagingDir.deleteRecursively()
            }
        }
    }

    private fun readLimited(zis: ZipInputStream, maxBytes: Int): ByteArray {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = zis.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) error("Backup entry exceeds safety size limit")
            baos.write(buf, 0, read)
        }
        return baos.toByteArray()
    }

    private fun writeLimited(zis: ZipInputStream, target: File, maxBytes: Long) {
        val buf = ByteArray(8192)
        var total = 0L
        FileOutputStream(target).use { fos ->
            while (true) {
                val read = zis.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) error("Receipt attachment exceeds safety size limit")
                fos.write(buf, 0, read)
            }
        }
    }

    companion object {
        private const val MAX_JSON_BYTES = 50 * 1024 * 1024 // 50 MB max JSON payload
        private const val MAX_RECEIPT_BYTES = 25L * 1024 * 1024 // 25 MB max per image
    }
}
