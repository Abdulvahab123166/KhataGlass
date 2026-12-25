package com.khataglass.offline.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.khataglass.offline.R
import com.khataglass.offline.data.db.PartyEntity
import com.khataglass.offline.data.db.PartyType
import com.khataglass.offline.data.db.TransactionEntity
import com.khataglass.offline.data.db.TransactionType
import com.khataglass.offline.data.model.BalanceFilter
import com.khataglass.offline.data.model.SortOrder
import com.khataglass.offline.data.repository.ReceiptStorage
import com.khataglass.offline.domain.LedgerCalculator
import com.khataglass.offline.domain.MoneyUtils
import com.khataglass.offline.domain.TimeUtils
import com.khataglass.offline.ui.theme.GlassCard
import com.khataglass.offline.ui.theme.GlassIconButton
import com.khataglass.offline.ui.theme.GlassIcons
import com.khataglass.offline.ui.theme.GlassPrimaryButton
import com.khataglass.offline.ui.theme.GlassSegmentedControl
import com.khataglass.offline.ui.theme.KhataTheme
import com.khataglass.offline.ui.theme.LocalReceiptImage
import com.khataglass.offline.ui.theme.tabular
import com.khataglass.offline.ui.viewmodel.SharedIntents
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

@Composable
fun glassTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = KhataTheme.colors.accent,
    unfocusedBorderColor = KhataTheme.colors.glassDivider,
    focusedLabelColor = KhataTheme.colors.accent,
    unfocusedLabelColor = KhataTheme.colors.inkTertiary,
    focusedTextColor = KhataTheme.colors.inkPrimary,
    unfocusedTextColor = KhataTheme.colors.inkPrimary,
    cursorColor = KhataTheme.colors.accent,
    focusedContainerColor = KhataTheme.colors.glassSurfaceSubtle,
    unfocusedContainerColor = KhataTheme.colors.glassSurfaceSubtle
)

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmText: String,
    destructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = KhataTheme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (c.isDark) Color(0xFF151E2E) else Color.White,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = c.inkPrimary
            )
        },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = c.inkSecondary
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = confirmText,
                    color = if (destructive) c.gave else c.accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(R.string.cancel),
                    color = c.inkSecondary
                )
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

