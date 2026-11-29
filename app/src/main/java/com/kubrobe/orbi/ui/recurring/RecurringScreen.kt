package com.kubrobe.orbi.ui.recurring

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.DueWithRecurring
import com.kubrobe.orbi.data.db.RecurringEntity
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.data.db.WalletEntity
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.domain.RecurFrequency
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.LocalSnackbarHost
import com.kubrobe.orbi.ui.components.AmountField
import com.kubrobe.orbi.ui.components.BackTopBar
import com.kubrobe.orbi.ui.components.EmptyState
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.OrbiDateDialog
import com.kubrobe.orbi.ui.components.SectionHeader
import com.kubrobe.orbi.ui.components.categoryIcon
import com.kubrobe.orbi.ui.components.categoryName
import com.kubrobe.orbi.ui.components.dateLabel
import com.kubrobe.orbi.ui.components.enterAnimation
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.components.plainAmount
import com.kubrobe.orbi.ui.components.walletIcon
import com.kubrobe.orbi.ui.components.walletName
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.accentFor
import com.kubrobe.orbi.ui.theme.tabular
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun RecurringScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    viewModel: RecurringViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val g = LocalGlass.current
    val snackbar = LocalSnackbarHost.current
    val scope = rememberCoroutineScope()
    // -1 = closed, 0 = new, >0 = editing that id
    var editingId by rememberSaveable { mutableStateOf(-1L) }
    var confirmingDueId by rememberSaveable { mutableStateOf(-1L) }

    val msgSaved = stringResource(R.string.recurring_saved)
    val msgAdded = stringResource(R.string.recurring_due_added)
    val msgAddFailed = stringResource(R.string.recurring_due_failed)

    // Android 13+: ask for notifications right after the first payment is saved, when the reason is obvious.
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "top") { BackTopBar(stringResource(R.string.recurring_title), onBack) }
        item(key = "add") {
            Button(
                onClick = { editingId = 0L },
                colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = g.onAccent),
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).enterAnimation(0),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.recurring_add), style = MaterialTheme.typography.labelLarge)
            }
        }
        if (state.due.isNotEmpty()) {
            item(key = "dueHeader") { SectionHeader(stringResource(R.string.recurring_waiting)) }
            items(state.due, key = { "due-${it.due.id}" }) { d ->
                DueCard(
                    d = d,
                    wallet = state.walletsById[d.recurring.walletId],
                    onAdd = { confirmingDueId = d.due.id },
                    onSkip = { viewModel.skip(d.due.id) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
        if (state.loaded && state.rows.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Rounded.Autorenew,
                    title = stringResource(R.string.recurring_empty_title),
                    body = stringResource(R.string.recurring_empty_body),
                    modifier = Modifier.enterAnimation(1),
                )
            }
        }
        if (state.rows.isNotEmpty()) {
            item(key = "listHeader") { SectionHeader(stringResource(R.string.recurring_scheduled)) }
        }
        itemsIndexed(state.rows, key = { _, it -> "rec-${it.item.id}" }) { index, row ->
            RecurringCard(
                row = row,
                wallet = state.walletsById[row.item.walletId],
                category = row.item.categoryId?.let(state.categoriesById::get),
                onClick = { editingId = row.item.id },
                modifier = Modifier.animateItem().enterAnimation(index + 1),
            )
        }
    }

    if (editingId >= 0L) {
        val existing = state.rows.firstOrNull { it.item.id == editingId }?.item
        val isFirst = state.rows.isEmpty()
        RecurringEditorDialog(
            existing = existing,
            wallets = state.wallets,
            categories = state.categories,
            onDismiss = { editingId = -1L },
            onSave = { draft, showError ->
                viewModel.save(draft) { ok ->
                    if (ok) {
                        editingId = -1L
                        scope.launch { snackbar.showSnackbar(msgSaved) }
                        if (isFirst && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    } else {
                        showError()
                    }
                }
            },
            onDelete = existing?.let { e -> { viewModel.delete(e.id); editingId = -1L } },
        )
    }

    if (confirmingDueId >= 0L) {
        val d = state.due.firstOrNull { it.due.id == confirmingDueId }
        if (d != null) {
            ConfirmDueDialog(
                d = d,
                onDismiss = { confirmingDueId = -1L },
                onConfirm = { amount ->
                    viewModel.confirm(d.due.id, amount) { ok ->
                        confirmingDueId = -1L
                        scope.launch { snackbar.showSnackbar(if (ok) msgAdded else msgAddFailed) }
                    }
                },
            )
        }
    }
}

@Composable
private fun frequencyLabel(f: RecurFrequency): String = stringResource(
    when (f) {
        RecurFrequency.WEEKLY -> R.string.freq_weekly
        RecurFrequency.MONTHLY -> R.string.freq_monthly
        RecurFrequency.YEARLY -> R.string.freq_yearly
    }
)

@Composable
private fun signedAmount(r: RecurringEntity, minor: Long = r.amountMinor): String =
    money(if (r.type == TxType.EXPENSE) -minor else minor, r.currency, signed = true)

@Composable
private fun DueCard(d: DueWithRecurring, wallet: WalletEntity?, onAdd: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val r = d.recurring
    GlassCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconBadge(Icons.Rounded.NotificationsActive, g.accent)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, style = MaterialTheme.typography.titleSmall, color = g.textPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        buildString {
                            append(stringResource(R.string.recurring_due_on, dateLabel(LocalDate.ofEpochDay(d.due.dueEpochDay))))
                            if (wallet != null) append(" · ").append(walletName(wallet))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = g.textSecondary,
                    )
                }
                Text(signedAmount(r), style = MaterialTheme.typography.titleSmall.tabular(), color = if (r.type == TxType.EXPENSE) g.textPrimary else g.income)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onSkip, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.recurring_skip), color = g.textPrimary)
                }
                Button(
                    onClick = onAdd,
                    colors = ButtonDefaults.buttonColors(containerColor = g.accent, contentColor = g.onAccent),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.review_add)) }
            }
        }
    }
}

