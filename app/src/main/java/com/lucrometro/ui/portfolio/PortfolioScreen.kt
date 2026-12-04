package com.lucrometro.ui.portfolio

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.lucrometro.ui.common.CSV_TYPES
import com.lucrometro.ui.common.readPickedFile
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lucrometro.R
import com.lucrometro.data.AssetType
import com.lucrometro.data.Portfolio
import com.lucrometro.data.TypeLine
import com.lucrometro.data.WatchlistEntry
import com.lucrometro.data.YearGrowth
import com.lucrometro.ui.common.AmountChange
import com.lucrometro.ui.common.ChangeBadge
import com.lucrometro.ui.common.QuoteFormats
import com.lucrometro.ui.common.TickerCode
import com.lucrometro.ui.common.TimeFormats
import com.lucrometro.ui.common.WalletButton
import com.lucrometro.ui.common.changeLabel
import com.lucrometro.ui.common.rememberQuoteFormats
import com.lucrometro.ui.common.rememberTimeFormats
import com.lucrometro.ui.common.signedMoney

private const val EUR = "EUR"

/**
 * The Portfolio tab (decisions 0049, 0050, 0051): the total card, growth by year, the split by type (0057), and in private the
 * composition, the tickers not counted and the realized line. Public shows percentages only.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PortfolioScreen(
    viewModel: PortfolioViewModel,
    private: Boolean,
    onPrivateChange: (Boolean) -> Unit,
    onOpenTicker: (String) -> Unit,
    onOpenYear: (Int) -> Unit,
    onOpenSimulator: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.onShown() }
    val refreshing by viewModel.refreshing.collectAsStateWithLifecycle()
    val times = rememberTimeFormats()
    val formats = rememberQuoteFormats()
    val importState by viewModel.import.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // The system file picker; the file is read and checked for every ticker before anything is saved (decision 0054).
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { readPickedFile(context, uri).let { (name, text) -> viewModel.onFileRead(name, text) } }
    }
    val openCsv = { pickFile.launch(CSV_TYPES) }
    // Taken as soon as it arrives: the ViewModel outlives this tab, and an unconsumed notice would show again.
    LaunchedEffect(viewModel) {
        viewModel.notice.filterNotNull().collect { shown ->
            viewModel.noticeShown(shown)
            snackbar.showSnackbar(
                when (shown) {
                    GlobalImportNotice.NothingNew -> resources.getString(R.string.global_import_nothing_new)
                    is GlobalImportNotice.Imported -> resources.getString(
                        R.string.global_import_done,
                        resources.getQuantityString(R.plurals.import_done, shown.trades, shown.trades),
                        resources.getQuantityString(R.plurals.global_import_tickers, shown.tickers, shown.tickers),
                    )
                },
            )
        }
    }
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.portfolio_title)) },
                actions = {
                    state?.updatedAt?.let {
                        Text(
                            stringResource(R.string.watchlist_updated, times.phoneStamp(it)),
                            modifier = Modifier.padding(end = 4.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    // Private only: the review shows shares and averages.
                    if (private) {
                        IconButton(onClick = openCsv) {
                            Icon(
                                painterResource(R.drawable.ic_upload_file),
                                contentDescription = stringResource(R.string.trades_import),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    WalletButton(private, onPrivateChange)
                },
            )
        },
    ) { padding ->
        val current = state ?: return@Scaffold // loading from storage: blank for a moment, no empty-state flash
        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.padding(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = padding.calculateBottomPadding() + 16.dp),
            ) {
                content(current, private, formats, times, onOpenTicker, onOpenYear, onOpenSimulator, openCsv)
            }
        }
    }
    importState?.let {
        GlobalImportDialog(it, formats, times, onConfirm = viewModel::confirmImport, onDismiss = viewModel::dismissImport)
    }
}

private fun LazyListScope.content(
    state: PortfolioState,
    private: Boolean,
    formats: QuoteFormats,
    times: TimeFormats,
    onOpenTicker: (String) -> Unit,
    onOpenYear: (Int) -> Unit,
    onOpenSimulator: () -> Unit,
    onImport: () -> Unit,
) {
    val portfolio = state.portfolio
    if (portfolio.counted.isEmpty()) {
        item { EmptyCard(onImport.takeIf { private }) }
        if (private) {
            item { SimulatorRow(onOpenSimulator) }
            notCounted(portfolio, onOpenTicker)
        }
        return
    }
    item { SummaryCard(portfolio, private, formats, times) }
    if (private) item { SimulatorRow(onOpenSimulator) }
    item { SectionHeader(stringResource(R.string.growth_title), stringResource(R.string.growth_subtitle)) }
    val loading = state.loading
    if (loading != null) {
        item { GrowthLoading(loading) }
    } else {
        items(portfolio.years, key = { "year-${it.year}" }) { year ->
            YearRow(year, private, formats, times, onClick = { onOpenYear(year.year) })
        }
        if (portfolio.missingYears.isNotEmpty()) item { MissingYears(portfolio, state.failed) }
    }
    byType(portfolio.types, private, formats)
    if (!private) {
        item {
            Text(
                stringResource(R.string.portfolio_public_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp),
            )
        }
        return
    }
    if (portfolio.holdings.isNotEmpty()) {
        item {
            CountHeader(
                stringResource(R.string.composition_title),
                pluralStringResource(R.plurals.composition_count, portfolio.holdings.size, portfolio.holdings.size),
            )
        }
        items(portfolio.holdings, key = { "holding-${it.code}" }) { holding ->
            HoldingRow(
                holding.code,
                holding.quote.assetType,
                holding.quote.name.orEmpty(),
                holding.weight,
                formats.money(holding.value, EUR),
                formats,
                onClick = { onOpenTicker(holding.code) },
            )
        }
    }
    notCounted(portfolio, onOpenTicker)
    portfolio.realized?.let { realized -> item { RealizedLine(realized, formats) } }
}

/** The split between ETFs and stocks (decision 0057); public shows the weights only, which reveal no amounts or tickers. */
private fun LazyListScope.byType(types: List<TypeLine>, private: Boolean, formats: QuoteFormats) {
    if (types.isEmpty()) return
    item { CountHeader(stringResource(R.string.by_type_title), stringResource(R.string.by_value)) }
    items(types, key = { "type-${it.type}" }) { line ->
        HoldingRow(
            stringResource(if (line.type == AssetType.ETF) R.string.type_etfs else R.string.type_stocks),
            line.type,
            pluralStringResource(R.plurals.portfolio_holdings, line.count, line.count),
            line.weight,
            formats.money(line.value, EUR).takeIf { private },
            formats,
        )
    }
}

