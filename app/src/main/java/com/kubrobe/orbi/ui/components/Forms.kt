package com.kubrobe.orbi.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.kubrobe.orbi.R
import com.kubrobe.orbi.domain.CurrencyCode
import com.kubrobe.orbi.domain.Money
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * Money input with a visible label, the currency as suffix and helper / error text below.
 * Forgiving: spaces and commas people type out of habit are dropped.
 */
@Composable
fun AmountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    currency: CurrencyCode,
    modifier: Modifier = Modifier,
    error: String? = null,
    helper: String? = null,
) {
    val message = error ?: helper
    OutlinedTextField(
        value = value,
        onValueChange = { raw -> onValueChange(raw.filter { it.isDigit() || it == '.' }.take(Money.MAX_INPUT_WHOLE_DIGITS + 3)) },
        label = { Text(label) },
        suffix = { Text(if (currency == CurrencyCode.UZS) stringResource(R.string.currency_uzs) else currency.symbol) },
        singleLine = true,
        isError = error != null,
        supportingText = if (message != null) {
            { Text(message) }
        } else null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Minor units → plain editable text: 1250 USD cents → "12.50", 300000 UZS → "300000". */
fun plainAmount(minor: Long, currency: CurrencyCode): String =
    if (minor <= 0L) "" else BigDecimal.valueOf(minor).movePointLeft(currency.decimals).toPlainString()

/** Localized medium date, e.g. "1 Dec 2026" / "1 дек. 2026 г.". */
@Composable
fun dateLabel(date: LocalDate): String =
    date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(currentLocale()))

/**
 * Date picker limited to [min]..[max] (either may be null). DatePicker works in UTC millis,
 * so days are converted in UTC to never shift by one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrbiDateDialog(
    initial: LocalDate,
    min: LocalDate?,
    max: LocalDate?,
    onDismiss: () -> Unit,
    onPicked: (LocalDate) -> Unit,
) {
    fun utc(d: LocalDate) = d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    val minMillis = remember(min) { min?.let(::utc) }
    val maxMillis = remember(max) { max?.let(::utc) }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = utc(initial),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                (minMillis == null || utcTimeMillis >= minMillis) && (maxMillis == null || utcTimeMillis <= maxMillis)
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
