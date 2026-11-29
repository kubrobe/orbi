package com.kubrobe.orbi.ui.debts

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.db.DebtDirection
import com.kubrobe.orbi.data.db.DebtEntity
import com.kubrobe.orbi.data.planning.DebtRepository
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.DebtMath
import com.kubrobe.orbi.domain.DueState
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.LocalSnackbarHost
import com.kubrobe.orbi.ui.components.AmountField
import com.kubrobe.orbi.ui.components.BackTopBar
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.OrbiDateDialog
import com.kubrobe.orbi.ui.components.dateLabel
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.components.plainAmount
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.tabular
import kotlinx.coroutines.launch
import java.time.LocalDate

private val Amber = Color(0xFFF59E0B)

@Composable
fun DebtsScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    viewModel: DebtsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val g = LocalGlass.current
    val snackbar = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    var editingId by rememberSaveable { mutableStateOf(-1L) } // -1 closed, 0 new
    var payingId by rememberSaveable { mutableStateOf(-1L) }
    val deletedMsg = stringResource(R.string.debt_deleted)
    val undoLabel = stringResource(R.string.action_undo)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "top") { BackTopBar(stringResource(R.string.debts_title), onBack) }
        item(key = "add") {
            Button(
                onClick = { editingId = 0L },
                colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = g.onAccent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).enterAnimation(0),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.debt_add), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (state.debts.any { !it.settled }) {
            item(key = "summary") {
                GlassCard(Modifier.fillMaxWidth().enterAnimation(1)) {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.debt_summary_they_owe), style = MaterialTheme.typography.labelMedium, color = g.textSecondary)
                            Text(money(state.theyOweMeMain, state.mainCurrency), style = MaterialTheme.typography.titleMedium.tabular(), color = g.income)
                        }
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.debt_summary_i_owe), style = MaterialTheme.typography.labelMedium, color = g.textSecondary)
                            Text(money(state.iOweMain, state.mainCurrency), style = MaterialTheme.typography.titleMedium.tabular(), color = g.expense)
                        }
                    }
                }
            }
        }
        if (state.loaded && state.debts.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.Handshake,
                    title = stringResource(R.string.debts_empty_title),
                    body = stringResource(R.string.debts_empty_body),
                    modifier = Modifier.enterAnimation(1),
                )
            }
        }
        items(state.debts, key = { it.id }) { debt ->
            DebtCard(debt, onClick = { editingId = debt.id }, onPay = { payingId = debt.id }, modifier = Modifier.animateItem())
        }
    }

    if (editingId >= 0L) {
        val existing = state.debts.firstOrNull { it.id == editingId }
        DebtEditorDialog(
            existing = existing,
            onDismiss = { editingId = -1L },
            onSave = { person, direction, amount, currency, note, due, showError ->
                viewModel.save(existing?.id, person, direction, amount, currency, note, due) { ok -> if (ok) editingId = -1L else showError() }
            },
            onDelete = existing?.let { e ->
                {
                    editingId = -1L
                    viewModel.delete(e.id) { removed ->
                        if (removed != null) scope.launch {
                            val result = snackbar.showSnackbar(deletedMsg, actionLabel = undoLabel, duration = SnackbarDuration.Short)
                            if (result == SnackbarResult.ActionPerformed) viewModel.restore(removed)
                        }
                    }
                }
            },
        )
    }
    val paying = state.debts.firstOrNull { it.id == payingId }
    if (paying != null) {
        PaymentDialog(paying, onDismiss = { payingId = -1L }) { amount, showError ->
            viewModel.addPayment(paying.id, amount) { ok -> if (ok) payingId = -1L else showError() }
        }
    }
}

@Composable
private fun DebtCard(debt: DebtEntity, onClick: () -> Unit, onPay: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val theyOwe = debt.direction == DebtDirection.THEY_OWE_ME
    val due = DebtMath.dueState(debt.dueEpochDay, LocalDate.now())
    GlassCard(modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(debt.person, style = MaterialTheme.typography.titleSmall, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(if (theyOwe) R.string.debt_they_owe_me else R.string.debt_i_owe_them),
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textSecondary,
                    )
                }
                Text(
                    if (debt.settled) stringResource(R.string.debt_settled) else money(debt.remainingMinor, debt.currency),
                    style = MaterialTheme.typography.titleMedium.tabular(),
                    color = when {
                        debt.settled -> g.textSecondary
                        theyOwe -> g.income
                        else -> g.expense
                    },
                )
            }
            if (!debt.settled && debt.paidMinor > 0) {
                LinearProgressIndicator(
                    progress = { (debt.paidMinor.toDouble() / debt.amountMinor).toFloat() },
                    modifier = Modifier.fillMaxWidth(),
                    color = g.accent,
                    trackColor = g.glassBorderTop,
                )
                Text(
                    stringResource(R.string.debt_paid_of, money(debt.paidMinor, debt.currency), money(debt.amountMinor, debt.currency)),
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = g.textSecondary,
                )
            }
            if (!debt.settled && debt.dueEpochDay != null) {
                val label = dateLabel(LocalDate.ofEpochDay(debt.dueEpochDay))
                val (text, color) = when (due) {
                    DueState.OVERDUE -> stringResource(R.string.debt_overdue, label) to g.expense
                    DueState.TODAY -> stringResource(R.string.debt_due_today) to Amber
                    DueState.SOON -> stringResource(R.string.debt_due_on, label) to Amber
                    else -> stringResource(R.string.debt_due_on, label) to g.textSecondary
                }
                Text(text, style = MaterialTheme.typography.labelMedium, color = color)
            }
            if (!debt.note.isNullOrBlank()) {
                Text(debt.note, style = MaterialTheme.typography.bodySmall, color = g.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (!debt.settled) {
                TextButton(onClick = onPay) {
                    Text(stringResource(if (theyOwe) R.string.debt_got_payment else R.string.debt_made_payment), color = g.accent)
                }
            }
        }
    }
}

