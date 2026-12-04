package com.lucrometro.ui.simulator

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lucrometro.R
import com.lucrometro.data.SimYear
import com.lucrometro.data.simulate
import com.lucrometro.ui.common.QuoteFormats
import com.lucrometro.ui.common.parseDecimal
import com.lucrometro.ui.common.rememberQuoteFormats
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import kotlin.math.roundToInt

private const val EUR = "EUR"
private const val MAX_AMOUNT = 100_000_000.0
private const val MAX_GROWTH = 15.0
private const val MAX_YEARS = 40
private const val DEFAULT_YEARS = 20

/** MSCI World Index in EUR, net returns, annualized, as of 2026-10-30 (decision 0060). Update by hand, with the source line. */
private val PRESETS = listOf(
    R.string.sim_preset_since_2000 to 6.68,
    R.string.sim_preset_10_years to 12.74,
    R.string.sim_preset_5_years to 11.29,
)

/**
 * The growth simulator (decisions 0060, 0061), private only. [portfolioValue] pre-fills the starting amount: 0 with no
 * holdings, null while the portfolio is still loading.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimulatorScreen(portfolioValue: Double?, onBack: () -> Unit) {
    val formats = rememberQuoteFormats()
    val separator = DecimalFormatSymbols.getInstance(LocalConfiguration.current.locales[0])
    val start = rememberTextFieldState()
    val added = rememberTextFieldState()
    // The pre-fill as written, once (empty with no holdings): never overwritten, and its note holds while unchanged.
    var prefill by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(portfolioValue != null) {
        if (portfolioValue != null && prefill == null) {
            val text = if (portfolioValue == 0.0) {
                ""
            } else {
                BigDecimal.valueOf(portfolioValue).setScale(2, RoundingMode.HALF_UP)
                    .toPlainString().replace('.', separator.decimalSeparator.commaOrDot())
            }
            start.setTextAndPlaceCursorAtEnd(text)
            prefill = text
        }
    }
    var growth by rememberSaveable { mutableDoubleStateOf(PRESETS.first().second) }
    var years by rememberSaveable { mutableIntStateOf(DEFAULT_YEARS) }
    var editingGrowth by rememberSaveable { mutableStateOf(false) }
    var editingYears by rememberSaveable { mutableStateOf(false) }

    val startAmount = amount(start)
    val addedAmount = amount(added)
    val projection = remember(startAmount, addedAmount, growth, years) {
        if (startAmount <= MAX_AMOUNT && addedAmount <= MAX_AMOUNT) simulate(startAmount, addedAmount, growth, years) else null
    }
    val last = projection?.last()
    val empty = last != null && last.value == 0.0
    val thisYear = LocalDate.now().year

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sim_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        if (prefill == null) return@Scaffold
        LazyColumn(
            Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).consumeWindowInsets(padding).imePadding(),
            contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 16.dp),
        ) {
            item { ResultCard(last, years, thisYear + years, formats) }
            item {
                Row(
                    Modifier
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.large)
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AmountField(
                        start,
                        stringResource(R.string.sim_start),
                        when {
                            start.text.toString() != prefill -> ""
                            prefill.isNullOrEmpty() -> stringResource(R.string.sim_no_holdings)
                            else -> stringResource(R.string.sim_portfolio_today)
                        },
                        startAmount,
                        separator,
                        ImeAction.Next,
                        Modifier.weight(1f),
                    )
                    AmountField(
                        added,
                        stringResource(R.string.sim_added),
                        stringResource(R.string.sim_a_month, formats.wholeNumber(addedAmount / 12)),
                        addedAmount,
                        separator,
                        ImeAction.Done,
                        Modifier.weight(1f),
                    )
                }
            }
            item {
                Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
                    val percent = stringResource(R.string.portfolio_weight, formats.changeMagnitude(growth))
                    SliderInput(
                        label = stringResource(R.string.sim_growth),
                        shown = percent,
                        value = growth.toFloat(),
                        range = 0f..MAX_GROWTH.toFloat(),
                        // To a tenth while dragging; a preset or a typed value keeps its two decimals.
                        onValueChange = { growth = (it * 10).roundToInt() / 10.0 },
                        onEdit = { editingGrowth = true },
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((label, preset) in PRESETS) {
                            val selected = growth == preset
                            FilterChip(
                                selected = selected,
                                onClick = { growth = preset },
                                label = { Text(stringResource(label, formats.changeMagnitude(preset))) },
                                leadingIcon = if (selected) {
                                    { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp)) }
                                } else {
                                    null
                                },
                            )
                        }
                    }
                    Text(
                        stringResource(R.string.sim_source),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    SliderInput(
                        label = stringResource(R.string.sim_years),
                        shown = years.toString(),
                        value = years.toFloat(),
                        range = 1f..MAX_YEARS.toFloat(),
                        onValueChange = { years = it.roundToInt() },
                        onEdit = { editingYears = true },
                    )
                }
            }
            if (projection == null || empty) {
                item {
                    Text(
                        stringResource(if (projection == null) R.string.sim_fix_field else R.string.sim_enter_amount),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                    )
                }
            } else {
                item {
                    Text(
                        stringResource(R.string.sim_year_by_year),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp).semantics { heading() },
                    )
                }
                items(projection, key = { it.year }) { YearRow(it, thisYear + it.year, formats) }
            }
        }
    }

    if (editingGrowth) {
        NumberDialog(
            title = stringResource(R.string.sim_growth),
            label = stringResource(R.string.sim_percent),
            hint = stringResource(R.string.sim_growth_range),
            initial = BigDecimal.valueOf(growth).stripTrailingZeros().toPlainString()
                .replace('.', separator.decimalSeparator.commaOrDot()),
            separator = separator,
            keyboard = KeyboardType.Decimal,
            // To the two decimals shown.
            parse = { text -> parseDecimal(text)?.takeIf { it <= MAX_GROWTH }?.let { (it * 100).roundToInt() / 100.0 } },
            onSet = { growth = it },
            onClose = { editingGrowth = false },
        )
    }
    if (editingYears) {
        NumberDialog(
            title = stringResource(R.string.sim_years),
            label = stringResource(R.string.sim_years_field),
            hint = stringResource(R.string.sim_years_range),
            initial = years.toString(),
            separator = separator,
            keyboard = KeyboardType.Number,
            parse = { text -> text.toIntOrNull()?.takeIf { it in 1..MAX_YEARS }?.toDouble() },
            onSet = { years = it.toInt() },
            onClose = { editingYears = false },
        )
    }
}

/** An empty field counts as 0. */
private fun amount(state: TextFieldState): Double = parseDecimal(state.text.toString()) ?: 0.0

