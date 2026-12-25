package com.khataglass.offline.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.khataglass.offline.KhataApp
import com.khataglass.offline.data.db.PartyEntity
import com.khataglass.offline.data.db.PartyType
import com.khataglass.offline.data.db.TransactionEntity
import com.khataglass.offline.data.db.TransactionType
import com.khataglass.offline.data.model.BalanceFilter
import com.khataglass.offline.data.model.CashbookEntry
import com.khataglass.offline.data.model.DashboardSummary
import com.khataglass.offline.data.model.PartyWithBalance
import com.khataglass.offline.data.model.ReportPeriod
import com.khataglass.offline.data.model.SortOrder
import com.khataglass.offline.data.model.TransactionWithBalance
import com.khataglass.offline.domain.LedgerCalculator
import com.khataglass.offline.domain.MoneyUtils
import com.khataglass.offline.domain.TimeUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HomeUiState(
    val selectedTab: PartyType = PartyType.CUSTOMER,
    val searchQuery: String = "",
    val balanceFilter: BalanceFilter = BalanceFilter.ALL,
    val sortOrder: SortOrder = SortOrder.LATEST,
    val parties: List<PartyWithBalance> = emptyList(),
    val summary: DashboardSummary = DashboardSummary(),
    val allPartiesCount: Int = 0,
    val customersCount: Int = 0,
    val suppliersCount: Int = 0,
    val isLoading: Boolean = true
)

class HomeViewModel(private val app: KhataApp) : ViewModel() {

    private val _selectedTab = MutableStateFlow(PartyType.CUSTOMER)
    private val _searchQuery = MutableStateFlow("")
    private val _balanceFilter = MutableStateFlow(BalanceFilter.ALL)
    private val _sortOrder = MutableStateFlow(SortOrder.LATEST)

    val uiState: StateFlow<HomeUiState> = combine(
        app.repository.observePartiesWithBalance(),
        _selectedTab,
        _searchQuery,
        _balanceFilter,
        _sortOrder
    ) { allParties, tab, query, filter, sort ->
        val tabParties = allParties.filter { it.party.type == tab }
        val summary = LedgerCalculator.computeSummary(tabParties)

        val q = query.trim().lowercase()
        val filtered = tabParties
            .filter { item ->
                val matchesQuery = q.isEmpty() ||
                    item.party.name.lowercase().contains(q) ||
                    item.party.phone.lowercase().contains(q)
                val matchesBalance = when (filter) {
                    BalanceFilter.ALL -> true
                    BalanceFilter.YOU_WILL_GET -> item.balancePaise > 0L
                    BalanceFilter.YOU_WILL_GIVE -> item.balancePaise < 0L
                    BalanceFilter.SETTLED -> item.balancePaise == 0L
                }
                matchesQuery && matchesBalance
            }
            .let { list ->
                when (sort) {
                    SortOrder.LATEST -> list.sortedByDescending { it.lastActivityMillis }
                    SortOrder.HIGHEST_AMOUNT -> list.sortedByDescending { kotlin.math.abs(it.balancePaise) }
                    SortOrder.NAME_ASC -> list.sortedBy { it.party.name.lowercase() }
                    SortOrder.OLDEST -> list.sortedBy { it.lastActivityMillis }
                }
            }

        HomeUiState(
            selectedTab = tab,
            searchQuery = query,
            balanceFilter = filter,
            sortOrder = sort,
            parties = filtered,
            summary = summary,
            allPartiesCount = allParties.size,
            customersCount = allParties.count { it.party.type == PartyType.CUSTOMER },
            suppliersCount = allParties.count { it.party.type == PartyType.SUPPLIER },
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    fun selectTab(type: PartyType) {
        _selectedTab.value = type
    }

    fun updateSearch(query: String) {
        _searchQuery.value = query
    }

    fun setBalanceFilter(filter: BalanceFilter) {
        _balanceFilter.value = filter
    }

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
    }

    fun resetFilters() {
        _balanceFilter.value = BalanceFilter.ALL
        _sortOrder.value = SortOrder.LATEST
    }

    fun saveParty(
        id: Long = 0L,
        name: String,
        phone: String,
        type: PartyType,
        address: String,
        note: String,
        dueDateMillis: Long?,
        onDone: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val savedId = app.repository.saveParty(id, name, phone, type, address, note, dueDateMillis)
            onDone(savedId)
        }
    }

    fun deleteParty(partyId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            app.repository.deleteParty(partyId)
            onDone()
        }
    }
}

data class LedgerUiState(
    val party: PartyEntity? = null,
    val entries: List<TransactionWithBalance> = emptyList(),
    val netBalancePaise: Long = 0L,
    val totalGavePaise: Long = 0L,
    val totalGotPaise: Long = 0L,
    val isLoading: Boolean = true
)

