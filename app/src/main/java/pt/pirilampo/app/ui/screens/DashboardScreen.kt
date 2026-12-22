package pt.pirilampo.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import pt.pirilampo.app.data.Account
import pt.pirilampo.app.data.Bill
import pt.pirilampo.app.data.Budget
import pt.pirilampo.app.data.BudgetLimit
import pt.pirilampo.app.data.Dates
import pt.pirilampo.app.data.InsightEntry
import pt.pirilampo.app.data.Item
import pt.pirilampo.app.data.Money
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.data.SummaryEntry
import pt.pirilampo.app.data.TransactionGroup
import pt.pirilampo.app.ui.Routes
import pt.pirilampo.app.ui.goTab
import pt.pirilampo.app.ui.components.AmountText
import pt.pirilampo.app.ui.components.DonutChart
import pt.pirilampo.app.ui.components.EmptyState
import pt.pirilampo.app.ui.components.ErrorState
import pt.pirilampo.app.ui.components.IconBubble
import pt.pirilampo.app.ui.components.LegendRow
import pt.pirilampo.app.ui.components.ListRow
import pt.pirilampo.app.ui.components.LoadingBox
import pt.pirilampo.app.ui.components.MonthSwitcher
import pt.pirilampo.app.ui.components.ProgressBar
import pt.pirilampo.app.ui.components.SectionCard
import pt.pirilampo.app.ui.components.SectionHeader
import pt.pirilampo.app.ui.components.Slice
import pt.pirilampo.app.ui.components.TIcon
import pt.pirilampo.app.ui.components.Ti
import pt.pirilampo.app.ui.components.TransactionRow
import pt.pirilampo.app.ui.components.money
import pt.pirilampo.app.ui.components.rememberLoader
import pt.pirilampo.app.ui.components.summarize
import pt.pirilampo.app.ui.theme.AmountStyle
import pt.pirilampo.app.ui.theme.Brand
import pt.pirilampo.app.ui.theme.BrandDark
import pt.pirilampo.app.ui.theme.Glow
import pt.pirilampo.app.ui.theme.LocalFinance
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

private data class DashData(
    val accounts: List<Item<Account>>,
    val summary: Map<String, SummaryEntry>,
    val categories: List<InsightEntry>,
    val noCategory: BigDecimal,
    val budgets: List<Item<Budget>>,
    val limits: List<Item<BudgetLimit>>,
    val bills: List<Item<Bill>>,
    val recent: List<Item<TransactionGroup>>,
) {
    val currency: String = accounts.firstOrNull()?.attributes?.currency_code ?: "EUR"
    val symbol: String = accounts.firstOrNull { it.attributes.currency_code == currency }?.attributes?.currency_symbol ?: "€"
    fun sum(prefix: String): BigDecimal? = summary["$prefix-in-$currency"]?.let { Money.parse(it.monetary_value) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(nav: NavController) {
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val ym = YearMonth.parse(month)
    val loader = rememberLoader(month) {
        val start = ym.atDay(1)
        val end = ym.atEndOfMonth()
        coroutineScope {
            val accounts = async { accounts("asset") }
            val summary = async { runCatching { summary(start, end) }.getOrDefault(emptyMap()) }
            val categories = async { runCatching { expenseByCategory(start, end) }.getOrDefault(emptyList()) }
            val noCategory = async { runCatching { expenseWithoutCategory(start, end) }.getOrDefault(emptyList()) }
            val budgets = async { runCatching { budgets(start, end) }.getOrDefault(emptyList()) }
            val limits = async { runCatching { budgetLimits(start, end) }.getOrDefault(emptyList()) }
            val bills = async { runCatching { bills(start, end) }.getOrDefault(emptyList()) }
            val recent = async { transactions(1, "all", start, end).items.take(6) }
            DashData(
                accounts.await().filter { it.attributes.active },
                summary.await(),
                categories.await(),
                noCategory.await().fold(BigDecimal.ZERO) { a, e -> a + Money.parse(e.difference).abs() },
                budgets.await().filter { it.attributes.active },
                limits.await(),
                bills.await().filter { it.attributes.active },
                recent.await(),
            )
        }
    }
    val hide by Session.hideAmounts.collectAsState()

    PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = loader::reload, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize().statusBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Olá!", style = MaterialTheme.typography.headlineMedium)
                        Text(Session.email ?: "Firefly III", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = Session::toggleHideAmounts) { TIcon(if (hide) Ti.eyeOff else Ti.eye, contentDescription = "Modo de privacidade") }
                    IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) { TIcon(Ti.settings, contentDescription = "Definições") }
                }
            }
            item { MonthSwitcher(ym, { month = it.toString() }) }
            val data = loader.data
            when {
                data == null && loader.error != null -> item { ErrorState(loader.error!!, loader::reload) }
                data == null -> item { LoadingBox() }
                else -> {
                    item { Hero(data) }
                    item { QuickActions(nav) }
                    if (data.accounts.isNotEmpty()) item { AccountStrip(data.accounts, nav) }
                    item { CategoryCard(data, nav, ym) }
                    if (data.budgets.isNotEmpty()) item { BudgetsCard(data, nav) }
                    if (data.bills.isNotEmpty()) item { BillsCard(data, ym, nav) }
                    item { RecentCard(data, nav) }
                }
            }
        }
    }
}