/** parseDecimal reads only a dot or a comma: any other locale's decimal mark is typed as a dot. */
private fun Char.commaOrDot(): Char = if (this == ',') ',' else '.'

/**
 * Digits and one decimal mark, written as the locale's: a dot or comma typed as a thousands separator shows up as
 * decimals at once instead of being read that way unseen.
 */
private fun decimalInput(separator: DecimalFormatSymbols) = InputTransformation {
    val mark = separator.decimalSeparator.commaOrDot()
    val text = asCharSequence().toString()
    if (text.any { !it.isDigit() && it != '.' && it != ',' } || text.count { it == '.' || it == ',' } > 1) {
        revertAllChanges()
    } else {
        val at = text.indexOfFirst { it == '.' || it == ',' }
        if (at >= 0 && text[at] != mark) replace(at, at + 1, mark.toString())
    }
}

/** Thousands separators on screen only, and the locale's decimal mark even if it changed since the text was typed. */
private fun grouped(separator: DecimalFormatSymbols) = OutputTransformation {
    val mark = asCharSequence().indexOfFirst { it == '.' || it == ',' }
    if (mark >= 0) replace(mark, mark + 1, separator.decimalSeparator.commaOrDot().toString())
    var at = asCharSequence().indexOfFirst { !it.isDigit() }.let { if (it < 0) length else it } - 3
    while (at > 0) {
        insert(at, separator.groupingSeparator.toString())
        at -= 3
    }
}

@Composable
private fun AmountField(
    state: TextFieldState,
    label: String,
    supporting: String,
    value: Double,
    separator: DecimalFormatSymbols,
    imeAction: ImeAction,
    modifier: Modifier = Modifier,
) {
    val tooLarge = value > MAX_AMOUNT
    OutlinedTextField(
        state = state,
        modifier = modifier,
        lineLimits = TextFieldLineLimits.SingleLine,
        // Always floating, so the "0" hint shows in an empty field: a typed 0 would end up beside the new digits.
        labelPosition = TextFieldLabelPosition.Attached(alwaysMinimize = true),
        label = { Text(label) },
        placeholder = { Text("0") },
        supportingText = { Text(if (tooLarge) stringResource(R.string.sim_amount_max) else supporting) },
        isError = tooLarge,
        inputTransformation = remember(separator) { decimalInput(separator) },
        outputTransformation = remember(separator) { grouped(separator) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
    )
}

/** Doop component SimSlider: the value with a pencil opens a dialog to type it exactly. */
@Composable
private fun SliderInput(
    label: String,
    shown: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    onEdit: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        val edit = stringResource(R.string.sim_type_value, label)
        TextButton(onClick = onEdit, contentPadding = PaddingValues(start = 12.dp)) {
            Text(shown, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.size(8.dp))
            Icon(painterResource(R.drawable.ic_edit), contentDescription = edit, Modifier.size(18.dp))
        }
    }
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = range,
        modifier = Modifier.semantics {
            contentDescription = label
            stateDescription = shown
        },
    )
}

