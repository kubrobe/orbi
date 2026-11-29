package com.kubrobe.orbi.ui.debts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.db.DebtDirection
import com.kubrobe.orbi.data.db.DebtEntity
import com.kubrobe.orbi.data.planning.DebtRepository
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.data.rates.RatesRepository
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.sumInto
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DebtsUiState(
    val loaded: Boolean = false,
    val debts: List<DebtEntity> = emptyList(),
    val mainCurrency: CurrencyCode = CurrencyCode.UZS,
    /** Open amounts converted into the main currency. */
    val theyOweMeMain: Long = 0L,
    val iOweMain: Long = 0L,
    val missingRates: Boolean = false,
)

class DebtsViewModel(
    private val debts: DebtRepository,
    settings: SettingsStore,
    rates: RatesRepository,
) : ViewModel() {

    val uiState: StateFlow<DebtsUiState> = combine(debts.debts, settings.settings, rates.rates) { list, s, r ->
        val open = list.filter { !it.settled }
        val theirs = r.sumInto(s.mainCurrency, open.filter { it.direction == DebtDirection.THEY_OWE_ME }.map { it.remainingMinor to it.currency })
        val mine = r.sumInto(s.mainCurrency, open.filter { it.direction == DebtDirection.I_OWE_THEM }.map { it.remainingMinor to it.currency })
        DebtsUiState(true, list, s.mainCurrency, theirs.total, mine.total, theirs.missingRates || mine.missingRates)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DebtsUiState())

    fun save(
        id: Long?, person: String, direction: DebtDirection, amountMinor: Long, currency: CurrencyCode,
        note: String?, due: LocalDate?, onResult: (Boolean) -> Unit,
    ) = checked({ debts.save(id, person, direction, amountMinor, currency, note, due) }, onResult)

    fun addPayment(id: Long, amountMinor: Long, onResult: (Boolean) -> Unit) =
        checked({ debts.addPayment(id, amountMinor) }, onResult)

    fun delete(id: Long, onDeleted: (DebtEntity?) -> Unit) {
        viewModelScope.launch { onDeleted(debts.delete(id)) }
    }

    fun restore(debt: DebtEntity) {
        viewModelScope.launch { debts.restore(debt) }
    }

    private fun checked(block: suspend () -> Unit, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = try {
                block(); true
            } catch (e: IllegalArgumentException) {
                false
            }
            onResult(ok)
        }
    }
}
