package com.khataglass.offline.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.khataglass.offline.R
import com.khataglass.offline.data.db.PartyEntity
import com.khataglass.offline.domain.MoneyUtils
import java.io.File
import kotlin.math.abs

/**
 * 100% offline Android system intents (share sheet, dialer, SMS, PDF viewer).
 */
object SharedIntents {

    fun openPdf(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val viewIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/pdf")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(viewIntent, context.getString(R.string.open_pdf))
        runCatching { context.startActivity(chooser) }.onFailure {
            // Fallback to share sheet if no PDF viewer installed
            sharePdf(context, file)
        }
    }

    fun sharePdf(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, context.getString(R.string.share_pdf))
        runCatching { context.startActivity(chooser) }.onFailure {
            Toast.makeText(context, R.string.error_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    fun shareReceiptImage(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.share_receipt)))
        }.onFailure {
            Toast.makeText(context, R.string.error_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    fun buildReminderMessage(context: Context, bookName: String, party: PartyEntity, balancePaise: Long): String {
        val amountStr = MoneyUtils.formatRupees(abs(balancePaise))
        val book = bookName.ifBlank { context.getString(R.string.app_name) }
        return when {
            balancePaise > 0L -> context.getString(R.string.reminder_msg_get, party.name, amountStr, book)
            balancePaise < 0L -> context.getString(R.string.reminder_msg_give, party.name, amountStr, book)
            else -> context.getString(R.string.reminder_msg_settled, party.name, book)
        }
    }

    fun shareReminderText(context: Context, bookName: String, party: PartyEntity, balancePaise: Long) {
        val msg = buildReminderMessage(context, bookName, party, balancePaise)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, msg)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.send_reminder)))
        }.onFailure {
            Toast.makeText(context, R.string.error_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    fun openSms(context: Context, bookName: String, party: PartyEntity, balancePaise: Long) {
        if (party.phone.isBlank()) {
            shareReminderText(context, bookName, party, balancePaise)
            return
        }
        val msg = buildReminderMessage(context, bookName, party, balancePaise)
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("smsto:${Uri.encode(party.phone)}")
            putExtra("sms_body", msg)
        }
        runCatching { context.startActivity(intent) }.onFailure {
            shareReminderText(context, bookName, party, balancePaise)
        }
    }

    fun dialPhone(context: Context, phone: String) {
        if (phone.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}"))
        runCatching { context.startActivity(intent) }.onFailure {
            Toast.makeText(context, R.string.error_no_app, Toast.LENGTH_SHORT).show()
        }
    }
}
