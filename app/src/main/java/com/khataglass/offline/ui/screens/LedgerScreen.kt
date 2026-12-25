package com.khataglass.offline.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khataglass.offline.R
import com.khataglass.offline.data.db.PartyType
import com.khataglass.offline.data.db.TransactionEntity
import com.khataglass.offline.data.db.TransactionType
import com.khataglass.offline.data.model.TransactionWithBalance
import com.khataglass.offline.data.pdf.PdfReportGenerator
import com.khataglass.offline.data.repository.ReceiptStorage
import com.khataglass.offline.domain.LedgerCalculator
import com.khataglass.offline.domain.MoneyUtils
import com.khataglass.offline.domain.TimeUtils
import com.khataglass.offline.ui.components.FullScreenReceiptDialog
import com.khataglass.offline.ui.components.PartyEditorSheet
import com.khataglass.offline.ui.components.TransactionEditorSheet
import com.khataglass.offline.ui.theme.GlassAvatar
import com.khataglass.offline.ui.theme.GlassCard
import com.khataglass.offline.ui.theme.GlassIconButton
import com.khataglass.offline.ui.theme.GlassIcons
import com.khataglass.offline.ui.theme.GlassPrimaryButton
import com.khataglass.offline.ui.theme.KhataTheme
import com.khataglass.offline.ui.theme.LocalReceiptImage
import com.khataglass.offline.ui.theme.tabular
import com.khataglass.offline.ui.viewmodel.LedgerUiState
import com.khataglass.offline.ui.viewmodel.SharedIntents
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