@Composable
private fun PaymentDialog(debt: DebtEntity, onDismiss: () -> Unit, onConfirm: (Long, showError: () -> Unit) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val errAmount = stringResource(R.string.error_amount)
    val errTooMuch = stringResource(R.string.debt_error_too_much)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.debt_payment_title, debt.person)) },
        text = {
            AmountField(
                value = text,
                onValueChange = { text = it; error = null },
                label = stringResource(R.string.recurring_amount),
                currency = debt.currency,
                error = error,
                helper = stringResource(R.string.debt_left_to_pay, money(debt.remainingMinor, debt.currency)),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = Money.parseInput(text, debt.currency)
                when {
                    minor == null || minor <= 0L -> error = errAmount
                    minor > debt.remainingMinor -> error = errTooMuch
                    else -> onConfirm(minor) { error = errTooMuch }
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { text = plainAmount(debt.remainingMinor, debt.currency) }) { Text(stringResource(R.string.debt_pay_all)) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        },
    )
}

@Composable
private fun DebtEditorDialog(
    existing: DebtEntity?,
    onDismiss: () -> Unit,
    onSave: (String, DebtDirection, Long, CurrencyCode, String?, LocalDate?, showError: () -> Unit) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val g = LocalGlass.current
    val today = remember { LocalDate.now() }
    var person by rememberSaveable { mutableStateOf(existing?.person ?: "") }
    var direction by rememberSaveable { mutableStateOf(existing?.direction ?: DebtDirection.THEY_OWE_ME) }
    var currency by rememberSaveable { mutableStateOf(existing?.currency ?: CurrencyCode.UZS) }
    var amountText by rememberSaveable { mutableStateOf(existing?.let { plainAmount(it.amountMinor, it.currency) } ?: "") }
    var note by rememberSaveable { mutableStateOf(existing?.note ?: "") }
    var dueDay by rememberSaveable { mutableStateOf(existing?.dueEpochDay ?: -1L) }
    var picking by remember { mutableStateOf(false) }
    var personError by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }
    val due = dueDay.takeIf { it >= 0 }?.let(LocalDate::ofEpochDay)
    val currencyLocked = (existing?.paidMinor ?: 0L) > 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.debt_new else R.string.debt_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassChip(stringResource(R.string.debt_they_owe_me), direction == DebtDirection.THEY_OWE_ME, { direction = DebtDirection.THEY_OWE_ME })
                    GlassChip(stringResource(R.string.debt_i_owe_them), direction == DebtDirection.I_OWE_THEM, { direction = DebtDirection.I_OWE_THEM })
                }
                OutlinedTextField(
                    value = person,
                    onValueChange = { person = it.take(DebtRepository.MAX_PERSON_LENGTH); personError = false },
                    label = { Text(stringResource(R.string.debt_person)) },
                    singleLine = true,
                    isError = personError,
                    supportingText = if (personError) {
                        { Text(stringResource(R.string.debt_error_person)) }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.wallet_currency), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CurrencyCode.entries.forEach { c ->
                        GlassChip(c.name, selected = c == currency, onClick = { if (!currencyLocked) currency = c })
                    }
                }
                AmountField(
                    value = amountText,
                    onValueChange = { amountText = it; amountError = false },
                    label = stringResource(R.string.recurring_amount),
                    currency = currency,
                    error = if (amountError) stringResource(R.string.error_amount) else null,
                )
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.debt_due_date), style = MaterialTheme.typography.labelMedium)
                        Text(due?.let { dateLabel(it) } ?: stringResource(R.string.debt_no_due), style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (due != null) TextButton(onClick = { dueDay = -1L }) { Text(stringResource(R.string.goal_deadline_clear), color = g.accent) }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text(stringResource(R.string.debt_note)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                if (saveError) Text(stringResource(R.string.debt_error_save), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = Money.parseInput(amountText, currency)
                personError = person.isBlank()
                amountError = minor == null || minor <= 0L
                saveError = false
                if (!personError && !amountError && minor != null) {
                    onSave(person, direction, minor, currency, note, due) { saveError = true }
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )

    if (picking) {
        OrbiDateDialog(
            initial = due ?: today.plusWeeks(2),
            min = today,
            max = null,
            onDismiss = { picking = false },
            onPicked = { dueDay = it.toEpochDay(); picking = false },
        )
    }
}
