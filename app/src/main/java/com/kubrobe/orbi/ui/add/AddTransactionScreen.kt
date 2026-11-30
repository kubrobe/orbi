package com.kubrobe.orbi.ui.add

import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import com.kubrobe.orbi.ui.components.GlassChip
import com.kubrobe.orbi.ui.theme.LocalGlass
import com.kubrobe.orbi.ui.theme.display
import com.kubrobe.orbi.ui.theme.LocalReducedMotion
import com.kubrobe.orbi.ui.components.animatedLong
import com.kubrobe.orbi.ui.components.rememberHaptics
import kotlinx.coroutines.delay
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kubrobe.orbi.R
import com.kubrobe.orbi.data.db.CategoryEntity
import com.kubrobe.orbi.data.db.TxType
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.Money
import com.kubrobe.orbi.ui.AppViewModelProvider
import com.kubrobe.orbi.ui.components.topUpSourceRes
import com.kubrobe.orbi.data.db.TopUpSource
import com.kubrobe.orbi.ui.components.IconBadge
import com.kubrobe.orbi.ui.components.categoryIcon
import com.kubrobe.orbi.ui.components.categoryName
import com.kubrobe.orbi.ui.components.dayLabel
import com.kubrobe.orbi.ui.components.money
import com.kubrobe.orbi.ui.components.walletIcon
import com.kubrobe.orbi.ui.components.walletName
import com.kubrobe.orbi.ui.theme.GlassCard
import com.kubrobe.orbi.ui.theme.GlassShapeSmall
import com.kubrobe.orbi.ui.theme.accentFor
import com.kubrobe.orbi.ui.theme.tabular
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun AddTransactionScreen(
    onBack: () -> Unit,
    onSaved: (TxType) -> Unit,
    viewModel: AddTransactionViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val form = state.form
    val g = LocalGlass.current
    val haptics = rememberHaptics()
    val reduced = LocalReducedMotion.current
    val currentOnSaved by rememberUpdatedState(onSaved)
    var cameraUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val pickLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia(),
    ) { uri -> if (uri != null) viewModel.attachReceipt(uri) }
    val cameraLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.TakePicture(),
    ) { ok -> if (ok) cameraUri?.let(viewModel::attachReceipt) }
    val voice = rememberVoiceInput(onHeard = viewModel::onVoice)
    val density = LocalDensity.current

    // The save moment: the amount shrinks and flies down into the wallet, the wallet pulses and its
    // balance counts down (animatedLong on the chip), then the sheet closes. ~0.6 s in total.
    val fly = remember { Animatable(0f) }
    val pulse = remember { Animatable(1f) }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(form.savedType) {
        val type = form.savedType ?: return@LaunchedEffect
        saved = true
        haptics.confirm()
        if (!reduced) {
            fly.animateTo(1f, tween(360, easing = CubicBezierEasing(0.5f, -0.25f, 0.3f, 1f)))
            pulse.snapTo(1.08f)
            pulse.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 500f))
            delay(160)
        }
        currentOnSaved(type)
    }
    // A refused save (empty amount, no category...) gets a short "no" buzz.
    LaunchedEffect(form.error) { if (form.error != null) haptics.reject() }

    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    // The keypad can fold away so the whole category list stays reachable; the Save button never moves.
    var keypadOpen by rememberSaveable { mutableStateOf(true) }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Top bar
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back), tint = g.textPrimary)
            }
            Crossfade(targetState = form.type, label = "title") { type ->
                Text(
                    stringResource(
                        when {
                            form.editing -> R.string.add_title_edit
                            type == TxType.EXPENSE -> R.string.add_title_expense
                            else -> R.string.add_title_topup
                        },
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    color = g.textPrimary,
                )
            }
        }

        // Scrollable middle: type, amount, wallet, category, note, date
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // An existing transaction keeps its direction; to flip it, delete it and add a new one.
            if (!form.editing) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(
                    label = stringResource(R.string.type_expense),
                    selected = form.type == TxType.EXPENSE,
                    onClick = { viewModel.onType(TxType.EXPENSE) },
                )
                GlassChip(
                    label = stringResource(R.string.type_topup),
                    selected = form.type == TxType.TOP_UP,
                    onClick = { viewModel.onType(TxType.TOP_UP) },
                )
            }

            AmountDisplay(
                form.amountText, state.currency, form.type,
                Modifier.graphicsLayer {
                    val p = fly.value
                    translationY = p * with(density) { 170.dp.toPx() }
                    scaleX = 1f - 0.75f * p
                    scaleY = 1f - 0.75f * p
                    alpha = 1f - p * p
                }.clickable(onClickLabel = stringResource(R.string.keypad_show)) { if (!keypadOpen) { haptics.tick(); keypadOpen = true } },
            )

            AnimatedVisibility(visible = form.error != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Text(
                    form.error?.let { stringResource(it) } ?: "",
                    color = g.expense,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }

            Text(stringResource(R.string.field_wallet), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(state.wallets, key = { it.wallet.id }) { w ->
                    val selected = w.wallet.id == state.selectedWallet?.wallet?.id
                    GlassChip(
                        label = "${walletName(w.wallet)} · ${money(animatedLong(w.balanceMinor), w.wallet.currency)}",
                        selected = selected,
                        onClick = { viewModel.onWallet(w.wallet.id) },
                        icon = walletIcon(w.wallet.type),
                        modifier = if (selected) Modifier.graphicsLayer { scaleX = pulse.value; scaleY = pulse.value } else Modifier,
                    )
                }
            }

            AnimatedVisibility(visible = form.type == TxType.EXPENSE) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.field_category), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                    CategoryGrid(state.categories, form.categoryId) { id ->
                        // Amount is usually typed first: once there is one, fold the keypad away so the choice is visible.
                        if (form.amountText.isNotEmpty()) keypadOpen = false
                        viewModel.onCategory(id)
                    }
                }
            }

            AnimatedVisibility(visible = form.type == TxType.TOP_UP) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.field_topup_source), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TopUpSource.entries.toList(), key = { it.name }) { s ->
                            GlassChip(
                                label = stringResource(topUpSourceRes(s)),
                                selected = form.topUpSource == s,
                                onClick = { viewModel.onTopUpSource(s) },
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = form.note,
                onValueChange = viewModel::onNote,
                label = { Text(stringResource(R.string.field_note)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                shape = GlassShapeSmall,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = g.accent,
                    unfocusedBorderColor = g.glassBorderTop,
                    focusedLabelColor = g.accent,
                    unfocusedLabelColor = g.textSecondary,
                    focusedTextColor = g.textPrimary,
                    unfocusedTextColor = g.textPrimary,
                    cursorColor = g.accent,
                    focusedContainerColor = g.glassFillTop,
                    unfocusedContainerColor = g.glassFillBottom,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            if (form.type == TxType.EXPENSE) {
                val aiHint by viewModel.aiHint.collectAsStateWithLifecycle()
                val categoryNames = state.categories.map { it.id to categoryName(it) }
                LaunchedEffect(form.note, form.type) {
                    kotlinx.coroutines.delay(800)
                    viewModel.suggestCategory(form.note, categoryNames)
                }
                if (form.note.trim().length >= 3) AiCategoryHint(aiHint, state.categories, form.categoryId, viewModel::acceptSuggestion)
            }

            if (form.type != TxType.TOP_UP) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(R.string.voice_title), style = MaterialTheme.typography.labelLarge, color = g.textSecondary)
                    androidx.compose.foundation.layout.FlowRow(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        GlassChip("O‘zbekcha", selected = false, onClick = { voice.start("uz-UZ") }, icon = Icons.Rounded.Mic)
                        GlassChip("Русский", selected = false, onClick = { voice.start("ru-RU") }, icon = Icons.Rounded.Mic)
                        GlassChip("English", selected = false, onClick = { voice.start("en-US") }, icon = Icons.Rounded.Mic)
                    }
                    if (voice.listening) Text(stringResource(R.string.voice_listening), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
                    voice.problem?.let { Text(stringResource(it, voice.errorCode ?: 0), style = MaterialTheme.typography.bodySmall, color = g.expense) }
                }
            }

            if (form.type == TxType.EXPENSE) {
                ReceiptAttach(
                    receiptName = form.receiptName,
                    busy = form.receiptBusy,
                    failed = form.receiptFailed,
                    scanBusy = form.scanBusy,
                    scanFailed = form.scanFailed,
                    scanTotal = form.scanResult?.totalMinor?.let { com.kubrobe.orbi.ui.components.money(it, state.currency) },
                    scanMerchant = form.scanResult?.merchant,
                    scanFound = form.scanResult != null,
                    onScan = viewModel::scanReceipt,
                    onAcceptScan = viewModel::acceptScan,
                    onDismissScan = viewModel::dismissScan,
                    load = viewModel::loadReceipt,
                    onCamera = {
                        val target = viewModel.cameraTarget()
                        cameraUri = target
                        cameraLauncher.launch(target)
                    },
                    onGallery = { pickLauncher.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    onRemove = viewModel::removeReceipt,
                )
            }

            GlassChip(
                label = "${stringResource(R.string.field_date)}: ${dayLabel(form.date)}",
                selected = false,
                onClick = { showDatePicker = true },
                icon = Icons.Rounded.CalendarMonth,
            )
            Spacer(Modifier.height(4.dp))
        }

        // Fixed bottom: keypad + save
        KeypadToggle(open = keypadOpen, onClick = { haptics.tick(); keypadOpen = !keypadOpen })
        AnimatedVisibility(
            visible = keypadOpen,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Keypad(
                allowDecimal = state.currency.decimals > 0,
                onKey = { key ->
                    haptics.tap()
                    viewModel.onKey(key)
                },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        SaveButton(
            saving = form.saving,
            done = saved,
            onClick = viewModel::save,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }

    if (showDatePicker) {
        DateDialog(
            initial = form.date,
            onDismiss = { showDatePicker = false },
            onPicked = {
                viewModel.onDate(it)
                showDatePicker = false
            },
        )
    }
}

@Composable
private fun AmountDisplay(amountText: String, currency: CurrencyCode, type: TxType, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val shown = Money.formatInput(amountText, currency)
    val suffix = when (currency) {
        CurrencyCode.UZS -> stringResource(R.string.currency_uzs)
        else -> currency.symbol
    }
    val sign = if (type == TxType.EXPENSE) "−" else "+"
    // Every key press gives the number a small spring "pop".
    val reduced = LocalReducedMotion.current
    val pop = remember { Animatable(1f) }
    LaunchedEffect(amountText) {
        if (!reduced && amountText.isNotEmpty()) {
            pop.snapTo(1.06f)
            pop.animateTo(1f, spring(dampingRatio = 0.4f, stiffness = 700f))
        }
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = if (currency == CurrencyCode.UZS) "$sign$shown" else "$sign$suffix$shown",
            style = MaterialTheme.typography.displayMedium.display(),
            color = if (amountText.isEmpty()) g.textSecondary else g.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .graphicsLayer { scaleX = pop.value; scaleY = pop.value }
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
        if (currency == CurrencyCode.UZS) {
            Text(suffix, style = MaterialTheme.typography.titleMedium, color = g.textSecondary)
        }
    }
}

@Composable
private fun CategoryGrid(categories: List<CategoryEntity>, selectedId: Long?, onSelect: (Long) -> Unit) {
    // A simple 4-column grid built from Rows (the parent already scrolls, so no lazy grid inside it).
    val rows = categories.chunked(4)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { category ->
                    CategoryCell(category, selected = category.id == selectedId, onClick = { onSelect(category.id) }, modifier = Modifier.weight(1f))
                }
                repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun CategoryCell(category: CategoryEntity, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val tint = accentFor(category.colorIndex)
    val shape = RoundedCornerShape(18.dp)
    val name = categoryName(category)
    val isSelected = selected
    val haptics = rememberHaptics()
    Column(
        modifier
            .clip(shape)
            .background(if (isSelected) tint.copy(alpha = 0.22f) else g.glassFillBottom)
            .border(if (isSelected) 2.dp else 1.dp, if (isSelected) tint else g.glassBorderBottom, shape)
            .semantics { this.selected = isSelected }
            .clickable(role = Role.RadioButton, onClick = { if (!isSelected) haptics.tick(); onClick() })
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .heightIn(min = 72.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconBadge(categoryIcon(category.iconKey), tint, size = 36.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            name,
            style = MaterialTheme.typography.labelSmall,
            color = g.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun Keypad(allowDecimal: Boolean, onKey: (Char) -> Unit, modifier: Modifier = Modifier) {
    val keys = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf(if (allowDecimal) '.' else ' ', '0', '⌫'),
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        keys.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { key ->
                    if (key == ' ') {
                        Spacer(Modifier.weight(1f).height(48.dp))
                    } else {
                        KeypadKey(key, onKey, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** Thin bar above the keypad: fold it away to see more of the form, bring it back with one tap. */
@Composable
private fun KeypadToggle(open: Boolean, onClick: () -> Unit) {
    val g = LocalGlass.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (open) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
            contentDescription = null,
            tint = g.textSecondary,
        )
        Spacer(Modifier.width(6.dp))
        Text(
            stringResource(if (open) R.string.keypad_hide else R.string.keypad_show),
            style = MaterialTheme.typography.labelLarge,
            color = g.textSecondary,
        )
    }
}

@Composable
private fun KeypadKey(key: Char, onKey: (Char) -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val description = when (key) {
        '⌫' -> stringResource(R.string.keypad_delete)
        '.' -> stringResource(R.string.keypad_decimal)
        else -> key.toString()
    }
    GlassCard(
        modifier = modifier.height(48.dp).semantics { contentDescription = description },
        shape = GlassShapeSmall,
        onClick = { onKey(key) },
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (key == '⌫') {
                Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = null, tint = g.textPrimary)
            } else {
                Text(key.toString(), style = MaterialTheme.typography.titleLarge.tabular(), color = g.textPrimary)
            }
        }
    }
}

@Composable
private fun SaveButton(saving: Boolean, done: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val g = LocalGlass.current
    val reduced = LocalReducedMotion.current
    val shape = RoundedCornerShape(50)
    // On success the button turns green and the check pops in with a spring.
    val fill by animateColorAsState(if (done) g.income else g.accent, label = "saveFill")
    val checkScale by animateFloatAsState(
        targetValue = if (done) 1.25f else 1f,
        animationSpec = if (reduced) snap() else spring(dampingRatio = 0.35f, stiffness = 400f),
        label = "saveCheck",
    )
    val onFill = if (done) (if (g.isDark) Color(0xFF04201A) else Color.White) else g.onAccent
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(fill)
            .clickable(enabled = !saving && !done, role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (saving && !done) {
            CircularProgressIndicator(color = g.onAccent, strokeWidth = 2.dp, modifier = Modifier.size(22.dp))
        } else {
            Icon(
                Icons.Rounded.Check,
                contentDescription = null,
                tint = onFill,
                modifier = Modifier.graphicsLayer { scaleX = checkScale; scaleY = checkScale },
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (done) R.string.action_saved else R.string.action_save), style = MaterialTheme.typography.titleMedium, color = onFill)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateDialog(initial: LocalDate, onDismiss: () -> Unit, onPicked: (LocalDate) -> Unit) {
    // DatePicker works in UTC millis; convert carefully so the chosen day never shifts.
    val todayUtcEnd = remember { LocalDate.now().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis < todayUtcEnd
        },
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = {
                val millis = state.selectedDateMillis
                if (millis != null) onPicked(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()) else onDismiss()
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    ) {
        DatePicker(state = state)
    }
}


/** Attach a receipt photo: from the camera or the gallery. The photo is kept privately inside Orbi. */
@Composable
private fun ReceiptAttach(
    receiptName: String?,
    busy: Boolean,
    failed: Boolean,
    scanBusy: Boolean,
    scanFailed: Boolean,
    scanTotal: String?,
    scanMerchant: String?,
    scanFound: Boolean,
    onScan: () -> Unit,
    onAcceptScan: () -> Unit,
    onDismissScan: () -> Unit,
    load: suspend (String) -> android.graphics.Bitmap?,
    onCamera: () -> Unit,
    onGallery: () -> Unit,
    onRemove: () -> Unit,
) {
    val g = LocalGlass.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (receiptName != null) {
                Box(Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))) {
                    com.kubrobe.orbi.ui.components.ReceiptImage(receiptName, load, stringResource(R.string.receipt_photo), Modifier.matchParentSize())
                }
                Text(stringResource(R.string.receipt_attached), style = MaterialTheme.typography.bodyMedium, color = g.textPrimary, modifier = Modifier.weight(1f))
                TextButton(onClick = onRemove) { Text(stringResource(R.string.receipt_remove), color = g.expense) }
            } else {
                GlassChip(stringResource(R.string.receipt_camera), selected = false, onClick = onCamera, icon = Icons.Rounded.PhotoCamera)
                GlassChip(stringResource(R.string.receipt_gallery), selected = false, onClick = onGallery, icon = Icons.Rounded.Image)
            }
        }
        if (receiptName != null && !scanFound) {
            GlassChip(
                stringResource(if (scanBusy) R.string.receipt_scanning else R.string.receipt_scan),
                selected = false,
                onClick = { if (!scanBusy) onScan() },
                icon = Icons.Rounded.DocumentScanner,
            )
        }
        if (scanFound) {
            val found = listOfNotNull(scanTotal, scanMerchant).joinToString(" · ")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.receipt_found, found), style = MaterialTheme.typography.bodyMedium, color = g.textPrimary, modifier = Modifier.weight(1f))
                TextButton(onClick = onAcceptScan) { Text(stringResource(R.string.receipt_use)) }
                TextButton(onClick = onDismissScan) { Text(stringResource(R.string.receipt_ignore), color = g.textSecondary) }
            }
        }
        if (scanFailed) Text(stringResource(R.string.receipt_scan_failed), style = MaterialTheme.typography.bodySmall, color = g.expense)
        if (busy) Text(stringResource(R.string.receipt_saving), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
        if (failed) Text(stringResource(R.string.receipt_failed), style = MaterialTheme.typography.bodySmall, color = g.expense)
    }
}

@Composable
private fun AiCategoryHint(hint: AddAi, categories: List<CategoryEntity>, chosenId: Long?, onAccept: (Long) -> Unit) {
    val g = LocalGlass.current
    when (hint) {
        AddAi.Off, AddAi.Idle -> Unit
        AddAi.NeedsSharing -> Text(stringResource(R.string.review_ai_needs_sharing), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
        AddAi.Loading -> Text(stringResource(R.string.review_ai_thinking), style = MaterialTheme.typography.bodySmall, color = g.textSecondary)
        is AddAi.Suggested -> if (hint.categoryId != chosenId) {
            val name = categories.firstOrNull { it.id == hint.categoryId }?.let { categoryName(it) } ?: return
            GlassChip(
                label = stringResource(R.string.add_ai_use, name),
                selected = false,
                onClick = { onAccept(hint.categoryId) },
                icon = Icons.Rounded.AutoAwesome,
            )
        }
    }
}