@Composable
private fun Hero(data: DashData) {
    val total = data.accounts.filter { it.attributes.currency_code == data.currency }
        .fold(BigDecimal.ZERO) { acc, a -> acc + Money.parse(a.attributes.current_balance) }
    val spent = data.sum("spent")?.abs() ?: BigDecimal.ZERO
    val earned = data.sum("earned")?.abs() ?: BigDecimal.ZERO
    val left = data.sum("left-to-spend")
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Brand, BrandDark))).padding(22.dp),
    ) {
        TIcon(Ti.sparkles, Modifier.align(Alignment.TopEnd), tint = Glow.copy(alpha = 0.85f), size = 26.dp)
        Column {
            Text("Saldo atual das contas", color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(4.dp))
            AmountText(total, data.symbol, color = Color.White, style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeroPill(Ti.income, "Receitas", money(earned, data.symbol), Modifier.weight(1f))
                HeroPill(Ti.expense, "Despesas", money(spent, data.symbol), Modifier.weight(1f))
            }
            if (left != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Disponível nos orçamentos: ${money(left, data.symbol)}",
                    color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun HeroPill(@DrawableRes icon: Int, label: String, value: String, modifier: Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.14f)).padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(30.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
            TIcon(icon, tint = Color.White, size = 18.dp)
        }
        Spacer(Modifier.width(10.dp))
        Column {
            Text(label, color = Color.White.copy(alpha = 0.8f), style = MaterialTheme.typography.labelSmall)
            Text(value, color = Color.White, style = MaterialTheme.typography.titleSmall.merge(AmountStyle), maxLines = 1)
        }
    }
}

@Composable
private fun QuickActions(nav: NavController) {
    val f = LocalFinance.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        QuickAction(Ti.expense, "Despesa", f.expense, f.expenseBg) { nav.navigate(Routes.newTx("withdrawal")) }
        QuickAction(Ti.income, "Receita", f.income, f.incomeBg) { nav.navigate(Routes.newTx("deposit")) }
        QuickAction(Ti.transfer, "Transferir", f.transfer, f.transferBg) { nav.navigate(Routes.newTx("transfer")) }
    }
}