@Composable
private fun NumberDialog(
    title: String,
    label: String,
    hint: String,
    initial: String,
    separator: DecimalFormatSymbols,
    keyboard: KeyboardType,
    parse: (String) -> Double?,
    onSet: (Double) -> Unit,
    onClose: () -> Unit,
) {
    // The old value starts selected, so typing replaces it.
    val state = rememberTextFieldState(initial, TextRange(0, initial.length))
    val value = parse(state.text.toString())
    val focus = remember { FocusRequester() }
    val set = {
        if (value != null) {
            onSet(value)
            onClose()
        }
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                state = state,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                lineLimits = TextFieldLineLimits.SingleLine,
                label = { Text(label) },
                supportingText = { Text(hint) },
                isError = value == null && state.text.isNotEmpty(),
                inputTransformation = remember(separator) { decimalInput(separator) },
                keyboardOptions = KeyboardOptions(keyboardType = keyboard, imeAction = ImeAction.Done),
                onKeyboardAction = { set() },
            )
            LaunchedEffect(Unit) { focus.requestFocus() }
        },
        confirmButton = { TextButton(onClick = set, enabled = value != null) { Text(stringResource(R.string.sim_set)) } },
        dismissButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.cancel)) } },
    )
}

/** Doop component SimResult: the final value and the split between money put in and growth; dashes while a field is wrong. */
@Composable
private fun ResultCard(last: SimYear?, years: Int, endYear: Int, formats: QuoteFormats) {
    val small = MaterialTheme.typography.bodySmall
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    val dash = stringResource(R.string.sim_none)
    // The put-in share of the final value; none to show with nothing put in or a wrong field.
    val share = last?.takeIf { it.value > 0 }?.let { (it.putIn / it.value).coerceIn(0.0, 1.0).toFloat() }
    val sharePercent = share?.let { (it * 100).roundToInt() }
    Column(
        Modifier
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.large)
            .padding(16.dp),
    ) {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            Text(pluralStringResource(R.plurals.sim_in_years, years, years, endYear), style = small, color = variant)
            Text(
                last?.let { stringResource(R.string.quote_price, formats.wholeNumber(it.value), EUR) } ?: dash,
                style = MaterialTheme.typography.displaySmall,
            )
        }
        Row(
            Modifier.padding(top = 16.dp).fillMaxWidth().height(16.dp).clip(CircleShape).clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (share == null) {
                Segment(1f, MaterialTheme.colorScheme.surfaceContainerHighest)
            } else {
                Segment(share, MaterialTheme.colorScheme.outlineVariant)
                Segment(1 - share, MaterialTheme.colorScheme.primary)
            }
        }
        Row(Modifier.padding(top = 8.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val putIn = stringResource(R.string.sim_put_in)
            val grown = stringResource(R.string.sim_growth_part)
            Part(
                sharePercent?.let { stringResource(R.string.sim_part_share, putIn, it) } ?: putIn,
                MaterialTheme.colorScheme.outlineVariant,
                last?.let { stringResource(R.string.quote_price, formats.wholeNumber(it.putIn), EUR) } ?: dash,
                Alignment.Start,
                Modifier.weight(1f),
            )
            Part(
                sharePercent?.let { stringResource(R.string.sim_part_share, grown, 100 - it) } ?: grown,
                MaterialTheme.colorScheme.primary,
                last?.let { stringResource(R.string.quote_price, grownAmount(it.growth, formats), EUR) } ?: dash,
                Alignment.End,
                Modifier.weight(1f),
            )
        }
        HorizontalDivider(Modifier.padding(top = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
        Text(stringResource(R.string.sim_note), style = small, color = variant, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun RowScope.Segment(weight: Float, color: Color) {
    if (weight > 0) Box(Modifier.weight(weight).fillMaxHeight().background(color))
}

@Composable
private fun Part(label: String, dot: Color, value: String, alignment: Alignment.Horizontal, modifier: Modifier) {
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = alignment) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
            textAlign = if (alignment == Alignment.End) TextAlign.End else TextAlign.Start,
        )
    }
}

/** Growth in whole euros, with a plus when there is any (it is never negative: growth starts at 0%). */
@Composable
private fun grownAmount(growth: Double, formats: QuoteFormats): String {
    val number = formats.wholeNumber(growth.coerceAtLeast(0.0))
    return if (growth.roundToInt() > 0) stringResource(R.string.sim_plus, number) else number
}

/** Doop component SimYearRow. */
@Composable
private fun YearRow(year: SimYear, calendarYear: Int, formats: QuoteFormats) {
    val small = MaterialTheme.typography.bodySmall
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(calendarYear.toString(), style = MaterialTheme.typography.bodyLarge)
            Text(pluralStringResource(R.plurals.sim_after_years, year.year, year.year), style = small, color = variant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                stringResource(R.string.quote_price, formats.wholeNumber(year.value), EUR),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            )
            Text(stringResource(R.string.sim_row_growth, grownAmount(year.growth, formats)), style = small, color = variant)
        }
    }
}
