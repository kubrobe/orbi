package com.kubrobe.orbi.ui.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.ai.AiClient
import com.kubrobe.orbi.data.ai.AiProblem
import com.kubrobe.orbi.data.ai.AiResult
import com.kubrobe.orbi.data.goals.GoalRepository
import com.kubrobe.orbi.data.db.WalletType
import com.kubrobe.orbi.data.planning.CategoryBudgetRepository
import com.kubrobe.orbi.data.planning.computeCategoryProgress
import com.kubrobe.orbi.data.prefs.AppSettings
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.data.rates.RatesRepository
import com.kubrobe.orbi.domain.AiContext
import com.kubrobe.orbi.domain.BudgetMath
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.GoalMath
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.ui.components.categoryNameRes
import com.kubrobe.orbi.ui.components.startMillis
import com.kubrobe.orbi.ui.goals.withWalletProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

sealed interface ChatMessage {
    data class Mine(val text: String) : ChatMessage
    data class Answer(val text: String) : ChatMessage
    data class Problem(val problem: AiProblem) : ChatMessage
}

data class ChatState(
    val messages: List<ChatMessage> = emptyList(),
    val sending: Boolean = false,
)

/** What the chat screen tells the person is about to be sent. */
enum class ChatPrivacy { TOTALS_ONLY, WITH_DETAILS }

/**
 * Read-only spending chat. Each question carries a fresh summary of the current budget month: category
 * totals, plus notes and amounts of recent payments only if the person allowed it in Settings.
 * Nothing from the conversation is stored.
 */