class LedgerViewModel(
    private val app: KhataApp,
    private val partyId: Long
) : ViewModel() {

    val uiState: StateFlow<LedgerUiState> = combine(
        app.repository.observeParty(partyId),
        app.repository.observeLedger(partyId)
    ) { party, entries ->
        var gave = 0L
        var got = 0L
        for (e in entries) {
            if (e.transaction.type == TransactionType.GAVE) {
                gave = MoneyUtils.safeAdd(gave, e.transaction.amountPaise)
            } else {
                got = MoneyUtils.safeAdd(got, e.transaction.amountPaise)
            }
        }
        LedgerUiState(
            party = party,
            entries = entries,
            netBalancePaise = gave - got,
            totalGavePaise = gave,
            totalGotPaise = got,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LedgerUiState()
    )

    fun saveTransaction(
        txId: Long = 0L,
        type: TransactionType,
        amountPaise: Long,
        note: String,
        receiptFileName: String?,
        timestampMillis: Long,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            app.repository.saveTransaction(
                id = txId,
                partyId = partyId,
                type = type,
                amountPaise = amountPaise,
                note = note,
                receiptFileName = receiptFileName,
                timestampMillis = timestampMillis
            )
            onDone()
        }
    }

    fun deleteTransaction(txId: Long, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            app.repository.deleteTransaction(txId)
            onDone()
        }
    }

    fun updateDueDate(dueDateMillis: Long?) {
        viewModelScope.launch {
            app.repository.updatePartyDueDate(partyId, dueDateMillis)
        }
    }

    fun updateParty(
        name: String,
        phone: String,
        type: PartyType,
        address: String,
        note: String,
        dueDateMillis: Long?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            app.repository.saveParty(partyId, name, phone, type, address, note, dueDateMillis)
            onDone()
        }
    }

    fun deleteParty(onDone: () -> Unit) {
        viewModelScope.launch {
            app.repository.deleteParty(partyId)
            onDone()
        }
    }

    suspend fun getTransaction(txId: Long): TransactionEntity? = app.repository.getTransaction(txId)
}

data class ReportsUiState(
    val period: ReportPeriod = ReportPeriod.THIS_MONTH,
    val combinedSummary: DashboardSummary = DashboardSummary(),
    val customerSummary: DashboardSummary = DashboardSummary(),
    val supplierSummary: DashboardSummary = DashboardSummary(),
    val cashbookEntries: List<CashbookEntry> = emptyList(),
    val periodGavePaise: Long = 0L,
    val periodGotPaise: Long = 0L,
    val allParties: List<PartyWithBalance> = emptyList(),
    val isLoading: Boolean = true
)

class ReportsViewModel(private val app: KhataApp) : ViewModel() {

    private val _period = MutableStateFlow(ReportPeriod.THIS_MONTH)
    val period: StateFlow<ReportPeriod> = _period.asStateFlow()

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val cashbookFlow = _period.flatMapLatest { p ->
        val from = when (p) {
            ReportPeriod.TODAY -> TimeUtils.startOfDayMillis()
            ReportPeriod.THIS_WEEK -> TimeUtils.startOfWeekMillis()
            ReportPeriod.THIS_MONTH -> TimeUtils.startOfMonthMillis()
            ReportPeriod.ALL_TIME -> 0L
        }
        app.repository.observeCashbookSince(from)
    }

    val uiState: StateFlow<ReportsUiState> = combine(
        _period,
        app.repository.observePartiesWithBalance(),
        cashbookFlow
    ) { p, parties, entries ->
        var gave = 0L
        var got = 0L
        for (e in entries) {
            if (e.transaction.type == TransactionType.GAVE) {
                gave = MoneyUtils.safeAdd(gave, e.transaction.amountPaise)
            } else {
                got = MoneyUtils.safeAdd(got, e.transaction.amountPaise)
            }
        }
        ReportsUiState(
            period = p,
            combinedSummary = LedgerCalculator.computeSummary(parties),
            customerSummary = LedgerCalculator.computeSummary(parties.filter { it.party.type == PartyType.CUSTOMER }),
            supplierSummary = LedgerCalculator.computeSummary(parties.filter { it.party.type == PartyType.SUPPLIER }),
            cashbookEntries = entries,
            periodGavePaise = gave,
            periodGotPaise = got,
            allParties = parties,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReportsUiState()
    )

    fun setPeriod(period: ReportPeriod) {
        _period.value = period
    }
}

class AppViewModelFactory(private val app: KhataApp) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(HomeViewModel::class.java) -> HomeViewModel(app) as T
            modelClass.isAssignableFrom(ReportsViewModel::class.java) -> ReportsViewModel(app) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

class LedgerViewModelFactory(
    private val app: KhataApp,
    private val partyId: Long
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(LedgerViewModel::class.java)) {
            return LedgerViewModel(app, partyId) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
