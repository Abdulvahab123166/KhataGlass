package com.khataglass.offline.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khataglass.offline.R
import com.khataglass.offline.data.db.TransactionType
import com.khataglass.offline.data.model.CashbookEntry
import com.khataglass.offline.data.model.ReportPeriod
import com.khataglass.offline.data.pdf.PdfReportGenerator
import com.khataglass.offline.domain.MoneyUtils
import com.khataglass.offline.domain.TimeUtils
import com.khataglass.offline.ui.theme.GlassCard
import com.khataglass.offline.ui.theme.GlassIcons
import com.khataglass.offline.ui.theme.GlassPrimaryButton
import com.khataglass.offline.ui.theme.GlassSegmentedControl
import com.khataglass.offline.ui.theme.KhataTheme
import com.khataglass.offline.ui.theme.tabular
import com.khataglass.offline.ui.viewmodel.ReportsUiState
import com.khataglass.offline.ui.viewmodel.SharedIntents
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

@Composable
fun ReportsScreen(
    uiState: ReportsUiState,
    bookName: String,
    pdfGenerator: PdfReportGenerator,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onOpenLedger: (Long) -> Unit
) {
    val c = KhataTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isExporting by remember { mutableStateOf(false) }
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val file = pendingSaveFile
        if (uri != null && file != null) {
            scope.launch {
                pdfGenerator.copyFileToUri(file, uri).onSuccess {
                    Toast.makeText(context, R.string.pdf_saved_success, Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(context, R.string.pdf_error, Toast.LENGTH_SHORT).show()
                }
            }
        }
        pendingSaveFile = null
    }

    val periodLabels = listOf(
        stringResource(R.string.period_today),
        stringResource(R.string.period_week),
        stringResource(R.string.period_month),
        stringResource(R.string.period_all)
    )
    val periodList = listOf(
        ReportPeriod.TODAY,
        ReportPeriod.THIS_WEEK,
        ReportPeriod.THIS_MONTH,
        ReportPeriod.ALL_TIME
    )
    val selectedPeriodIdx = periodList.indexOf(uiState.period).coerceAtLeast(0)
    val activePeriodLabel = periodLabels[selectedPeriodIdx]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Text(
            text = stringResource(R.string.nav_reports),
            style = MaterialTheme.typography.headlineMedium,
            color = c.inkPrimary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 112.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Combined Overview Card with crisp Canvas balance ratio bar
            item(key = "overview") {
                val rec = uiState.combinedSummary.totalReceivablePaise
                val pay = uiState.combinedSummary.totalPayablePaise
                val net = uiState.combinedSummary.netBalancePaise
                val total = (rec + pay).coerceAtLeast(1L)
                val recFraction = if (rec + pay == 0L) 0.5f else (rec.toDouble() / total.toDouble()).toFloat()

                GlassCard(
                    strong = true,
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.overall_position),
                            style = MaterialTheme.typography.labelLarge,
                            color = c.inkSecondary
                        )
                        Spacer(Modifier.height(6.dp))
                        val netColor = when {
                            net > 0L -> c.gave
                            net < 0L -> c.got
                            else -> c.inkPrimary
                        }
                        Text(
                            text = MoneyUtils.formatRupees(abs(net)),
                            style = MaterialTheme.typography.displayLarge.tabular().copy(fontSize = 30.sp),
                            color = netColor
                        )
                        Text(
                            text = when {
                                net > 0L -> stringResource(R.string.net_receivable_hint)
                                net < 0L -> stringResource(R.string.net_payable_hint)
                                else -> stringResource(R.string.settled)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.inkTertiary
                        )

                        Spacer(Modifier.height(16.dp))
                        // Ratio bar
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                        ) {
                            val w = size.width
                            val h = size.height
                            val gap = 4.dp.toPx()
                            val r = CornerRadius(h / 2f, h / 2f)
                            if (rec + pay == 0L) {
                                drawRoundRect(color = c.neutralBadge, size = size, cornerRadius = r)
                            } else {
                                val leftW = ((w - gap) * recFraction).coerceAtLeast(0f)
                                val rightW = (w - gap - leftW).coerceAtLeast(0f)
                                if (leftW > 0f) {
                                    drawRoundRect(
                                        color = c.gave,
                                        topLeft = Offset.Zero,
                                        size = Size(leftW, h),
                                        cornerRadius = r
                                    )
                                }
                                if (rightW > 0f) {
                                    drawRoundRect(
                                        color = c.got,
                                        topLeft = Offset(leftW + gap, 0f),
                                        size = Size(rightW, h),
                                        cornerRadius = r
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(c.gave))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.total_receivable),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.inkTertiary
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = MoneyUtils.formatRupees(rec),
                                    style = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.Bold),
                                    color = c.gave
                                )
                            }
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(c.got))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.total_payable),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.inkTertiary
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = MoneyUtils.formatRupees(pay),
                                    style = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.Bold),
                                    color = c.got
                                )
                            }
                        }
                    }
                }
            }

            // Customers & Suppliers mini breakdown
            item(key = "breakdown") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BreakdownMiniCard(
                        title = stringResource(R.string.tab_customers),
                        count = uiState.customerSummary.partyCount,
                        receivablePaise = uiState.customerSummary.totalReceivablePaise,
                        payablePaise = uiState.customerSummary.totalPayablePaise,
                        modifier = Modifier.weight(1f)
                    )
                    BreakdownMiniCard(
                        title = stringResource(R.string.tab_suppliers),
                        count = uiState.supplierSummary.partyCount,
                        receivablePaise = uiState.supplierSummary.totalReceivablePaise,
                        payablePaise = uiState.supplierSummary.totalPayablePaise,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Export PDF buttons
            item(key = "pdf_exports") {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = stringResource(R.string.export_pdf_reports),
                            style = MaterialTheme.typography.titleMedium,
                            color = c.inkPrimary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassPrimaryButton(
                                text = stringResource(R.string.summary_pdf),
                                icon = GlassIcons.Pdf,
                                enabled = !isExporting,
                                height = 46.dp,
                                onClick = {
                                    isExporting = true
                                    scope.launch {
                                        runCatching {
                                            pdfGenerator.generateBusinessSummary(bookName, uiState.allParties)
                                        }.onSuccess { file ->
                                            SharedIntents.openPdf(context, file)
                                        }.onFailure {
                                            Toast.makeText(context, R.string.pdf_error, Toast.LENGTH_SHORT).show()
                                        }
                                        isExporting = false
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            GlassPrimaryButton(
                                text = stringResource(R.string.save_pdf),
                                icon = GlassIcons.Download,
                                containerColor = c.got,
                                enabled = !isExporting,
                                height = 46.dp,
                                onClick = {
                                    isExporting = true
                                    scope.launch {
                                        runCatching {
                                            pdfGenerator.generateBusinessSummary(bookName, uiState.allParties)
                                        }.onSuccess { file ->
                                            pendingSaveFile = file
                                            saveLauncher.launch(file.name)
                                        }.onFailure {
                                            Toast.makeText(context, R.string.pdf_error, Toast.LENGTH_SHORT).show()
                                        }
                                        isExporting = false
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Cashbook section header + period selector
            item(key = "cashbook_header") {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.cashbook),
                            style = MaterialTheme.typography.titleLarge,
                            color = c.inkPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.accentSoft)
                                .clickable(enabled = !isExporting) {
                                    isExporting = true
                                    scope.launch {
                                        runCatching {
                                            pdfGenerator.generateCashbookReport(
                                                bookName,
                                                activePeriodLabel,
                                                uiState.cashbookEntries
                                            )
                                        }.onSuccess { file ->
                                            SharedIntents.openPdf(context, file)
                                        }.onFailure {
                                            Toast.makeText(context, R.string.pdf_error, Toast.LENGTH_SHORT).show()
                                        }
                                        isExporting = false
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = GlassIcons.Pdf,
                                contentDescription = null,
                                tint = c.accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.cashbook_pdf),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = c.accent
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    GlassSegmentedControl(
                        options = periodLabels,
                        selectedIndex = selectedPeriodIdx,
                        onSelect = { onSelectPeriod(periodList[it]) }
                    )
                    Spacer(Modifier.height(10.dp))
                    GlassCard(
                        shape = RoundedCornerShape(18.dp),
                        elevation = 2.dp,
                        contentPadding = PaddingValues(14.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = stringResource(R.string.you_gave_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkTertiary
                                )
                                Text(
                                    text = MoneyUtils.formatRupees(uiState.periodGavePaise),
                                    style = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.Bold),
                                    color = c.gave
                                )
                            }
                            Box(Modifier.width(1.dp).height(34.dp).background(c.glassDivider))
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = stringResource(R.string.you_got_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = c.inkTertiary
                                )
                                Text(
                                    text = MoneyUtils.formatRupees(uiState.periodGotPaise),
                                    style = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.Bold),
                                    color = c.got
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.cashbookEntries.isEmpty()) {
                item(key = "no_cashbook") {
                    GlassCard(
                        shape = RoundedCornerShape(18.dp),
                        elevation = 0.dp,
                        contentPadding = PaddingValues(vertical = 28.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Text(
                                text = stringResource(R.string.no_transactions_period),
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.inkTertiary
                            )
                        }
                    }
                }
            } else {
                items(
                    items = uiState.cashbookEntries.take(80),
                    key = { "cb_${it.transaction.id}" }
                ) { entry ->
                    CashbookRow(
                        entry = entry,
                        onClick = { onOpenLedger(entry.transaction.partyId) }
                    )
                }
            }
        }
    }
}

@Composable
private fun BreakdownMiniCard(
    title: String,
    count: Int,
    receivablePaise: Long,
    payablePaise: Long,
    modifier: Modifier = Modifier
) {
    val c = KhataTheme.colors
    GlassCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        elevation = 2.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column {
            Text(
                text = "$title ($count)",
                style = MaterialTheme.typography.labelLarge,
                color = c.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = MoneyUtils.formatRupees(receivablePaise),
                style = MaterialTheme.typography.labelLarge.tabular().copy(fontWeight = FontWeight.Bold),
                color = c.gave,
                maxLines = 1
            )
            Text(
                text = stringResource(R.string.you_will_get),
                style = MaterialTheme.typography.labelSmall,
                color = c.inkTertiary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = MoneyUtils.formatRupees(payablePaise),
                style = MaterialTheme.typography.labelLarge.tabular().copy(fontWeight = FontWeight.Bold),
                color = c.got,
                maxLines = 1
            )
            Text(
                text = stringResource(R.string.you_will_give),
                style = MaterialTheme.typography.labelSmall,
                color = c.inkTertiary
            )
        }
    }
}

@Composable
private fun CashbookRow(entry: CashbookEntry, onClick: () -> Unit) {
    val c = KhataTheme.colors
    val tx = entry.transaction
    val isGave = tx.type == TransactionType.GAVE
    val color = if (isGave) c.gave else c.got

    GlassCard(
        shape = RoundedCornerShape(16.dp),
        elevation = 0.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(if (isGave) c.gaveSoft else c.gotSoft),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isGave) GlassIcons.ArrowUpRight else GlassIcons.ArrowDownLeft,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.partyName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = c.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(TimeUtils.formatDateTime(tx.timestampMillis))
                        if (tx.note.isNotBlank()) {
                            append(" • ")
                            append(tx.note)
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = c.inkTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = MoneyUtils.formatRupees(tx.amountPaise),
                style = MaterialTheme.typography.titleMedium.tabular().copy(fontWeight = FontWeight.Bold),
                color = color
            )
        }
    }
}