/** A section title with a quiet note on the right. */
@Composable
private fun CountHeader(title: String, note: String) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).semantics { heading() })
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Tickers left out of the total: typed average only (0049), or another currency (0049). */
private fun LazyListScope.notCounted(portfolio: Portfolio, onOpenTicker: (String) -> Unit) {
    if (portfolio.averageOnly.isEmpty() && portfolio.otherCurrency.isEmpty()) return
    item {
        Text(
            stringResource(R.string.not_counted_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp).semantics { heading() },
        )
    }
    for ((entries, note) in listOf(
        portfolio.averageOnly to R.string.not_counted_average_only,
        portfolio.otherCurrency to R.string.not_counted_other_currency,
    )) {
        if (entries.isEmpty()) continue
        item {
            Text(
                stringResource(note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 2.dp),
            )
        }
        items(entries, key = { "not-counted-${it.code}" }) { TickerLink(it, onClick = { onOpenTicker(it.code) }) }
    }
}

/** [onImport] adds the "Import trades" button (private only, decision 0054). */
@Composable
private fun EmptyCard(onImport: (() -> Unit)?) {
    Column(
        Modifier
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.large)
            .padding(16.dp),
    ) {
        Text(
            stringResource(R.string.portfolio_empty_title),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(if (onImport != null) R.string.portfolio_empty_body_private else R.string.portfolio_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (onImport != null) {
            Button(onClick = onImport, modifier = Modifier.align(Alignment.End).padding(top = 16.dp)) {
                Text(stringResource(R.string.global_import_button))
            }
        }
    }
}

/**
 * Doop component PortfolioSummary rev 4 (decision 0053): the total, then today's change and the change since you bought
 * as full-width lines (badge, then label), then "Invested" in private. Public shows the percentages only.
 */
@Composable
private fun SummaryCard(portfolio: Portfolio, private: Boolean, formats: QuoteFormats, times: TimeFormats) {
    val label = MaterialTheme.typography.bodySmall
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.large)
            .padding(16.dp),
    ) {
        Column(Modifier.semantics(mergeDescendants = true) {}) {
            if (private) {
                Text(stringResource(R.string.portfolio_total_value), style = label, color = variant)
                Text(formats.money(portfolio.value, EUR), style = MaterialTheme.typography.displaySmall)
            } else {
                Text(stringResource(R.string.portfolio_yours), style = label, color = variant)
                Text(
                    pluralStringResource(R.plurals.portfolio_holdings, portfolio.holdings.size, portfolio.holdings.size),
                    style = MaterialTheme.typography.headlineSmall,
                )
            }
        }
        portfolio.dayChange?.let { change ->
            ChangeLine(portfolio.dayChangePercent, formats.moneyChange(change), private, stringResource(R.string.portfolio_today), formats, 8.dp)
        }
        ChangeLine(
            portfolio.sinceBoughtPercent,
            formats.moneyChange(portfolio.sinceBought),
            private,
            stringResource(R.string.position_since_average),
            formats,
            // The first line when there is no "Today" line: the same gap under the total.
            if (portfolio.dayChange == null) 8.dp else 4.dp,
        )
        val since = portfolio.staleSince
        if (portfolio.staleCount > 0 && since != null) {
            Text(
                pluralStringResource(R.plurals.portfolio_stale, portfolio.staleCount, portfolio.staleCount, times.phoneStamp(since)),
                style = label,
                color = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (private) {
            HorizontalDivider(Modifier.padding(top = 16.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row(
                Modifier.padding(top = 16.dp).fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(R.string.portfolio_invested), style = label, color = variant, modifier = Modifier.weight(1f))
                Text(formats.money(portfolio.invested, EUR), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** The way into the simulator (decision 0061), private only: it starts from the total in euros. */
@Composable
private fun SimulatorRow(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .padding(start = 16.dp, end = 16.dp, top = 8.dp)
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(colors.secondaryContainer)
            .clickable(onClick = onClick)
            .heightIn(min = 72.dp)
            .semantics(mergeDescendants = true) {}
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_trending_up), null, tint = colors.onSecondaryContainer)
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.sim_title), style = MaterialTheme.typography.titleMedium, color = colors.onSecondaryContainer)
            Text(stringResource(R.string.sim_entry_body), style = MaterialTheme.typography.bodySmall, color = colors.onSecondaryContainer)
        }
        Icon(painterResource(R.drawable.ic_chevron_right), null, tint = colors.onSecondaryContainer)
    }
}

/** One change line of the total card: the badge (amount and % in private, % only in public), then its label. */
@Composable
private fun ChangeLine(
    percent: Double?,
    amount: AmountChange,
    private: Boolean,
    text: String,
    formats: QuoteFormats,
    top: Dp,
) {
    // Public with no % (nothing invested) has nothing to show.
    if (!private && percent == null) return
    // The label goes under the badge only when both don't fit (large fonts), as in the Doop flex-wrap.
    FlowRow(
        Modifier.padding(top = top).fillMaxWidth().heightIn(min = 32.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        // Centred in the 32dp minimum, as the Doop line's align-items: center.
        verticalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        ChangeBadge(percent, formats, absolute = amount.takeIf { private })
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/** One progress indicator for the whole section while the year ends are fetched (decision 0052). */
@Composable
private fun GrowthLoading(progress: Float) {
    val description = stringResource(R.string.growth_loading)
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 24.dp)
            .fillMaxWidth()
            .semantics { contentDescription = description },
    )
}

/** Doop component YearGrowthRow: private shows amount and % and opens the year detail; public shows the % only. */
@Composable
private fun YearRow(year: YearGrowth, private: Boolean, formats: QuoteFormats, times: TimeFormats, onClick: () -> Unit) {
    val openLabel = stringResource(R.string.growth_open_year)
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (private) Modifier.clickable(onClickLabel = openLabel, onClick = onClick) else Modifier)
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(year.year.toString(), style = MaterialTheme.typography.bodyLarge)
            val note = when {
                year.current -> stringResource(R.string.growth_so_far)
                year.fromFirstBuy -> stringResource(R.string.growth_from, times.date("dMMM", year.start))
                else -> null
            }
            note?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (private) {
            ChangeBadge(year.percent, formats, absolute = formats.moneyChange(year.gain))
            Icon(
                painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.offset(x = 4.dp),
            )
        } else {
            year.percent?.let { ChangeBadge(it, formats) }
        }
    }
}