@Composable
private fun RowScope.QuickAction(@DrawableRes icon: Int, label: String, color: Color, bg: Color, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            IconBubble(Ti.plus, color, bg, 36.dp)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TIcon(icon, tint = color, size = 14.dp)
                Spacer(Modifier.width(4.dp))
                Text(label, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun AccountStrip(accounts: List<Item<Account>>, nav: NavController) {
    Column {
        SectionHeader("Contas", action = "Ver todas", onAction = { nav.goTab(Routes.ACCOUNTS) })
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(accounts, key = { it.id }) { item ->
                val a = item.attributes
                Surface(onClick = { nav.navigate(Routes.account(item.id)) }, shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.width(170.dp)) {
                    Column(Modifier.padding(14.dp)) {
                        IconBubble(accountIcon(a), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, 34.dp)
                        Spacer(Modifier.height(10.dp))
                        Text(a.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        val balance = Money.parse(a.current_balance)
                        AmountText(balance, a.currency_symbol, style = MaterialTheme.typography.titleMedium,
                            color = if (balance.signum() < 0) LocalFinance.current.expense else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

fun accountIcon(a: Account): Int = when (a.account_role) {
    "ccAsset" -> Ti.card
    "savingAsset" -> Ti.piggy
    "cashWalletAsset" -> Ti.cash
    "sharedAsset" -> Ti.bank
    else -> when (a.type) {
        "expense" -> Ti.store
        "revenue" -> Ti.banknote
        "liabilities", "liability" -> Ti.report
        else -> Ti.wallet
    }
}

@Composable
private fun CategoryCard(data: DashData, nav: NavController, month: YearMonth) {
    val palette = LocalFinance.current.chart
    val entries = data.categories.filter { it.currency_code == data.currency || it.currency_code.isEmpty() }
        .map { (it.id to it.name) to Money.parse(it.difference).abs() }
        .filter { it.second.signum() > 0 }
        .sortedByDescending { it.second }
    val top = entries.take(5)
    val rest = entries.drop(5).fold(BigDecimal.ZERO) { a, e -> a + e.second } + data.noCategory
    val total = entries.fold(BigDecimal.ZERO) { a, e -> a + e.second } + data.noCategory
    SectionCard {
        SectionHeader("Despesas por categoria", action = "Categorias", onAction = { nav.navigate(Routes.CATEGORIES) })
        if (total.signum() == 0) {
            Text("Sem despesas em ${Dates.month(month).lowercase()}.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            return@SectionCard
        }
        val slices = top.mapIndexed { i, e -> Slice(e.first.second, e.second.toFloat(), palette[i % palette.size]) } +
            listOfNotNull(if (rest.signum() > 0) Slice("Outras", rest.toFloat(), palette.last()) else null)
        Row(verticalAlignment = Alignment.CenterVertically) {
            DonutChart(slices, size = 132.dp, thickness = 18.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(money(total, data.symbol, decimals = 0), style = MaterialTheme.typography.titleSmall.merge(AmountStyle))
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                slices.forEachIndexed { i, s ->
                    val id = top.getOrNull(i)?.first?.first
                    val open: () -> Unit = if (id != null) {
                        { nav.navigate(Routes.of("category", id, s.label)) }
                    } else {
                        // «Outras»: the month's expenses outside the five categories shown above.
                        { nav.navigate(Routes.of("others", OthersFilter(month, data.currency, top.mapNotNull { it.first.first }).encode(), "Outras")) }
                    }
                    LegendRow(s.color, s.label, money(BigDecimal(s.value.toDouble()), data.symbol, decimals = 0), onClick = open)
                }
            }
        }
    }
}

@Composable
private fun BudgetsCard(data: DashData, nav: NavController) {
    val f = LocalFinance.current
    SectionCard {
        SectionHeader("Orçamentos", action = "Gerir", onAction = { nav.navigate(Routes.BUDGETS) })
        val rows = data.budgets.mapNotNull { b ->
            val limit = data.limits.firstOrNull { it.attributes.budget_id == b.id }
            val spent = b.attributes.spent.orEmpty().fold(BigDecimal.ZERO) { a, s -> a + Money.parse(s.sum).abs() }
            if (limit == null && spent.signum() == 0) null else Triple(b, limit, spent)
        }
        if (rows.isEmpty()) {
            Text("Ainda não definiste valores para este mês.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        rows.forEach { (b, limit, spent) ->
            val amount = limit?.let { Money.parse(it.attributes.amount) }
            val fraction = if (amount != null && amount.signum() > 0) spent.toFloat() / amount.toFloat() else 0f
            val over = amount != null && spent > amount
            Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable { nav.navigate(Routes.BUDGETS) }.padding(vertical = 8.dp)) {
                Row {
                    Text(b.attributes.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                    Text(
                        if (amount != null) "${money(spent, data.symbol, decimals = 0)} / ${money(amount, data.symbol, decimals = 0)}" else money(spent, data.symbol),
                        style = MaterialTheme.typography.bodySmall.merge(AmountStyle),
                        color = if (over) f.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                ProgressBar(if (amount == null) 0f else fraction, when {
                    over -> f.expense
                    fraction > 0.85f -> Color(0xFFF59E0B)
                    else -> MaterialTheme.colorScheme.primary
                })
            }
        }
    }
}

/** Paid or due in [month], from Firefly's pay_dates and paid_dates. */
data class BillStatus(val paid: Boolean, val due: LocalDate?)

fun billStatus(bill: Bill, month: YearMonth): BillStatus? {
    val paid = !bill.paid_dates.isNullOrEmpty()
    val due = bill.pay_dates.orEmpty().mapNotNull(Dates::parse).firstOrNull { YearMonth.from(it) == month }
    return if (paid || due != null) BillStatus(paid, due) else null
}

@Composable
private fun BillsCard(data: DashData, month: YearMonth, nav: NavController) {
    val f = LocalFinance.current
    val rows = data.bills.mapNotNull { b -> billStatus(b.attributes, month)?.let { b to it } }.sortedBy { it.second.paid }
    if (rows.isEmpty()) return
    val toPay = rows.filter { !it.second.paid }.fold(BigDecimal.ZERO) { a, r -> a + Money.parse(r.first.attributes.amount_max) }
    SectionCard {
        SectionHeader("Subscrições do mês", action = "Ver", onAction = { nav.navigate(Routes.BILLS) })
        if (toPay.signum() > 0) {
            Text("Por pagar: ${money(toPay, data.symbol)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(4.dp))
        }
        rows.forEach { (b, status) ->
            val a = b.attributes
            ListRow(
                a.name,
                subtitle = if (status.paid) "Pago" else status.due?.let { "Previsto a ${Dates.short(it.toString())}" },
                leading = { IconBubble(Ti.subscription, if (status.paid) f.income else MaterialTheme.colorScheme.secondary, if (status.paid) f.incomeBg else MaterialTheme.colorScheme.secondaryContainer, 36.dp) },
                trailing = { AmountText(Money.parse(a.amount_max), a.currency_symbol, style = MaterialTheme.typography.bodyMedium) },
                onClick = { nav.navigate(Routes.of("bill", b.id, a.name)) },
            )
        }
    }
}

@Composable
private fun RecentCard(data: DashData, nav: NavController) {
    SectionCard {
        SectionHeader("Últimos movimentos", action = "Ver todos", onAction = { nav.goTab(Routes.TRANSACTIONS) })
        if (data.recent.isEmpty()) {
            EmptyState(Ti.receipt, "Sem movimentos este mês", "Regista a primeira despesa com o botão Despesa.")
        }
        data.recent.forEach { item -> TransactionRow(summarize(item), onClick = { nav.navigate(Routes.tx(item.id)) }, showDate = true) }
    }
}