@Composable
private fun RecurringCard(row: RecurringRow, wallet: WalletEntity?, category: CategoryEntity?, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val r = row.item
    val isExpense = r.type == TxType.EXPENSE
    val icon = if (isExpense) categoryIcon(category?.iconKey ?: "other") else Icons.Rounded.ArrowDownward
    val tint = if (isExpense) accentFor(category?.colorIndex ?: 10) else g.income
    val next = row.next
    GlassCard(modifier.fillMaxWidth(), onClick = onClick) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(r.title, style = MaterialTheme.typography.titleSmall, color = g.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    buildString {
                        append(frequencyLabel(r.frequency))
                        append(" · ")
                        append(
                            if (next != null) stringResource(R.string.recurring_next, dateLabel(next.date))
                            else stringResource(R.string.recurring_ended)
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = g.textSecondary,
                )
                Text(
                    buildString {
                        append(stringResource(if (r.autoAdd) R.string.recurring_mode_auto else R.string.recurring_mode_remind))
                        if (wallet != null) append(" · ").append(walletName(wallet))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = g.textSecondary,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(signedAmount(r), style = MaterialTheme.typography.titleSmall.tabular(), color = if (isExpense) g.textPrimary else g.income)
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = g.textSecondary)
        }
    }
}

@Composable
private fun ConfirmDueDialog(d: DueWithRecurring, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    val r = d.recurring
    var text by rememberSaveable { mutableStateOf(plainAmount(r.amountMinor, r.currency)) }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(r.title) },
        text = {
            Column {
                Text(
                    stringResource(R.string.recurring_due_on, dateLabel(LocalDate.ofEpochDay(d.due.dueEpochDay))),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(12.dp))
                AmountField(
                    value = text,
                    onValueChange = { text = it; error = false },
                    label = stringResource(R.string.recurring_amount_this_time),
                    currency = r.currency,
                    error = if (error) stringResource(R.string.error_amount) else null,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = Money.parseInput(text, r.currency)
                if (minor == null || minor <= 0L) error = true else onConfirm(minor)
            }) { Text(stringResource(R.string.review_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private enum class DatePick { START, END }

@Composable
private fun RecurringEditorDialog(
    existing: RecurringEntity?,
    wallets: List<WalletEntity>,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSave: (RecurringDraft, showError: () -> Unit) -> Unit,
    onDelete: (() -> Unit)?,
) {
    val g = LocalGlass.current
    val today = remember { LocalDate.now() }
    var title by rememberSaveable { mutableStateOf(existing?.title ?: "") }
    var type by rememberSaveable { mutableStateOf(existing?.type ?: TxType.EXPENSE) }
    var walletId by rememberSaveable { mutableStateOf(existing?.walletId ?: wallets.firstOrNull()?.id ?: -1L) }
    var categoryId by rememberSaveable { mutableStateOf(existing?.categoryId ?: -1L) }
    var frequency by rememberSaveable { mutableStateOf(existing?.frequency ?: RecurFrequency.MONTHLY) }
    var startDay by rememberSaveable { mutableStateOf(existing?.startEpochDay ?: today.toEpochDay()) }
    var endDay by rememberSaveable { mutableStateOf(existing?.endEpochDay ?: -1L) }
    var autoAdd by rememberSaveable { mutableStateOf(existing?.autoAdd ?: false) }
    val wallet = wallets.firstOrNull { it.id == walletId }
    val currency = wallet?.currency ?: existing?.currency ?: com.kubrobe.orbi.domain.CurrencyCode.UZS
    var amountText by rememberSaveable { mutableStateOf(existing?.let { plainAmount(it.amountMinor, it.currency) } ?: "") }
    var picking by remember { mutableStateOf<DatePick?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    // Errors appear only after Save is pressed, next to the field they belong to.
    var titleError by remember { mutableStateOf(false) }
    var amountError by remember { mutableStateOf(false) }
    var categoryError by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf(false) }

    val start = LocalDate.ofEpochDay(startDay)
    val end = endDay.takeIf { it >= 0 }?.let(LocalDate::ofEpochDay)
    // An existing schedule keeps its start date even if it's in the past; a changed one starts today or later.
    val minStart = if (existing != null && existing.startEpochDay < today.toEpochDay()) LocalDate.ofEpochDay(existing.startEpochDay) else today

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (existing == null) R.string.recurring_new else R.string.recurring_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(40); titleError = false },
                    label = { Text(stringResource(R.string.recurring_name)) },
                    placeholder = { Text(stringResource(R.string.recurring_name_hint)) },
                    singleLine = true,
                    isError = titleError,
                    supportingText = if (titleError) {
                        { Text(stringResource(R.string.recurring_error_name)) }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassChip(stringResource(R.string.type_expense), selected = type == TxType.EXPENSE, onClick = { type = TxType.EXPENSE })
                    GlassChip(stringResource(R.string.type_topup), selected = type == TxType.TOP_UP, onClick = { type = TxType.TOP_UP; categoryError = false })
                }
                AmountField(
                    value = amountText,
                    onValueChange = { amountText = it; amountError = false },
                    label = stringResource(R.string.recurring_amount),
                    currency = currency,
                    error = if (amountError) stringResource(R.string.error_amount) else null,
                )
                Label(stringResource(R.string.field_wallet))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    wallets.forEach { w ->
                        GlassChip(walletName(w), selected = w.id == walletId, onClick = { walletId = w.id }, icon = walletIcon(w.type))
                    }
                }
                if (type == TxType.EXPENSE) {
                    Label(stringResource(R.string.field_category))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.forEach { c ->
                            GlassChip(categoryName(c), selected = c.id == categoryId, onClick = { categoryId = c.id; categoryError = false }, icon = categoryIcon(c.iconKey))
                        }
                    }
                    if (categoryError) Text(stringResource(R.string.error_category), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Label(stringResource(R.string.recurring_repeats))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecurFrequency.entries.forEach { f ->
                        GlassChip(frequencyLabel(f), selected = f == frequency, onClick = { frequency = f })
                    }
                }
                DateRow(stringResource(R.string.recurring_first_date), dateLabel(start)) { picking = DatePick.START }
                DateRow(
                    stringResource(R.string.recurring_end_date),
                    end?.let { dateLabel(it) } ?: stringResource(R.string.recurring_end_never),
                ) { picking = DatePick.END }
                if (end != null) {
                    TextButton(onClick = { endDay = -1L }) { Text(stringResource(R.string.recurring_end_clear), color = g.accent) }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(value = autoAdd, role = Role.Switch, onValueChange = { autoAdd = it }),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.recurring_auto), style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(if (autoAdd) R.string.recurring_auto_on_help else R.string.recurring_auto_off_help),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(checked = autoAdd, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = g.accent, checkedThumbColor = g.onAccent))
                }
                if (saveError) Text(stringResource(R.string.recurring_error_save), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                if (onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Text(stringResource(R.string.recurring_delete), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val minor = Money.parseInput(amountText, currency)
                titleError = title.isBlank()
                amountError = minor == null || minor <= 0L
                categoryError = type == TxType.EXPENSE && categories.none { it.id == categoryId }
                saveError = wallet == null
                if (!titleError && !amountError && !categoryError && wallet != null && minor != null) {
                    onSave(
                        RecurringDraft(
                            id = existing?.id,
                            title = title,
                            walletId = wallet.id,
                            categoryId = if (type == TxType.EXPENSE) categoryId else null,
                            type = type,
                            amountMinor = minor,
                            frequency = frequency,
                            start = start,
                            end = end,
                            autoAdd = autoAdd,
                        )
                    ) { saveError = true }
                }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )

    when (picking) {
        DatePick.START -> OrbiDateDialog(
            initial = start,
            min = minStart,
            max = end,
            onDismiss = { picking = null },
            onPicked = { startDay = it.toEpochDay(); picking = null },
        )
        DatePick.END -> OrbiDateDialog(
            initial = end ?: start.plusYears(1),
            min = maxOf(start, today),
            max = null,
            onDismiss = { picking = null },
            onPicked = { endDay = it.toEpochDay(); picking = null },
        )
        null -> Unit
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.recurring_delete)) },
            text = { Text(stringResource(R.string.recurring_delete_body)) },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) {
                    Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun Label(text: String) {
    Text(text, style = MaterialTheme.typography.labelLarge, color = LocalGlass.current.textSecondary)
}

@Composable
private fun DateRow(label: String, value: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Icon(Icons.Rounded.CalendarMonth, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
