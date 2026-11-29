package com.kubrobe.orbi.ui.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.GoalWithSaved
import com.kubrobe.orbi.data.db.WalletShare
import com.kubrobe.orbi.data.db.WalletWithBalance
import com.kubrobe.orbi.data.goals.GoalRepository
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.GoalMath
import com.kubrobe.orbi.domain.GoalProgress
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class GoalItem(val goal: GoalWithSaved, val progress: GoalProgress)

data class GoalsUiState(
    val loaded: Boolean = false,
    val goals: List<GoalItem> = emptyList(),
    val wallets: List<WalletWithBalance> = emptyList(),
)

fun GoalWithSaved.toItem(today: LocalDate = LocalDate.now()) = GoalItem(
    this,
    GoalMath.progress(savedMinor, goal.targetMinor, goal.deadlineEpochDay?.let(LocalDate::ofEpochDay), today),
)

class GoalsViewModel(
    private val goals: GoalRepository,
    repository: OrbiRepository,
) : ViewModel() {

    val uiState: StateFlow<GoalsUiState> = combine(goals.goals, repository.walletsWithBalance) { g, w ->
        val today = LocalDate.now()
        GoalsUiState(loaded = true, goals = g.map { it.toItem(today) }, wallets = w)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GoalsUiState())

    fun save(
        id: Long?,
        name: String,
        targetMinor: Long,
        currency: CurrencyCode,
        deadline: LocalDate?,
        iconKey: String,
        colorIndex: Int,
        onResult: (Boolean) -> Unit,
    ) = launchChecked({ goals.save(id, name, targetMinor, currency, deadline, iconKey, colorIndex) }, onResult)

    fun addMoney(goalId: Long, walletId: Long, amountMinor: Long, onResult: (Boolean) -> Unit) =
        launchChecked({ goals.addMoney(goalId, walletId, amountMinor) }, onResult)

    fun withdraw(goalId: Long, walletId: Long, amountMinor: Long, onResult: (Boolean) -> Unit) =
        launchChecked({ goals.withdraw(goalId, walletId, amountMinor) }, onResult)

    fun delete(goalId: Long) {
        viewModelScope.launch { goals.delete(goalId) }
    }

    fun loadShares(goalId: Long, onResult: (List<WalletShare>) -> Unit) {
        viewModelScope.launch { onResult(goals.sharesOf(goalId)) }
    }

    /** Repository rules throw IllegalArgumentException; the screen shows a message instead of crashing. */
    private fun launchChecked(block: suspend () -> Unit, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = try {
                block()
                true
            } catch (e: IllegalArgumentException) {
                false
            }
            onResult(ok)
        }
    }
}
