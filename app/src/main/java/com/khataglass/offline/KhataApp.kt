package com.khataglass.offline

import android.app.Application
import com.khataglass.offline.data.db.KhataDatabase
import com.khataglass.offline.data.pdf.PdfReportGenerator
import com.khataglass.offline.data.repository.BackupManager
import com.khataglass.offline.data.repository.KhataRepository
import com.khataglass.offline.data.repository.PreferencesManager
import com.khataglass.offline.data.repository.ReceiptStorage
import com.khataglass.offline.data.repository.SecurityManager

/**
 * Zero-reflection manual dependency container for instant cold startup on low-end phones.
 */
class KhataApp : Application() {
    val database: KhataDatabase by lazy { KhataDatabase.getInstance(this) }
    val receiptStorage: ReceiptStorage by lazy { ReceiptStorage(this) }
    val preferences: PreferencesManager by lazy { PreferencesManager(this) }
    val security: SecurityManager by lazy { SecurityManager(this) }
    val repository: KhataRepository by lazy { KhataRepository(database, receiptStorage) }
    val pdfGenerator: PdfReportGenerator by lazy { PdfReportGenerator(this) }
    val backupManager: BackupManager by lazy {
        BackupManager(this, repository, receiptStorage, preferences)
    }
}
