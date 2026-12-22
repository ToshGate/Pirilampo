package pt.pirilampo.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import pt.pirilampo.app.data.Dates
import pt.pirilampo.app.data.Page
import pt.pirilampo.app.data.FireflyApi
import pt.pirilampo.app.data.Money
import pt.pirilampo.app.data.TransactionGroup
import pt.pirilampo.app.ui.Routes
import pt.pirilampo.app.ui.components.AmountText
import pt.pirilampo.app.ui.components.AppTopBar
import pt.pirilampo.app.ui.components.ChipRow
import pt.pirilampo.app.ui.components.EmptyState
import pt.pirilampo.app.ui.components.ErrorState
import pt.pirilampo.app.ui.components.LoadingBox
import pt.pirilampo.app.ui.components.MonthSwitcher
import pt.pirilampo.app.ui.components.Paged
import pt.pirilampo.app.ui.components.SectionCard
import pt.pirilampo.app.ui.components.TIcon
import pt.pirilampo.app.ui.components.Ti
import pt.pirilampo.app.ui.components.TransactionRow
import pt.pirilampo.app.ui.components.TxKind
import pt.pirilampo.app.ui.components.rememberLoader
import pt.pirilampo.app.ui.components.rememberPaged
import pt.pirilampo.app.ui.components.summarize
import pt.pirilampo.app.ui.theme.LocalFinance
import java.math.BigDecimal
import java.time.YearMonth

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(nav: NavController) {
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var type by rememberSaveable { mutableStateOf("all") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    val ym = YearMonth.parse(month)

    val paged = if (searching && submitted.isNotBlank()) {
        rememberPaged("search", submitted) { page -> search(submitted, page) }
    } else {
        rememberPaged("list", month, type) { page -> transactions(page, type, ym.atDay(1), ym.atEndOfMonth()) }
    }
    // Month totals from the summary endpoint (all pages, not just the loaded ones).
    val totals = rememberLoader(month) {
        val s = summary(ym.atDay(1), ym.atEndOfMonth())
        val spent = s.entries.firstOrNull { it.key.startsWith("spent-in-") }?.value
        val earned = s.entries.firstOrNull { it.key.startsWith("earned-in-") }?.value
        Triple(Money.parse(earned?.monetary_value).abs(), Money.parse(spent?.monetary_value).abs(), spent?.currency_symbol ?: earned?.currency_symbol ?: "€")
    }

    Scaffold(
        topBar = {
            if (searching) {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { searching = false; query = ""; submitted = "" }) { TIcon(Ti.chevronLeft) }
                    OutlinedTextField(
                        query, { query = it }, Modifier.weight(1f), singleLine = true,
                        placeholder = { Text("Descrição, categoria, etiqueta…") },
                        leadingIcon = { TIcon(Ti.search, size = 20.dp) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitted = query.trim() }),
                        shape = MaterialTheme.shapes.extraLarge,
                    )
                }
            } else {
                AppTopBar("Movimentos", actions = {
                    IconButton(onClick = { searching = true }) { TIcon(Ti.search, contentDescription = "Pesquisar") }
                })
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { nav.navigate(Routes.newTx(if (type == "deposit") "deposit" else if (type == "transfer") "transfer" else "withdrawal")) },
                icon = { TIcon(Ti.plus) }, text = { Text("Registar") },
                containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        PullToRefreshBox(isRefreshing = paged.loading && paged.items.isNotEmpty(), onRefresh = paged::refresh, modifier = Modifier.padding(padding).fillMaxSize()) {
            val listState = rememberLazyListState()
            LoadMoreOnScroll(listState, paged)
            LazyColumn(state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (searching) {
                    if (submitted.isBlank()) item { EmptyState(Ti.search, "Pesquisar movimentos", "Escreve e carrega em pesquisar. Também aceita a sintaxe do Firefly, por exemplo category:Supermercado ou tag:Ginásio.") }
                } else {
                    item { MonthSwitcher(ym, { month = it.toString() }) }
                    item {
                        ChipRow(listOf("all" to "Todos", "withdrawal" to "Despesas", "deposit" to "Receitas", "transfer" to "Transf."), type, { type = it })
                    }
                    totals.data?.let { (earned, spent, symbol) ->
                        item {
                            SectionCard(padding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)) {
                                Row {
                                    Column(Modifier.weight(1f)) {
                                        Text("Receitas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        AmountText(earned, symbol, color = LocalFinance.current.income, style = MaterialTheme.typography.titleMedium)
                                    }
                                    Column(Modifier.weight(1f)) {
                                        Text("Despesas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        AmountText(spent, symbol, color = LocalFinance.current.expense, style = MaterialTheme.typography.titleMedium)
                                    }
                                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
                                        Text("Saldo", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        AmountText(earned - spent, symbol, style = MaterialTheme.typography.titleMedium, signed = true)
                                    }
                                }
                            }
                        }
                    }
                }
                if (!searching || submitted.isNotBlank()) {
                    transactionItems(paged, nav, emptyTitle = if (searching) "Nada encontrado" else "Sem movimentos", emptyMessage = if (searching) null else "Não há movimentos neste mês com este filtro.")
                }
            }
        }
    }
}

/** Loads the next page when the user is near the end of the list. */
@Composable
fun LoadMoreOnScroll(state: LazyListState, paged: Paged<*>) {
    val nearEnd by remember { derivedStateOf { val last = state.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0; last >= state.layoutInfo.totalItemsCount - 6 } }
    LaunchedEffect(nearEnd, paged.items.size) { if (nearEnd && paged.loaded) paged.loadMore() }
}

/** Transactions grouped by day, with loading, error and empty states. */
fun LazyListScope.transactionItems(paged: Paged<TransactionGroup>, nav: NavController, emptyTitle: String, emptyMessage: String?, perspectiveAccountId: String? = null) {
    val groups = paged.items.map(::summarize).groupBy { it.date }
    groups.forEach { (date, txs) ->
        item(key = "d-$date") {
            val dayTotal = txs.filter { it.kind == TxKind.EXPENSE }.fold(BigDecimal.ZERO) { a, t -> a + t.total }
            Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp, start = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(date?.let(Dates::dayHeader) ?: "Sem data", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                if (dayTotal.signum() > 0 && perspectiveAccountId == null) {
                    AmountText(dayTotal.negate(), txs.first().first.currency_symbol, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item(key = "g-$date") {
            SectionCard(padding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)) {
                txs.forEach { tx -> TransactionRow(tx, onClick = { nav.navigate(Routes.tx(tx.id)) }, perspectiveAccountId = perspectiveAccountId) }
            }
        }
    }
    when {
        paged.error != null && paged.items.isEmpty() -> item { ErrorState(paged.error!!, paged::refresh) }
        paged.loading -> item { LoadingBox() }
        paged.loaded && paged.items.isEmpty() -> item { EmptyState(Ti.receipt, emptyTitle, emptyMessage) }
        paged.error != null -> item { Text(paged.error!!, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
    }
}

/** What «Outras» on the dashboard stands for: [month]'s expenses in [currency] outside the [shown] categories. */
data class OthersFilter(val month: YearMonth, val currency: String, val shown: List<String>) {
    fun encode() = "$month;$currency;${shown.joinToString(",")}"

    /** True if any expense split of the group belongs to «Outras» (other category or none). */
    fun matches(group: TransactionGroup) = group.transactions.any { s ->
        s.type == "withdrawal" && (currency.isEmpty() || s.currency_code == currency) && s.category_id !in shown
    }

    companion object {
        fun decode(text: String): OthersFilter {
            val (m, c, ids) = (text.split(";") + listOf("", "", "")).take(3)
            return OthersFilter(runCatching { YearMonth.parse(m) }.getOrDefault(YearMonth.now()), c, ids.split(",").filter { it.isNotBlank() })
        }
    }
}

/** Reads the month's expenses page by page and keeps only the «Outras» ones, skipping pages with none. */
internal suspend fun FireflyApi.othersPage(filter: OthersFilter, first: Int): Page<TransactionGroup> {
    var page = first
    while (true) {
        val res = transactions(page, "withdrawal", filter.month.atDay(1), filter.month.atEndOfMonth())
        val kept = res.items.filter { filter.matches(it.attributes) }
        if (kept.isNotEmpty() || !res.hasMore) return Page(kept, res.page, res.totalPages)
        page = res.page + 1
    }
}

/** Transactions of a category, tag, budget or subscription, or of «Outras» on the dashboard. */
@Composable
fun TransactionsOfScreen(nav: NavController, kind: String, id: String, title: String) {
    val month = remember { YearMonth.now() }
    val paged = rememberPaged(kind, id) { page ->
        when (kind) {
            "category" -> categoryTransactions(id, page)
            "tag" -> tagTransactions(id, page)
            "budget" -> budgetTransactions(id, page, month.minusMonths(11).atDay(1), month.atEndOfMonth())
            "bill" -> billTransactions(id, page)
            "others" -> othersPage(OthersFilter.decode(id), page)
            else -> transactions(page)
        }
    }
    val subtitle = when (kind) {
        "category" -> "Categoria"
        "tag" -> "Etiqueta"
        "budget" -> "Orçamento (últimos 12 meses)"
        "bill" -> "Subscrição"
        "others" -> "Outras categorias e sem categoria · ${Dates.month(OthersFilter.decode(id).month).lowercase()}"
        else -> ""
    }
    Scaffold(topBar = { AppTopBar(title.ifBlank { subtitle }, onBack = { nav.popBackStack() }) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        val listState = rememberLazyListState()
        LoadMoreOnScroll(listState, paged)
        LazyColumn(Modifier.padding(padding).fillMaxSize(), state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            item { Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp)) }
            transactionItems(paged, nav, "Sem movimentos", null)
        }
    }
}