@Composable
fun FullScreenReceiptDialog(
    receiptStorage: ReceiptStorage,
    fileName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xEE05070B))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = newScale
                        if (newScale > 1f) {
                            offsetX += pan.x
                            offsetY += pan.y
                        } else {
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                }
        ) {
            LocalReceiptImage(
                receiptStorage = receiptStorage,
                fileName = fileName,
                fullSize = true,
                contentDescription = stringResource(R.string.receipt_preview),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offsetX
                        translationY = offsetY
                    }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassIconButton(
                    icon = GlassIcons.Close,
                    contentDescription = stringResource(R.string.close),
                    tint = Color.White,
                    containerTint = Color(0x66000000),
                    onClick = onDismiss
                )
                GlassIconButton(
                    icon = GlassIcons.Share,
                    contentDescription = stringResource(R.string.share_receipt),
                    tint = Color.White,
                    containerTint = Color(0x66000000),
                    onClick = {
                        receiptStorage.getReceiptFile(fileName)?.let {
                            SharedIntents.shareReceiptImage(context, it)
                        }
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheet(
    currentFilter: BalanceFilter,
    currentSort: SortOrder,
    onApply: (BalanceFilter, SortOrder) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val c = KhataTheme.colors
    var selectedFilter by remember { mutableStateOf(currentFilter) }
    var selectedSort by remember { mutableStateOf(currentSort) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (c.isDark) Color(0xFF121A2A) else Color(0xFFF7F9FD),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.filters_and_sort),
                    style = MaterialTheme.typography.titleLarge,
                    color = c.inkPrimary
                )
                TextButton(onClick = {
                    selectedFilter = BalanceFilter.ALL
                    selectedSort = SortOrder.LATEST
                    onReset()
                    onDismiss()
                }) {
                    Text(stringResource(R.string.reset), color = c.accent)
                }
            }

            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.filter_by_balance),
                style = MaterialTheme.typography.labelLarge,
                color = c.inkSecondary
            )
            Spacer(Modifier.height(8.dp))

            val filterItems = listOf(
                BalanceFilter.ALL to stringResource(R.string.filter_all),
                BalanceFilter.YOU_WILL_GET to stringResource(R.string.you_will_get),
                BalanceFilter.YOU_WILL_GIVE to stringResource(R.string.you_will_give),
                BalanceFilter.SETTLED to stringResource(R.string.settled)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                filterItems.forEach { (filter, label) ->
                    GlassFilterChip(
                        label = label,
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter }
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = stringResource(R.string.sort_by),
                style = MaterialTheme.typography.labelLarge,
                color = c.inkSecondary
            )
            Spacer(Modifier.height(8.dp))

            val sortItems = listOf(
                SortOrder.LATEST to stringResource(R.string.sort_latest),
                SortOrder.HIGHEST_AMOUNT to stringResource(R.string.sort_highest),
                SortOrder.NAME_ASC to stringResource(R.string.sort_name),
                SortOrder.OLDEST to stringResource(R.string.sort_oldest)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sortItems.forEach { (sort, label) ->
                    GlassFilterChip(
                        label = label,
                        selected = selectedSort == sort,
                        onClick = { selectedSort = sort }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
            GlassPrimaryButton(
                text = stringResource(R.string.apply),
                onClick = {
                    onApply(selectedFilter, selectedSort)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
fun GlassFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val c = KhataTheme.colors
    val shape = RoundedCornerShape(14.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) c.accent else c.glassSurface)
            .border(
                1.dp,
                if (selected) c.accent else c.glassDivider,
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) Color.White else c.inkPrimary
        )
    }
}

@Composable
fun PartyEditorSheet(
    existingParty: PartyEntity? = null,
    defaultType: PartyType = PartyType.CUSTOMER,
    onSave: (name: String, phone: String, type: PartyType, address: String, note: String, dueDateMillis: Long?) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val c = KhataTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf(existingParty?.name.orEmpty()) }
    var phone by remember { mutableStateOf(existingParty?.phone.orEmpty()) }
    var type by remember { mutableStateOf(existingParty?.type ?: defaultType) }
    var address by remember { mutableStateOf(existingParty?.address.orEmpty()) }
    var note by remember { mutableStateOf(existingParty?.note.orEmpty()) }
    var dueDateMillis by remember { mutableStateOf(existingParty?.dueDateMillis) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (c.isDark) Color(0xFF121A2A) else Color(0xFFF7F9FD),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingParty == null) {
                        if (type == PartyType.CUSTOMER) stringResource(R.string.add_customer)
                        else stringResource(R.string.add_supplier)
                    } else {
                        stringResource(R.string.edit_party)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = c.inkPrimary
                )
                if (existingParty != null && onDelete != null) {
                    GlassIconButton(
                        icon = GlassIcons.Trash,
                        contentDescription = stringResource(R.string.delete),
                        tint = c.gave,
                        containerTint = c.gaveSoft,
                        size = 38.dp,
                        onClick = { showDeleteConfirm = true }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            GlassSegmentedControl(
                options = listOf(stringResource(R.string.customer), stringResource(R.string.supplier)),
                selectedIndex = if (type == PartyType.CUSTOMER) 0 else 1,
                onSelect = { type = if (it == 0) PartyType.CUSTOMER else PartyType.SUPPLIER }
            )

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.name_required)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(16.dp),
                colors = glassTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' } },
                label = { Text(stringResource(R.string.phone_optional)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(16.dp),
                colors = glassTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(stringResource(R.string.address_optional)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(16.dp),
                colors = glassTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.note_optional)) },
                maxLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(16.dp),
                colors = glassTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(12.dp))
            GlassCard(
                shape = RoundedCornerShape(16.dp),
                elevation = 0.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                onClick = { showDatePicker = true }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = GlassIcons.Bell,
                            contentDescription = null,
                            tint = if (dueDateMillis != null) c.accent else c.inkTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (dueDateMillis != null) {
                                "${stringResource(R.string.collection_date)}: ${TimeUtils.formatShortDate(dueDateMillis!!)}"
                            } else {
                                stringResource(R.string.set_collection_reminder)
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.inkPrimary
                        )
                    }
                    if (dueDateMillis != null) {
                        Icon(
                            imageVector = GlassIcons.Close,
                            contentDescription = stringResource(R.string.clear),
                            tint = c.inkTertiary,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { dueDateMillis = null }
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            GlassPrimaryButton(
                text = if (existingParty == null) stringResource(R.string.save) else stringResource(R.string.update),
                icon = GlassIcons.Check,
                enabled = name.trim().isNotEmpty(),
                onClick = {
                    onSave(name.trim(), phone.trim(), type, address.trim(), note.trim(), dueDateMillis)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = dueDateMillis?.let { TimeUtils.localDateToUtcPickerMillis(it) }
                ?: TimeUtils.localDateToUtcPickerMillis(System.currentTimeMillis())
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { utc ->
                        dueDateMillis = TimeUtils.combineDateAndTime(utc, 9, 0)
                    }
                    showDatePicker = false
                }) {
                    Text(stringResource(R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDeleteConfirm && onDelete != null) {
        ConfirmActionDialog(
            title = stringResource(R.string.delete_party_title),
            message = stringResource(R.string.delete_party_message, existingParty?.name.orEmpty()),
            confirmText = stringResource(R.string.delete),
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
fun TransactionEditorSheet(
    receiptStorage: ReceiptStorage,
    currentNetBalancePaise: Long,
    initialType: TransactionType,
    existingTransaction: TransactionEntity? = null,
    onSave: (type: TransactionType, amountPaise: Long, note: String, receiptFileName: String?, timestampMillis: Long) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val c = KhataTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var txType by remember { mutableStateOf(existingTransaction?.type ?: initialType) }
    var amountText by remember {
        mutableStateOf(
            existingTransaction?.let { MoneyUtils.toEditableString(it.amountPaise) }.orEmpty()
        )
    }
    var note by remember { mutableStateOf(existingTransaction?.note.orEmpty()) }
    var receiptFileName by remember { mutableStateOf(existingTransaction?.receiptFileName) }
    var timestampMillis by remember {
        mutableLongStateOf(existingTransaction?.timestampMillis ?: System.currentTimeMillis())
    }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var previewReceipt by remember { mutableStateOf<String?>(null) }

    val parsedPaise = remember(amountText) { MoneyUtils.parsePaise(amountText) }
    val expressionPreview = remember(amountText) { MoneyUtils.previewPaise(amountText) }
    val predictedBalance = remember(currentNetBalancePaise, txType, parsedPaise, existingTransaction) {
        parsedPaise?.let {
            LedgerCalculator.previewNewBalance(
                currentNetBalancePaise = currentNetBalancePaise,
                newType = txType,
                newAmountPaise = it,
                previousTx = existingTransaction
            )
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val imported = receiptStorage.importFromUri(uri)
                if (imported != null) receiptFileName = imported
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null) {
            scope.launch {
                val imported = receiptStorage.importFromFile(file)
                if (imported != null) receiptFileName = imported
            }
        } else {
            file?.delete()
        }
        pendingCameraFile = null
    }

    val accentColor = if (txType == TransactionType.GAVE) c.gave else c.got

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (c.isDark) Color(0xFF121A2A) else Color(0xFFF7F9FD),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .imePadding()
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingTransaction == null) {
                        if (txType == TransactionType.GAVE) stringResource(R.string.you_gave_label)
                        else stringResource(R.string.you_got_label)
                    } else {
                        stringResource(R.string.edit_entry)
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = accentColor
                )
                if (existingTransaction != null && onDelete != null) {
                    GlassIconButton(
                        icon = GlassIcons.Trash,
                        contentDescription = stringResource(R.string.delete),
                        tint = c.gave,
                        containerTint = c.gaveSoft,
                        size = 38.dp,
                        onClick = { showDeleteConfirm = true }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassSegmentedControl(
                options = listOf(stringResource(R.string.you_gave_label), stringResource(R.string.you_got_label)),
                selectedIndex = if (txType == TransactionType.GAVE) 0 else 1,
                onSelect = { txType = if (it == 0) TransactionType.GAVE else TransactionType.GOT },
                activeColor = accentColor,
                activeContentColor = Color.White
            )

            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    val filtered = raw.filter { it.isDigit() || it == '.' || it == '+' }
                    if (filtered.length <= 24) amountText = filtered
                },
                label = { Text(stringResource(R.string.enter_amount)) },
                prefix = {
                    Text(
                        text = "₹ ",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                },
                textStyle = MaterialTheme.typography.headlineMedium.tabular().copy(
                    fontWeight = FontWeight.Bold,
                    color = c.inkPrimary
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = accentColor.copy(alpha = 0.45f),
                    focusedLabelColor = accentColor,
                    cursorColor = accentColor,
                    focusedContainerColor = c.glassSurface,
                    unfocusedContainerColor = c.glassSurface
                ),
                modifier = Modifier.fillMaxWidth()
            )

            AnimatedVisibility(visible = expressionPreview != null) {
                Text(
                    text = "= ${expressionPreview?.let { MoneyUtils.formatRupees(it) }.orEmpty()}",
                    style = MaterialTheme.typography.labelLarge.tabular(),
                    color = accentColor,
                    modifier = Modifier.padding(top = 6.dp, start = 4.dp)
                )
            }

            AnimatedVisibility(visible = predictedBalance != null) {
                predictedBalance?.let { bal ->
                    val statusLabel = when {
                        bal > 0L -> stringResource(R.string.you_will_get)
                        bal < 0L -> stringResource(R.string.you_will_give)
                        else -> stringResource(R.string.settled)
                    }
                    val statusColor = when {
                        bal > 0L -> c.gave
                        bal < 0L -> c.got
                        else -> c.inkTertiary
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.neutralBadge)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${stringResource(R.string.new_balance_preview)} ($statusLabel)",
                            style = MaterialTheme.typography.labelMedium,
                            color = c.inkSecondary
                        )
                        Text(
                            text = MoneyUtils.formatRupees(abs(bal)),
                            style = MaterialTheme.typography.labelLarge.tabular().copy(fontWeight = FontWeight.Bold),
                            color = statusColor
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text(stringResource(R.string.enter_details_note)) },
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = RoundedCornerShape(16.dp),
                colors = glassTextFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            // Quick note chips for fast one-tap entry
            val quickChips = listOf(
                stringResource(R.string.chip_cash),
                stringResource(R.string.chip_upi),
                stringResource(R.string.chip_goods),
                stringResource(R.string.chip_bill)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickChips.forEach { chip ->
                    GlassFilterChip(
                        label = chip,
                        selected = note.equals(chip, ignoreCase = true),
                        onClick = {
                            note = if (note.isBlank()) chip else "$note, $chip"
                        }
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            // Date & Time row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GlassCard(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    elevation = 0.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                    onClick = { showDatePicker = true }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(GlassIcons.Calendar, null, tint = c.accent, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = TimeUtils.formatShortDate(timestampMillis),
                            style = MaterialTheme.typography.labelLarge,
                            color = c.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                GlassCard(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    elevation = 0.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                    onClick = { showTimePicker = true }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(GlassIcons.Clock, null, tint = c.accent, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = TimeUtils.formatTime(timestampMillis),
                            style = MaterialTheme.typography.labelLarge,
                            color = c.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            // Receipt attachment row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassCard(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    elevation = 0.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                    onClick = {
                        runCatching {
                            val tempFile = receiptStorage.createTempCameraFile()
                            pendingCameraFile = tempFile
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                tempFile
                            )
                            cameraLauncher.launch(uri)
                        }
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(GlassIcons.Camera, null, tint = c.inkSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.camera),
                            style = MaterialTheme.typography.labelLarge,
                            color = c.inkPrimary,
                            maxLines = 1
                        )
                    }
                }
                GlassCard(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    elevation = 0.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 11.dp),
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(GlassIcons.Gallery, null, tint = c.inkSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.gallery),
                            style = MaterialTheme.typography.labelLarge,
                            color = c.inkPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            receiptFileName?.let { file ->
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.neutralBadge)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LocalReceiptImage(
                        receiptStorage = receiptStorage,
                        fileName = file,
                        contentDescription = stringResource(R.string.receipt_preview),
                        modifier = Modifier
                            .size(54.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { previewReceipt = file }
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.receipt_attached),
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.inkPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    GlassIconButton(
                        icon = GlassIcons.Close,
                        contentDescription = stringResource(R.string.remove),
                        tint = c.gave,
                        containerTint = c.gaveSoft,
                        size = 34.dp,
                        onClick = { receiptFileName = null }
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            GlassPrimaryButton(
                text = if (existingTransaction == null) stringResource(R.string.save_entry)
                else stringResource(R.string.update_entry),
                icon = GlassIcons.Check,
                containerColor = accentColor,
                enabled = parsedPaise != null,
                onClick = {
                    val amount = parsedPaise ?: return@GlassPrimaryButton
                    onSave(txType, amount, note.trim(), receiptFileName, timestampMillis)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (showDatePicker) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = TimeUtils.localDateToUtcPickerMillis(timestampMillis)
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utc ->
                        val (h, m) = TimeUtils.hourAndMinute(timestampMillis)
                        timestampMillis = TimeUtils.combineDateAndTime(utc, h, m)
                    }
                    showDatePicker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        ) {
            DatePicker(state = state)
        }
    }

    if (showTimePicker) {
        val (h, m) = TimeUtils.hourAndMinute(timestampMillis)
        val timeState = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = false)
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            containerColor = if (c.isDark) Color(0xFF151E2E) else Color.White,
            title = { Text(stringResource(R.string.select_time), color = c.inkPrimary) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    val utcDate = TimeUtils.localDateToUtcPickerMillis(timestampMillis)
                    timestampMillis = TimeUtils.combineDateAndTime(utcDate, timeState.hour, timeState.minute)
                    showTimePicker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showDeleteConfirm && onDelete != null) {
        ConfirmActionDialog(
            title = stringResource(R.string.delete_entry_title),
            message = stringResource(R.string.delete_entry_message),
            confirmText = stringResource(R.string.delete),
            onConfirm = {
                showDeleteConfirm = false
                onDelete()
                onDismiss()
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    previewReceipt?.let { file ->
        FullScreenReceiptDialog(
            receiptStorage = receiptStorage,
            fileName = file,
            onDismiss = { previewReceipt = null }
        )
    }
}