class ChatViewModel(
    private val app: Application,
    private val repository: OrbiRepository,
    private val settings: SettingsStore,
    private val rates: RatesRepository,
    private val ai: AiClient,
    private val categoryBudgets: CategoryBudgetRepository,
    private val goalRepository: GoalRepository,
) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(ChatState())
    val state: StateFlow<ChatState> = _state.asStateFlow()

    val configured: StateFlow<Boolean> = settings.settings.map { it.aiConfigured }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val privacy: StateFlow<ChatPrivacy> = settings.settings
        .map { if (it.aiShareDetails) ChatPrivacy.WITH_DETAILS else ChatPrivacy.TOTALS_ONLY }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ChatPrivacy.TOTALS_ONLY)

    fun send(question: String) {
        val clean = question.trim().take(500)
        if (clean.isEmpty() || _state.value.sending) return
        // Recent turns give the AI memory of the conversation; failed attempts are left out.
        val history = _state.value.messages.mapNotNull { m ->
            when (m) {
                is ChatMessage.Mine -> true to m.text
                is ChatMessage.Answer -> false to m.text
                is ChatMessage.Problem -> null
            }
        }.takeLast(6)
        _state.update { it.copy(messages = it.messages + ChatMessage.Mine(clean), sending = true) }
        viewModelScope.launch {
            val context = runCatching { buildContext(settings.settings.first()) }.getOrNull()
            val reply = if (context == null) {
                ChatMessage.Problem(AiProblem.FAILED)
            } else when (val r = ai.chat(clean, context, history)) {
                is AiResult.Ok -> ChatMessage.Answer(r.value)
                is AiResult.Failed -> ChatMessage.Problem(r.problem)
            }
            _state.update { it.copy(messages = it.messages + reply, sending = false) }
        }
    }

    private suspend fun buildContext(s: AppSettings): String {
        val today = LocalDate.now()
        val period = BudgetMath.periodFor(today, s.budgetStartDay)
        val expenses = repository.expensesBetween(period.start.startMillis(), period.endExclusive.startMillis()).first()
        val categories = repository.allCategories.first().associateBy { it.id }
        val table = rates.rates.first()
        val uzs = app.getString(R.string.currency_uzs)
        fun name(id: Long?): String {
            val c = id?.let(categories::get) ?: return app.getString(R.string.cat_other)
            return c.customName ?: app.getString(categoryNameRes(c.seedKey))
        }

        val totals = expenses
            .mapNotNull { tx -> table.convert(tx.amountMinor, tx.currency, s.mainCurrency)?.let { tx.categoryId to it } }
            .groupBy({ it.first }, { it.second })
            .map { (id, list) -> name(id) to list.sum() }
            .sortedByDescending { it.second }
            .map { (n, v) -> n to Money.format(v, s.mainCurrency, uzs) }
        val spent = expenses.sumOf { table.convert(it.amountMinor, it.currency, s.mainCurrency) ?: 0L }
        val budgetMain = if (s.hasBudget) table.convert(s.budgetMinor, s.budgetCurrency, s.mainCurrency) else null
        val budgetLine = budgetMain?.let {
            "${Money.format(it, s.mainCurrency, uzs)} (spent ${Money.format(spent, s.mainCurrency, uzs)} so far, " +
                "${period.daysLeftIncluding(today)} days left including today)"
        }
        // Notes and amounts of single payments leave the phone only when the person turned that on.
        val details = if (s.aiShareDetails) {
            expenses.sortedByDescending { it.occurredAt }.take(AiContext.MAX_DETAIL_LINES)
                .map { tx -> (tx.note ?: name(tx.categoryId)) to Money.format(tx.amountMinor, tx.currency, uzs) }
        } else null
        // Balances by kind of wallet (Cash, Card, E-wallet) so the AI can see e.g. the cash on hand. Wallet names stay on the phone.
        val wallets = repository.walletsWithBalance.first()
        val balances = wallets
            .groupBy { it.wallet.type to it.wallet.currency }
            .map { (key, list) ->
                val kind = app.getString(
                    when (key.first) {
                        WalletType.CASH -> R.string.wallet_type_cash
                        WalletType.CARD -> R.string.wallet_type_card
                        WalletType.EWALLET -> R.string.wallet_type_ewallet
                    },
                )
                "$kind (${key.second.name})" to Money.format(list.sumOf { it.balanceMinor }, key.second, uzs)
            }
        val totalBalance = wallets
            .mapNotNull { w -> table.convert(w.balanceMinor, w.wallet.currency, s.mainCurrency) }
            .sum()
            .let { Money.format(it, s.mainCurrency, uzs) }
        // Goals: names leave the phone only with the same "share details" switch as notes; otherwise "Goal 1", "Goal 2".
        val goalLines = goalRepository.goals.first().withWalletProgress(wallets).mapIndexed { i, gw ->
            val goal = gw.goal
            val p = GoalMath.progress(gw.savedMinor, goal.targetMinor, goal.deadlineEpochDay?.let(LocalDate::ofEpochDay), today)
            val label = if (s.aiShareDetails) goal.name else "Goal ${i + 1}"
            buildString {
                append(label).append(": ").append(Money.format(p.saved, goal.currency, uzs))
                append(" of ").append(Money.format(goal.targetMinor, goal.currency, uzs))
                append(" (").append((p.fraction * 100).toInt()).append("%)")
                goal.deadlineEpochDay?.let { append(", deadline ").append(LocalDate.ofEpochDay(it).format(DateTimeFormatter.ISO_LOCAL_DATE)) }
                if (p.reached) append(", reached") else p.perMonth?.let { append(", about ").append(Money.format(it, goal.currency, uzs)).append(" a month needed") }
            }
        }
        val label = "${period.start.format(DateTimeFormatter.ISO_LOCAL_DATE)} to ${period.endExclusive.minusDays(1).format(DateTimeFormatter.ISO_LOCAL_DATE)}" +
            " (currency: ${if (s.mainCurrency == CurrencyCode.UZS) "so'm" else s.mainCurrency.name})"
        val limits = computeCategoryProgress(categoryBudgets.budgets.first(), expenses, table).map { p ->
            val cur = p.budget.currency
            name(p.budget.categoryId) to
                "${Money.format(p.progress.spentMinor, cur, uzs)} of ${Money.format(p.progress.limitMinor, cur, uzs)} (${(p.progress.fraction * 100).toInt()}%)"
        }
        return AiContext.build(label, totals, budgetLine, details, balances, totalBalance, limits, goalLines)
    }
}
