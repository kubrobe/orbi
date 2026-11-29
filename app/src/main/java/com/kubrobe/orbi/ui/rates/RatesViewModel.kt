package com.kubrobe.orbi.ui.rates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.rates.RatesRepository
import com.kubrobe.orbi.domain.RateTable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RefreshResult { NONE, UPDATED, FAILED }

class RatesViewModel(private val rates: RatesRepository) : ViewModel() {
    val table: StateFlow<RateTable> = rates.rates.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RateTable.EMPTY)

    val refreshing = MutableStateFlow(false)
    val result = MutableStateFlow(RefreshResult.NONE)

    fun refresh() {
        if (refreshing.value) return
        viewModelScope.launch {
            refreshing.update { true }
            val ok = rates.refreshIfStale(force = true)
            result.update { if (ok) RefreshResult.UPDATED else RefreshResult.FAILED }
            refreshing.update { false }
        }
    }
}