@Composable
fun LedgerScreen(
    uiState: LedgerUiState,
    bookName: String,
    receiptStorage: ReceiptStorage,
    pdfGenerator: PdfReportGenerator,
    onBack: () -> Unit,
    onSaveTransaction: (txId: Long, type: TransactionType, amountPaise: Long, note: String, receiptFileName: String?, timestampMillis: Long) -> Unit,
    onDeleteTransaction: (Long) -> Unit,
    onUpdateParty: (String, String, PartyType, String, String, Long?) -> Unit,
    onDeleteParty: () -> Unit,
    onUpdateDueDate: (Long?) -> Unit
) {
    val c = KhataTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val party = uiState.party
    var editorInitialType by remember { mutableStateOf<TransactionType?>(null) }
    var editingTx by remember { mutableStateOf<TransactionEntity?>(null) }
    var showPartyEditor by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }
    var viewingReceipt by remember { mutableStateOf<String?>(null) }
    var pendingPdfToSave by remember { mutableStateOf<File?>(null) }
    var isGeneratingPdf by remember { mutableStateOf(false) }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val pdfFile = pendingPdfToSave
        if (uri != null && pdfFile != null) {
            scope.launch {
                pdfGenerator.copyFileToUri(pdfFile, uri).onSuccess {
                    Toast.makeText(context, R.string.pdf_saved_success, Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, R.string.pdf_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
        pendingPdfToSave = null
    }

    val net = uiState.netBalancePaise
    val balanceLabel = when {
        net > 0L -> stringResource(R.string.you_will_get)
        net < 0L -> stringResource(R.string.you_will_give)
        else -> stringResource(R.string.settled)
    }
    val balanceColor = when {
        net > 0L -> c.gave
        net < 0L -> c.got
        else -> c.inkTertiary
    }

    // Group entries by date label for clean chronological sections
    val groupedEntries = remember(uiState.entries) {
        uiState.entries.groupBy { TimeUtils.startOfDayMillis(it.transaction.timestampMillis) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Top Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = GlassIcons.ArrowBack,
                    contentDescription = stringResource(R.string.back),
                    onClick = onBack,
                    size = 40.dp
                )
                Spacer(Modifier.width(10.dp))
                if (party != null) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showPartyEditor = true }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassAvatar(
                            initials = LedgerCalculator.extractInitials(party.name),
                            seed = party.name,
                            size = 40.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = party.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = c.inkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Spacer(Modifier.width(6.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(c.accentSoft)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = if (party.type == PartyType.CUSTOMER) {
                                            stringResource(R.string.customer)
                                        } else {
                                            stringResource(R.string.supplier)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.accent
                                    )
                                }
                            }
                            Text(
                                text = stringResource(R.string.tap_to_edit_details),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.inkTertiary
                            )
                        }
                    }
                    if (party.phone.isNotBlank()) {
                        Spacer(Modifier.width(6.dp))
                        GlassIconButton(
                            icon = GlassIcons.Phone,
                            contentDescription = stringResource(R.string.call),
                            tint = c.accent,
                            onClick = { SharedIntents.dialPhone(context, party.phone) },
                            size = 40.dp
                        )
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
            }

            if (party != null) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 4.dp,
                        bottom = 112.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Net Balance Banner Card
                    item(key = "balance_card") {
                        GlassCard(
                            strong = true,
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 18.dp, vertical = 16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = balanceLabel,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = c.inkSecondary
                                    )
                                    Text(
                                        text = MoneyUtils.formatRupees(abs(net)),
                                        style = MaterialTheme.typography.headlineMedium.tabular().copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 26.sp
                                        ),
                                        color = balanceColor
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(c.glassDivider)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showDueDatePicker = true }
                                        .padding(horizontal = 18.dp, vertical = 11.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = GlassIcons.Bell,
                                            contentDescription = null,
                                            tint = if (party.dueDateMillis != null) c.accent else c.inkTertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = if (party.dueDateMillis != null) {
                                                "${stringResource(R.string.collection_date)}: ${TimeUtils.formatShortDate(party.dueDateMillis)}"
                                            } else {
                                                stringResource(R.string.set_collection_reminder)
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = c.inkPrimary
                                        )
                                    }
                                    Text(
                                        text = if (party.dueDateMillis != null) {
                                            stringResource(R.string.clear)
                                        } else {
                                            stringResource(R.string.add)
                                        },
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = c.accent,
                                        modifier = Modifier.clickable {
                                            if (party.dueDateMillis != null) onUpdateDueDate(null)
                                            else showDueDatePicker = true
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Action Pills: PDF Report | Share | SMS
                    item(key = "actions_row") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LedgerActionPill(
                                icon = GlassIcons.Pdf,
                                label = stringResource(R.string.report_pdf),
                                enabled = !isGeneratingPdf,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    isGeneratingPdf = true
                                    scope.launch {
                                        runCatching {
                                            val chronological = uiState.entries.asReversed()
                                            pdfGenerator.generatePartyStatement(bookName, party, chronological)
                                        }.onSuccess { file ->
                                            SharedIntents.openPdf(context, file)
                                        }.onFailure {
                                            Toast.makeText(context, R.string.pdf_error, Toast.LENGTH_SHORT).show()
                                        }
                                        isGeneratingPdf = false
                                    }
                                }
                            )
                            LedgerActionPill(
                                icon = GlassIcons.Download,
                                label = stringResource(R.string.save_pdf),
                                enabled = !isGeneratingPdf,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    isGeneratingPdf = true
                                    scope.launch {
                                        runCatching {
                                            val chronological = uiState.entries.asReversed()
                                            pdfGenerator.generatePartyStatement(bookName, party, chronological)
                                        }.onSuccess { file ->
                                            pendingPdfToSave = file
                                            savePdfLauncher.launch(file.name)
                                        }.onFailure {
                                            Toast.makeText(context, R.string.pdf_error, Toast.LENGTH_SHORT).show()
                                        }
                                        isGeneratingPdf = false
                                    }
                                }
                            )
                            LedgerActionPill(
                                icon = GlassIcons.Share,
                                label = stringResource(R.string.reminder),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    SharedIntents.shareReminderText(context, bookName, party, net)
                                }
                            )
                            LedgerActionPill(
                                icon = GlassIcons.Message,
                                label = stringResource(R.string.sms),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    SharedIntents.openSms(context, bookName, party, net)
                                }
                            )
                        }
                    }

                    // Table column headers
                    item(key = "col_header") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.col_entries),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.inkTertiary,
                                modifier = Modifier.weight(1.4f)
                            )
                            Text(
                                text = stringResource(R.string.you_gave_label),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.gave,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.8f)
                            )
                            Text(
                                text = stringResource(R.string.you_got_label),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.got,
                                textAlign = TextAlign.End,
                                modifier = Modifier.weight(0.8f)
                            )
                        }
                    }

                    if (uiState.entries.isEmpty()) {
                        item(key = "empty_ledger") {
                            GlassCard(
                                shape = RoundedCornerShape(22.dp),
                                contentPadding = PaddingValues(vertical = 36.dp, horizontal = 24.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = GlassIcons.Receipt,
                                        contentDescription = null,
                                        tint = c.inkTertiary,
                                        modifier = Modifier.size(34.dp)
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.no_transactions_yet),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = c.inkPrimary
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.empty_ledger_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = c.inkTertiary,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    } else {
                        groupedEntries.forEach { (dayStartMillis, dayEntries) ->
                            item(key = "day_$dayStartMillis") {
                                val days = TimeUtils.daysAgo(dayStartMillis)
                                val label = when {
                                    days == 0 -> "${TimeUtils.formatShortDate(dayStartMillis)} • ${stringResource(R.string.time_today)}"
                                    days == 1 -> "${TimeUtils.formatShortDate(dayStartMillis)} • ${stringResource(R.string.time_yesterday)}"
                                    else -> "${TimeUtils.formatShortDate(dayStartMillis)} • ${stringResource(R.string.time_days_ago, days)}"
                                }
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                        color = c.inkSecondary,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(c.neutralBadge)
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            items(
                                items = dayEntries,
                                key = { it.transaction.id }
                            ) { row ->
                                TransactionGlassRow(
                                    row = row,
                                    receiptStorage = receiptStorage,
                                    onClick = { editingTx = row.transaction },
                                    onReceiptClick = { file -> viewingReceipt = file }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sticky frosted bottom bar: YOU GAVE ₹ | YOU GOT ₹
        if (party != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(c.glassSurfaceStrong)
                    .border(
                        width = 0.75.dp,
                        color = c.glassDivider,
                        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassPrimaryButton(
                        text = stringResource(R.string.you_gave_cta),
                        containerColor = c.gave,
                        onClick = {
                            editingTx = null
                            editorInitialType = TransactionType.GAVE
                        },
                        modifier = Modifier.weight(1f)
                    )
                    GlassPrimaryButton(
                        text = stringResource(R.string.you_got_cta),
                        containerColor = c.got,
                        onClick = {
                            editingTx = null
                            editorInitialType = TransactionType.GOT
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (editorInitialType != null || editingTx != null) {
        TransactionEditorSheet(
            receiptStorage = receiptStorage,
            currentNetBalancePaise = net,
            initialType = editorInitialType ?: editingTx?.type ?: TransactionType.GAVE,
            existingTransaction = editingTx,
            onSave = { type, amountPaise, note, receiptFileName, timestamp ->
                onSaveTransaction(
                    editingTx?.id ?: 0L,
                    type,
                    amountPaise,
                    note,
                    receiptFileName,
                    timestamp
                )
            },
            onDelete = editingTx?.let { tx ->
                { onDeleteTransaction(tx.id) }
            },
            onDismiss = {
                editorInitialType = null
                editingTx = null
            }
        )
    }

    if (showPartyEditor && party != null) {
        PartyEditorSheet(
            existingParty = party,
            onSave = onUpdateParty,
            onDelete = onDeleteParty,
            onDismiss = { showPartyEditor = false }
        )
    }

    if (showDueDatePicker && party != null) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = party.dueDateMillis?.let { TimeUtils.localDateToUtcPickerMillis(it) }
                ?: TimeUtils.localDateToUtcPickerMillis(System.currentTimeMillis())
        )
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utc ->
                        onUpdateDueDate(TimeUtils.combineDateAndTime(utc, 9, 0))
                    }
                    showDueDatePicker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        ) {
            DatePicker(state = state)
        }
    }

    viewingReceipt?.let { file ->
        FullScreenReceiptDialog(
            receiptStorage = receiptStorage,
            fileName = file,
            onDismiss = { viewingReceipt = null }
        )
    }
}

@Composable
private fun LedgerActionPill(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val c = KhataTheme.colors
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        elevation = 2.dp,
        contentPadding = PaddingValues(vertical = 10.dp, horizontal = 4.dp),
        onClick = if (enabled) onClick else null
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (enabled) c.accent else c.inkTertiary,
                modifier = Modifier.size(19.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = c.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TransactionGlassRow(
    row: TransactionWithBalance,
    receiptStorage: ReceiptStorage,
    onClick: () -> Unit,
    onReceiptClick: (String) -> Unit
) {
    val c = KhataTheme.colors
    val tx = row.transaction
    val bal = row.runningBalancePaise
    val balBg = when {
        bal > 0L -> c.gaveSoft
        bal < 0L -> c.gotSoft
        else -> c.neutralBadge
    }
    val balFg = when {
        bal > 0L -> c.gave
        bal < 0L -> c.got
        else -> c.inkTertiary
    }

    GlassCard(
        shape = RoundedCornerShape(18.dp),
        elevation = 2.dp,
        contentPadding = PaddingValues(0.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1.4f)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Text(
                    text = TimeUtils.formatDateTime(tx.timestampMillis),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = c.inkSecondary,
                    maxLines = 1
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(balBg)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "${stringResource(R.string.bal_prefix)} ${MoneyUtils.formatRupees(abs(bal))}",
                        style = MaterialTheme.typography.labelSmall.tabular().copy(fontWeight = FontWeight.SemiBold),
                        color = balFg,
                        maxLines = 1
                    )
                }
                if (tx.note.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = tx.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkPrimary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                tx.receiptFileName?.let { file ->
                    Spacer(Modifier.height(8.dp))
                    LocalReceiptImage(
                        receiptStorage = receiptStorage,
                        fileName = file,
                        contentDescription = stringResource(R.string.receipt_preview),
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(9.dp))
                            .border(1.dp, c.glassDivider, RoundedCornerShape(9.dp))
                            .clickable { onReceiptClick(file) }
                    )
                }
            }

            // YOU GAVE column
            Box(
                modifier = Modifier
                    .weight(0.8f)
                    .background(if (tx.type == TransactionType.GAVE) c.gaveSoft else Color.Transparent)
                    .padding(horizontal = 8.dp, vertical = 22.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (tx.type == TransactionType.GAVE) {
                    Text(
                        text = MoneyUtils.formatRupees(tx.amountPaise),
                        style = MaterialTheme.typography.titleMedium.tabular().copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        ),
                        color = c.gave,
                        maxLines = 1
                    )
                }
            }

            // YOU GOT column
            Box(
                modifier = Modifier
                    .weight(0.8f)
                    .background(if (tx.type == TransactionType.GOT) c.gotSoft else Color.Transparent)
                    .padding(horizontal = 8.dp, vertical = 22.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (tx.type == TransactionType.GOT) {
                    Text(
                        text = MoneyUtils.formatRupees(tx.amountPaise),
                        style = MaterialTheme.typography.titleMedium.tabular().copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        ),
                        color = c.got,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
