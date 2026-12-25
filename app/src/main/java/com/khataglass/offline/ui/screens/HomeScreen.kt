package com.khataglass.offline.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.khataglass.offline.R
import com.khataglass.offline.data.db.PartyType
import com.khataglass.offline.data.model.BalanceFilter
import com.khataglass.offline.data.model.PartyWithBalance
import com.khataglass.offline.data.model.SortOrder
import com.khataglass.offline.domain.LedgerCalculator
import com.khataglass.offline.domain.MoneyUtils
import com.khataglass.offline.domain.TimeUtils
import com.khataglass.offline.ui.components.FilterBottomSheet
import com.khataglass.offline.ui.components.PartyEditorSheet
import com.khataglass.offline.ui.theme.GlassAvatar
import com.khataglass.offline.ui.theme.GlassCard
import com.khataglass.offline.ui.theme.GlassIconButton
import com.khataglass.offline.ui.theme.GlassIcons
import com.khataglass.offline.ui.theme.GlassSegmentedControl
import com.khataglass.offline.ui.theme.KhataTheme
import com.khataglass.offline.ui.theme.tabular
import com.khataglass.offline.ui.viewmodel.HomeUiState
import com.khataglass.offline.ui.viewmodel.SharedIntents
import kotlin.math.abs

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    bookName: String,
    isPinEnabled: Boolean,
    onSelectTab: (PartyType) -> Unit,
    onSearchChange: (String) -> Unit,
    onApplyFilter: (BalanceFilter, SortOrder) -> Unit,
    onResetFilter: () -> Unit,
    onAddParty: (String, String, PartyType, String, String, Long?) -> Unit,
    onOpenLedger: (Long) -> Unit,
    onOpenReports: () -> Unit,
    onOpenSettings: () -> Unit,
    onLockNow: (() -> Unit)? = null
) {
    val c = KhataTheme.colors
    val context = LocalContext.current
    var showAddSheet by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val displayBookName = bookName.ifBlank { stringResource(R.string.default_book_name) }
    val hasActiveFilter = uiState.balanceFilter != BalanceFilter.ALL || uiState.sortOrder != SortOrder.LATEST

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Minimalist frosted header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(c.accentSoft)
                        .border(1.dp, c.accent.copy(alpha = 0.25f), RoundedCornerShape(13.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = GlassIcons.Book,
                        contentDescription = null,
                        tint = c.accent,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayBookName,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = c.inkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.offline_private_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = c.inkTertiary,
                        maxLines = 1
                    )
                }
                if (isPinEnabled && onLockNow != null) {
                    GlassIconButton(
                        icon = GlassIcons.Lock,
                        contentDescription = stringResource(R.string.lock_now),
                        size = 38.dp,
                        tint = c.inkSecondary,
                        onClick = onLockNow
                    )
                    Spacer(Modifier.width(8.dp))
                }
                GlassIconButton(
                    icon = GlassIcons.Sliders,
                    contentDescription = stringResource(R.string.nav_settings),
                    size = 38.dp,
                    tint = c.inkSecondary,
                    onClick = onOpenSettings
                )
            }

            // Sliding segmented tabs: Customers | Suppliers
            Box(modifier = Modifier.padding(horizontal = 18.dp)) {
                GlassSegmentedControl(
                    options = listOf(
                        "${stringResource(R.string.tab_customers)} (${uiState.customersCount})",
                        "${stringResource(R.string.tab_suppliers)} (${uiState.suppliersCount})"
                    ),
                    selectedIndex = if (uiState.selectedTab == PartyType.CUSTOMER) 0 else 1,
                    onSelect = { idx ->
                        onSelectTab(if (idx == 0) PartyType.CUSTOMER else PartyType.SUPPLIER)
                    }
                )
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 2.dp,
                    bottom = 168.dp // clearance for floating Add pill + bottom nav capsule
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Dashboard Totals Frosted Card
                item(key = "summary_card") {
                    GlassCard(
                        strong = true,
                        shape = RoundedCornerShape(24.dp),
                        contentPadding = PaddingValues(0.dp)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = stringResource(R.string.you_will_give),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.inkSecondary
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = MoneyUtils.formatRupees(uiState.summary.totalPayablePaise),
                                        style = MaterialTheme.typography.titleLarge.tabular().copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp
                                        ),
                                        color = c.got,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(42.dp)
                                        .background(c.glassDivider)
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = stringResource(R.string.you_will_get),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = c.inkSecondary
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = MoneyUtils.formatRupees(uiState.summary.totalReceivablePaise),
                                        style = MaterialTheme.typography.titleLarge.tabular().copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp
                                        ),
                                        color = c.gave,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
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
                                    .clickable(onClick = onOpenReports)
                                    .padding(vertical = 11.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = GlassIcons.Pdf,
                                    contentDescription = null,
                                    tint = c.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = stringResource(R.string.view_reports),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.accent
                                )
                            }
                        }
                    }
                }

                // Search & Filter Bar
                item(key = "search_bar") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassCard(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp),
                            elevation = 4.dp,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = GlassIcons.Search,
                                    contentDescription = null,
                                    tint = c.inkTertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Box(modifier = Modifier.weight(1f)) {
                                    if (uiState.searchQuery.isEmpty()) {
                                        Text(
                                            text = if (uiState.selectedTab == PartyType.CUSTOMER) {
                                                stringResource(R.string.search_customer)
                                            } else {
                                                stringResource(R.string.search_supplier)
                                            },
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = c.inkTertiary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    BasicTextField(
                                        value = uiState.searchQuery,
                                        onValueChange = onSearchChange,
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.inkPrimary),
                                        cursorBrush = SolidColor(c.accent),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (uiState.searchQuery.isNotEmpty()) {
                                    Icon(
                                        imageVector = GlassIcons.Close,
                                        contentDescription = stringResource(R.string.clear),
                                        tint = c.inkTertiary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clickable { onSearchChange("") }
                                    )
                                }
                            }
                        }

                        GlassCard(
                            shape = RoundedCornerShape(16.dp),
                            elevation = 4.dp,
                            tint = if (hasActiveFilter) c.accentSoft else null,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            onClick = { showFilterSheet = true }
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = GlassIcons.Filter,
                                    contentDescription = stringResource(R.string.filters_and_sort),
                                    tint = if (hasActiveFilter) c.accent else c.inkPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.filters),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (hasActiveFilter) c.accent else c.inkPrimary
                                )
                            }
                        }
                    }
                }

                // Party List or Empty State
                if (uiState.parties.isEmpty() && !uiState.isLoading) {
                    item(key = "empty_state") {
                        GlassCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 20.dp),
                            shape = RoundedCornerShape(24.dp),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 34.dp)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(62.dp)
                                        .clip(CircleShape)
                                        .background(c.accentSoft),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = GlassIcons.UserPlus,
                                        contentDescription = null,
                                        tint = c.accent,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    text = if (uiState.searchQuery.isNotBlank() || hasActiveFilter) {
                                        stringResource(R.string.no_matches_found)
                                    } else if (uiState.selectedTab == PartyType.CUSTOMER) {
                                        stringResource(R.string.empty_customers_title)
                                    } else {
                                        stringResource(R.string.empty_suppliers_title)
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = c.inkPrimary
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = if (uiState.searchQuery.isNotBlank() || hasActiveFilter) {
                                        stringResource(R.string.try_clearing_filters)
                                    } else {
                                        stringResource(R.string.empty_parties_subtitle)
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.inkTertiary
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = uiState.parties,
                        key = { it.party.id }
                    ) { item ->
                        PartyGlassRow(
                            item = item,
                            onClick = { onOpenLedger(item.party.id) },
                            onRemindClick = {
                                SharedIntents.shareReminderText(
                                    context,
                                    displayBookName,
                                    item.party,
                                    item.balancePaise
                                )
                            }
                        )
                    }
                }
            }
        }

        // Floating frosted pill CTA above bottom nav
        AnimatedVisibility(
            visible = true,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 22.dp, bottom = 94.dp)
        ) {
            val shape = RoundedCornerShape(24.dp)
            Row(
                modifier = Modifier
                    .shadow(14.dp, shape, ambientColor = c.accent.copy(alpha = 0.4f), spotColor = c.accent.copy(alpha = 0.3f))
                    .clip(shape)
                    .background(c.accent)
                    .border(1.dp, Color.White.copy(alpha = 0.3f), shape)
                    .clickable { showAddSheet = true }
                    .padding(horizontal = 18.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = GlassIcons.UserPlus,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (uiState.selectedTab == PartyType.CUSTOMER) {
                        stringResource(R.string.add_customer)
                    } else {
                        stringResource(R.string.add_supplier)
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
            }
        }
    }

    if (showAddSheet) {
        PartyEditorSheet(
            defaultType = uiState.selectedTab,
            onSave = { name, phone, type, address, note, dueDate ->
                onAddParty(name, phone, type, address, note, dueDate)
            },
            onDismiss = { showAddSheet = false }
        )
    }

    if (showFilterSheet) {
        FilterBottomSheet(
            currentFilter = uiState.balanceFilter,
            currentSort = uiState.sortOrder,
            onApply = onApplyFilter,
            onReset = onResetFilter,
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
private fun PartyGlassRow(
    item: PartyWithBalance,
    onClick: () -> Unit,
    onRemindClick: () -> Unit
) {
    val c = KhataTheme.colors
    val balance = item.balancePaise
    val amountColor = when {
        balance > 0L -> c.gave
        balance < 0L -> c.got
        else -> c.inkTertiary
    }
    val statusText = when {
        balance > 0L -> stringResource(R.string.you_will_get)
        balance < 0L -> stringResource(R.string.you_will_give)
        else -> stringResource(R.string.settled)
    }

    val days = TimeUtils.daysAgo(item.lastActivityMillis)
    val ageText = when {
        days == 0 -> stringResource(R.string.time_today)
        days == 1 -> stringResource(R.string.time_yesterday)
        days < 7 -> stringResource(R.string.time_days_ago, days)
        days < 30 -> stringResource(R.string.time_weeks_ago, days / 7)
        else -> TimeUtils.formatShortDate(item.lastActivityMillis)
    }

    GlassCard(
        shape = RoundedCornerShape(20.dp),
        elevation = 4.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassAvatar(
                initials = LedgerCalculator.extractInitials(item.party.name),
                seed = item.party.name,
                size = 44.dp
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.party.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = c.inkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = ageText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkTertiary
                    )
                    item.party.dueDateMillis?.let { due ->
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.accentSoft)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = TimeUtils.formatShortDate(due),
                                style = MaterialTheme.typography.labelSmall,
                                color = c.accent
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = MoneyUtils.formatRupees(abs(balance)),
                    style = MaterialTheme.typography.titleMedium.tabular().copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = amountColor,
                    maxLines = 1
                )
                Spacer(Modifier.height(2.dp))
                if (balance > 0L) {
                    Text(
                        text = "${stringResource(R.string.remind)} ›",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = c.accent,
                        modifier = Modifier.clickable(onClick = onRemindClick)
                    )
                } else {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = amountColor.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