/**
 * Years left out (decision 0052): those missing a ticker whose fetch failed (tried again on the next app open), and those
 * whose saved prices have no bar for the year (Yahoo has none; not fetched again).
 */
@Composable
private fun MissingYears(portfolio: Portfolio, failed: Set<String>) {
    val retried = portfolio.missingYears.filterValues { codes -> codes.any { it in failed } }
    val absent = portfolio.missingYears - retried.keys
    if (retried.isNotEmpty()) MissingNote(R.string.growth_missing, retried.keys, retried.values.flatten().filter { it in failed })
    if (absent.isNotEmpty()) MissingNote(R.string.growth_unavailable, absent.keys, absent.values.flatten())
}

@Composable
private fun MissingNote(text: Int, years: Collection<Int>, codes: Collection<String>) {
    Text(
        stringResource(text, years.joinToString(", "), codes.toSortedSet().joinToString(", ")),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.tertiary,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/**
 * Doop component HoldingRow: weight in % of the total, value in EUR (null in public) and a primary bar for the weight.
 * A holding in the composition, or a type in "By type" (not tappable: no [onClick]).
 */
@Composable
private fun HoldingRow(
    title: String,
    type: AssetType?,
    subtitle: String,
    weight: Double,
    value: String?,
    formats: QuoteFormats,
    onClick: (() -> Unit)? = null,
) {
    val openLabel = stringResource(R.string.open_details)
    val medium = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium)
    val variant = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClickLabel = openLabel, onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            TickerCode(title, type, medium, Modifier.weight(1f))
            Text(stringResource(R.string.portfolio_weight, formats.weight(weight)), style = medium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = variant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            value?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = variant) }
        }
        LinearProgressIndicator(
            progress = { (weight / 100).toFloat() },
            modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(4.dp).clearAndSetSemantics {},
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            strokeCap = StrokeCap.Round,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

/** A not-counted ticker: code and name, opens its details. */
@Composable
private fun TickerLink(entry: WatchlistEntry, onClick: () -> Unit) {
    val openLabel = stringResource(R.string.open_details)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClickLabel = openLabel, onClick = onClick)
            .heightIn(min = 56.dp)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(entry.code, style = MaterialTheme.typography.bodyLarge)
            entry.name?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Icon(painterResource(R.drawable.ic_chevron_right), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Realized gains as one quiet line at the very end (decision 0050): text only, no badge, no colour. */
@Composable
private fun RealizedLine(realized: Double, formats: QuoteFormats) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(
            Modifier.padding(top = 16.dp).semantics(mergeDescendants = true) {},
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            val style = MaterialTheme.typography.bodySmall
            val color = MaterialTheme.colorScheme.onSurfaceVariant
            Text(stringResource(R.string.portfolio_realized), style = style, color = color, modifier = Modifier.weight(1f))
            Text(stringResource(R.string.quote_price, signedMoney(realized, formats), EUR), style = style, color = color)
        }
    }
}
