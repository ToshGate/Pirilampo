package pt.pirilampo.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import pt.pirilampo.app.data.Bill
import pt.pirilampo.app.data.Bodies
import pt.pirilampo.app.data.Dates
import pt.pirilampo.app.data.FireflyApi
import pt.pirilampo.app.data.Item
import pt.pirilampo.app.data.Lookups
import pt.pirilampo.app.data.Money
import pt.pirilampo.app.data.PiggyBank
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.ui.Routes
import pt.pirilampo.app.ui.components.AmountText
import pt.pirilampo.app.ui.components.AppTopBar
import pt.pirilampo.app.ui.components.ConfirmDialog
import pt.pirilampo.app.ui.components.EmptyState
import pt.pirilampo.app.ui.components.ErrorBanner
import pt.pirilampo.app.ui.components.ErrorState
import pt.pirilampo.app.ui.components.IconBubble
import pt.pirilampo.app.ui.components.InputDialog
import pt.pirilampo.app.ui.components.ListRow
import pt.pirilampo.app.ui.components.Loader
import pt.pirilampo.app.ui.components.LoadingBox
import pt.pirilampo.app.ui.components.MonthSwitcher
import pt.pirilampo.app.ui.components.ProgressBar
import pt.pirilampo.app.ui.components.SectionCard
import pt.pirilampo.app.ui.components.TIcon
import pt.pirilampo.app.ui.components.amountField
import pt.pirilampo.app.ui.components.autoCommaField
import pt.pirilampo.app.ui.components.Ti
import pt.pirilampo.app.ui.components.friendly
import pt.pirilampo.app.ui.components.money
import pt.pirilampo.app.ui.components.rememberLoader
import pt.pirilampo.app.ui.theme.AmountStyle
import pt.pirilampo.app.ui.theme.LocalFinance
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

// ---------------- shared helpers ----------------

/** Runs a change on the server, then refreshes every open screen. Returns the error text, if any. */
private suspend fun change(block: suspend FireflyApi.() -> Unit): String? = try {
    Session.api.value!!.block()
    Lookups.clear()
    Session.changed()
    null
} catch (e: Exception) {
    e.friendly()
}

@Composable
private fun RowMenu(actions: List<Pair<String, () -> Unit>>) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) { TIcon(Ti.more, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp, contentDescription = "Opções") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            actions.forEach { (label, action) -> DropdownMenuItem(text = { Text(label) }, onClick = { open = false; action() }) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> ManageScaffold(
    nav: NavController,
    title: String,
    loader: Loader<T>,
    onAdd: (() -> Unit)?,
    header: (@Composable () -> Unit)? = null,
    error: String? = null,
    content: @Composable (T) -> Unit,
) {
    Scaffold(
        topBar = { AppTopBar(title, onBack = { nav.popBackStack() }) },
        floatingActionButton = { if (onAdd != null) FloatingActionButton(onClick = onAdd, containerColor = MaterialTheme.colorScheme.primary) { TIcon(Ti.plus, tint = MaterialTheme.colorScheme.onPrimary) } },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = loader::reload, modifier = Modifier.padding(padding).fillMaxSize()) {
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                if (header != null) item { header() }
                if (error != null) item { ErrorBanner(error) }
                val data = loader.data
                item {
                    when {
                        data == null && loader.error != null -> ErrorState(loader.error!!, loader::reload)
                        data == null -> LoadingBox()
                        else -> content(data)
                    }
                }
            }
        }
    }
}

// ---------------- More ----------------

@Composable
fun MoreScreen(nav: NavController) {
    Scaffold(topBar = { AppTopBar("Mais") }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SectionCard {
                    ListRow(
                        Session.email ?: "Firefly III",
                        subtitle = listOfNotNull(Session.serverUrl, Session.serverVersion?.let { "v$it" }).joinToString(" · "),
                        leading = { IconBubble(Ti.user, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer) },
                    )
                }
            }
            item {
                SectionCard(padding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    MoreRow(Ti.category, "Categorias", "Para onde vai o dinheiro") { nav.navigate(Routes.CATEGORIES) }
                    MoreRow(Ti.tags, "Etiquetas", "Agrupar movimentos à tua maneira") { nav.navigate(Routes.TAGS) }
                    MoreRow(Ti.budget, "Orçamentos", "Limites por mês") { nav.navigate(Routes.BUDGETS) }
                    MoreRow(Ti.subscription, "Subscrições", "Contas fixas e débitos diretos") { nav.navigate(Routes.BILLS) }
                    MoreRow(Ti.piggy, "Mealheiros", "Objetivos de poupança") { nav.navigate(Routes.PIGGIES) }
                }
            }
            item {
                SectionCard(padding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    MoreRow(Ti.settings, "Definições", "Tema, privacidade, registo de diagnóstico") { nav.navigate(Routes.SETTINGS) }
                }
            }
        }
    }
}

@Composable
private fun MoreRow(@DrawableRes icon: Int, title: String, subtitle: String, onClick: () -> Unit) {
    ListRow(
        title, subtitle = subtitle,
        leading = { IconBubble(icon, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, 38.dp) },
        trailing = { TIcon(Ti.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp) },
        onClick = onClick,
    )
}

// ---------------- Categories ----------------

@Composable
fun CategoriesScreen(nav: NavController) {
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val ym = YearMonth.parse(month)
    val loader = rememberLoader(month) {
        coroutineScope {
            val list = async { categories() }
            val spent = async { runCatching { expenseByCategory(ym.atDay(1), ym.atEndOfMonth()) }.getOrDefault(emptyList()) }
            val byId = spent.await().associate { (it.id ?: "") to Money.parse(it.difference).abs() }
            list.await().map { it to (byId[it.id] ?: BigDecimal.ZERO) }.sortedWith(compareByDescending<Pair<Item<pt.pirilampo.app.data.Category>, BigDecimal>> { it.second }.thenBy { it.first.attributes.name.lowercase() })
        }
    }
    var dialog by remember { mutableStateOf<Pair<String?, String>?>(null) }   // id (null = new), current name
    var deleting by remember { mutableStateOf<Item<pt.pirilampo.app.data.Category>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    ManageScaffold(nav, "Categorias", loader, onAdd = { dialog = null to "" }, header = { MonthSwitcher(ym, { month = it.toString() }) }, error = error) { list ->
        if (list.isEmpty()) EmptyState(Ti.category, "Sem categorias", "Cria a primeira aqui ou diretamente ao registar uma despesa.")
        else SectionCard(padding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
            list.forEach { (item, spent) ->
                ListRow(
                    item.attributes.name,
                    subtitle = if (spent.signum() > 0) "Gasto: ${money(spent)}" else "Sem despesas neste mês",
                    leading = { IconBubble(Ti.category, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, 36.dp) },
                    trailing = { RowMenu(listOf("Renomear" to { dialog = item.id to item.attributes.name }, "Apagar" to { deleting = item })) },
                    onClick = { nav.navigate(Routes.of("category", item.id, item.attributes.name)) },
                )
            }
        }
    }
    dialog?.let { (id, current) ->
        InputDialog(if (id == null) "Nova categoria" else "Renomear categoria", "Nome", current, busy = busy, error = error, onDismiss = { dialog = null; error = null }, onConfirm = { name, _ ->
            busy = true
            scope.launch { error = change { saveCategory(id, name) }; busy = false; if (error == null) dialog = null }
        })
    }
    deleting?.let { item ->
        ConfirmDialog("Apagar «${item.attributes.name}»?", "Os movimentos ficam sem categoria.", onConfirm = {
            scope.launch { error = change { deleteCategory(item.id) } }
        }, onDismiss = { deleting = null })
    }
}

// ---------------- Tags ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagsScreen(nav: NavController) {
    val loader = rememberLoader("tags") { tags().sortedBy { it.attributes.tag.lowercase() } }
    var dialog by remember { mutableStateOf<Pair<String?, String>?>(null) }
    var selected by remember { mutableStateOf<Item<pt.pirilampo.app.data.Tag>?>(null) }
    var deleting by remember { mutableStateOf<Item<pt.pirilampo.app.data.Tag>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    ManageScaffold(nav, "Etiquetas", loader, onAdd = { dialog = null to "" }, error = error) { list ->
        if (list.isEmpty()) EmptyState(Ti.tags, "Sem etiquetas", "As etiquetas juntam movimentos de categorias diferentes, por exemplo «férias» ou «casa».")
        else SectionCard {
            Text("Toca numa etiqueta para ver os movimentos.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                list.forEach { item ->
                    InputChip(
                        selected = false,
                        onClick = { selected = item },
                        label = { Text(item.attributes.tag) },
                        leadingIcon = { TIcon(Ti.tag, size = 16.dp) },
                    )
                }
            }
        }
    }
    selected?.let { item ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("#${item.attributes.tag}") },
            text = { Text(item.attributes.description?.takeIf { it.isNotBlank() } ?: "O que queres fazer com esta etiqueta?") },
            confirmButton = { TextButton(onClick = { selected = null; nav.navigate(Routes.of("tag", item.id, item.attributes.tag)) }) { Text("Ver movimentos") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { selected = null; dialog = item.id to item.attributes.tag }) { Text("Renomear") }
                    TextButton(onClick = { selected = null; deleting = item }) { Text("Apagar", color = MaterialTheme.colorScheme.error) }
                }
            },
        )
    }
    dialog?.let { (id, current) ->
        InputDialog(if (id == null) "Nova etiqueta" else "Renomear etiqueta", "Etiqueta", current, busy = busy, error = error, onDismiss = { dialog = null; error = null }, onConfirm = { name, _ ->
            busy = true
            scope.launch { error = change { saveTag(id, name) }; busy = false; if (error == null) dialog = null }
        })
    }
    deleting?.let { item ->
        ConfirmDialog("Apagar «${item.attributes.tag}»?", "A etiqueta sai de todos os movimentos.", onConfirm = {
            scope.launch { error = change { deleteTag(item.id) } }
        }, onDismiss = { deleting = null })
    }
}

// ---------------- Budgets ----------------

@Composable
fun BudgetsScreen(nav: NavController) {
    var month by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    val ym = YearMonth.parse(month)
    val loader = rememberLoader(month) {
        coroutineScope {
            val budgets = async { budgets(ym.atDay(1), ym.atEndOfMonth()) }
            val limits = async { runCatching { budgetLimits(ym.atDay(1), ym.atEndOfMonth()) }.getOrDefault(emptyList()) }
            budgets.await().filter { it.attributes.active } to limits.await()
        }
    }
    var newBudget by remember { mutableStateOf(false) }
    var setting by remember { mutableStateOf<Pair<Item<pt.pirilampo.app.data.Budget>, Item<pt.pirilampo.app.data.BudgetLimit>?>?>(null) }
    var renaming by remember { mutableStateOf<Item<pt.pirilampo.app.data.Budget>?>(null) }
    var deleting by remember { mutableStateOf<Item<pt.pirilampo.app.data.Budget>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val f = LocalFinance.current

    ManageScaffold(nav, "Orçamentos", loader, onAdd = { newBudget = true }, header = { MonthSwitcher(ym, { month = it.toString() }) }, error = error) { (budgets, limits) ->
        if (budgets.isEmpty()) {
            EmptyState(Ti.budget, "Sem orçamentos", "Um orçamento é um limite mensal para um tipo de gasto, por exemplo 400 € para supermercado.")
            return@ManageScaffold
        }
        val totalLimit = limits.fold(BigDecimal.ZERO) { a, l -> a + Money.parse(l.attributes.amount) }
        val totalSpent = budgets.fold(BigDecimal.ZERO) { a, b -> a + b.attributes.spent.orEmpty().fold(BigDecimal.ZERO) { x, s -> x + Money.parse(s.sum).abs() } }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCard {
                Text("Gasto em orçamentos", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.Bottom) {
                    AmountText(totalSpent, "€", style = MaterialTheme.typography.headlineSmall)
                    if (totalLimit.signum() > 0) Text("  de ${money(totalLimit)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (totalLimit.signum() > 0) { Spacer(Modifier.height(8.dp)); ProgressBar(totalSpent.toFloat() / totalLimit.toFloat(), if (totalSpent > totalLimit) f.expense else MaterialTheme.colorScheme.primary) }
            }
            budgets.forEach { b ->
                val limit = limits.firstOrNull { it.attributes.budget_id == b.id }
                val spent = b.attributes.spent.orEmpty().fold(BigDecimal.ZERO) { a, s -> a + Money.parse(s.sum).abs() }
                val amount = limit?.let { Money.parse(it.attributes.amount) }
                val over = amount != null && spent > amount
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(b.attributes.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        RowMenu(listOf(
                            "Ver movimentos" to { nav.navigate(Routes.of("budget", b.id, b.attributes.name)) },
                            "Renomear" to { renaming = b },
                            "Apagar" to { deleting = b },
                        ))
                    }
                    if (amount != null) {
                        val left = amount - spent
                        Text(
                            if (over) "Passaste ${money(left.abs())} do limite" else "Restam ${money(left)}",
                            style = MaterialTheme.typography.bodyMedium, color = if (over) f.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                        ProgressBar(spent.toFloat() / amount.toFloat().coerceAtLeast(0.01f), if (over) f.expense else MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(6.dp))
                        Row {
                            Text("${money(spent)} gastos", style = MaterialTheme.typography.bodySmall.merge(AmountStyle), modifier = Modifier.weight(1f))
                            Text("limite ${money(amount)}", style = MaterialTheme.typography.bodySmall.merge(AmountStyle), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        Text("${money(spent)} gastos · sem limite neste mês", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(8.dp))
                    FilledTonalButton(onClick = { setting = b to limit }) { Text(if (limit == null) "Definir limite" else "Alterar limite") }
                }
            }
        }
    }
    if (newBudget) {
        InputDialog("Novo orçamento", "Nome", busy = busy, error = error, secondLabel = "Limite em ${Dates.month(ym).lowercase()} (opcional)", secondNumeric = true, onDismiss = { newBudget = false; error = null }, onConfirm = { name, amount ->
            busy = true
            scope.launch {
                error = change {
                    val created = saveBudget(null, name)
                    Money.parseInput(amount)?.takeIf { it.signum() > 0 }?.let { setBudgetLimit(created.id, null, Money.toApi(it), ym.atDay(1), ym.atEndOfMonth()) }
                }
                busy = false; if (error == null) newBudget = false
            }
        })
    }
    setting?.let { (b, limit) ->
        InputDialog(
            "Limite de ${b.attributes.name}", "Valor para ${Dates.month(ym).lowercase()}", limit?.let { Money.toInput(it.attributes.amount) } ?: "",
            numeric = true, busy = busy, error = error, onDismiss = { setting = null; error = null },
            onConfirm = { text, _ ->
                val value = Money.parseInput(text)
                if (value == null || value.signum() < 0) { error = "Valor inválido."; return@InputDialog }
                busy = true
                scope.launch {
                    error = change {
                        if (value.signum() == 0 && limit != null) deleteBudgetLimit(b.id, limit.id)
                        else setBudgetLimit(b.id, limit?.id, Money.toApi(value), ym.atDay(1), ym.atEndOfMonth())
                    }
                    busy = false; if (error == null) setting = null
                }
            },
        )
    }
    renaming?.let { b ->
        InputDialog("Renomear orçamento", "Nome", b.attributes.name, busy = busy, error = error, onDismiss = { renaming = null; error = null }, onConfirm = { name, _ ->
            busy = true
            scope.launch { error = change { saveBudget(b.id, name) }; busy = false; if (error == null) renaming = null }
        })
    }
    deleting?.let { b ->
        ConfirmDialog("Apagar «${b.attributes.name}»?", "Os movimentos ficam sem orçamento.", onConfirm = {
            scope.launch { error = change { deleteBudget(b.id) } }
        }, onDismiss = { deleting = null })
    }
}

// ---------------- Subscriptions (bills) ----------------

private val frequencies = listOf("weekly" to "Semanal", "monthly" to "Mensal", "quarterly" to "Trimestral", "half-year" to "Semestral", "yearly" to "Anual")

@Composable
fun BillsScreen(nav: NavController) {
    val month = remember { YearMonth.now() }
    val loader = rememberLoader("bills") { bills(month.atDay(1), month.atEndOfMonth()).sortedWith(compareBy({ !it.attributes.active }, { it.attributes.name.lowercase() })) }
    var editing by remember { mutableStateOf<Item<Bill>?>(null) }
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Item<Bill>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val f = LocalFinance.current

    ManageScaffold(nav, "Subscrições", loader, onAdd = { creating = true }, error = error) { list ->
        if (list.isEmpty()) {
            EmptyState(Ti.subscription, "Sem subscrições", "Regista aqui as contas fixas e os débitos diretos para saberes o que já foi pago este mês.")
            return@ManageScaffold
        }
        val monthly = list.filter { it.attributes.active }.fold(BigDecimal.ZERO) { a, b -> a + monthlyCost(b.attributes) }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCard {
                Text("Custo mensal estimado", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(monthly, list.first().attributes.currency_symbol, style = MaterialTheme.typography.headlineSmall)
            }
            SectionCard(padding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                list.forEach { item ->
                    val a = item.attributes
                    val status = billStatus(a, month)
                    val freq = frequencies.firstOrNull { it.first == a.repeat_freq }?.second ?: a.repeat_freq
                    ListRow(
                        a.name,
                        subtitle = listOfNotNull(
                            freq,
                            when {
                                !a.active -> "Inativa"
                                status?.paid == true -> "Pago este mês"
                                status?.due != null -> "Previsto a ${Dates.short(status.due.toString())}"
                                a.next_expected_match != null -> "Próximo: ${Dates.short(a.next_expected_match)}"
                                else -> null
                            },
                        ).joinToString(" · "),
                        leading = {
                            IconBubble(Ti.subscription, if (status?.paid == true) f.income else MaterialTheme.colorScheme.primary, if (status?.paid == true) f.incomeBg else MaterialTheme.colorScheme.primaryContainer, 36.dp)
                        },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AmountText(Money.parse(a.amount_max), a.currency_symbol, style = MaterialTheme.typography.bodyMedium)
                                RowMenu(listOf("Ver movimentos" to { nav.navigate(Routes.of("bill", item.id, a.name)) }, "Editar" to { editing = item }, "Apagar" to { deleting = item }))
                            }
                        },
                        onClick = { nav.navigate(Routes.of("bill", item.id, a.name)) },
                    )
                }
            }
        }
    }
    if (creating || editing != null) {
        BillDialog(editing, onDismiss = { creating = false; editing = null }) { creating = false; editing = null }
    }
    deleting?.let { b ->
        ConfirmDialog("Apagar «${b.attributes.name}»?", "Os movimentos ficam sem subscrição.", onConfirm = {
            scope.launch { error = change { deleteBill(b.id) } }
        }, onDismiss = { deleting = null })
    }
}

private fun monthlyCost(b: Bill): BigDecimal {
    val avg = (Money.parse(b.amount_min) + Money.parse(b.amount_max)).divide(BigDecimal(2))
    val perMonth = when (b.repeat_freq) {
        "weekly" -> avg.multiply(BigDecimal("4.33"))
        "quarterly" -> avg.divide(BigDecimal(3), 2, java.math.RoundingMode.HALF_UP)
        "half-year" -> avg.divide(BigDecimal(6), 2, java.math.RoundingMode.HALF_UP)
        "yearly" -> avg.divide(BigDecimal(12), 2, java.math.RoundingMode.HALF_UP)
        else -> avg
    }
    return perMonth.divide(BigDecimal(b.skip + 1), 2, java.math.RoundingMode.HALF_UP)
}

@Composable
private fun BillDialog(existing: Item<Bill>?, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val a = existing?.attributes
    var name by remember { mutableStateOf(a?.name ?: "") }
    var amount by remember { mutableStateOf(amountField(a?.let { Money.toInput(it.amount_max) } ?: "")) }
    var day by remember { mutableStateOf((Dates.parse(a?.date) ?: LocalDate.now()).dayOfMonth.toString()) }
    var freq by remember { mutableStateOf(a?.repeat_freq ?: "monthly") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (existing == null) "Nova subscrição" else "Editar subscrição") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Nome") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(amount, { amount = autoCommaField(it) }, label = { Text("Valor") }, placeholder = { Text("0,00") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(day, { day = it.filter(Char::isDigit).take(2) }, label = { Text("Dia do pagamento") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Dropdown("Repete", freq, frequencies) { freq = it }
                ErrorBanner(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && name.isNotBlank(), onClick = {
                val value = Money.parseInput(amount.text)
                if (value == null || value.signum() <= 0) { error = "Indica o valor."; return@TextButton }
                val d = day.toIntOrNull()?.coerceIn(1, 28) ?: 1
                val start = (Dates.parse(a?.date) ?: LocalDate.now()).withDayOfMonth(d)
                // Keep a range if the subscription had one; otherwise the exact amount.
                val min = a?.let { Money.parse(it.amount_min) }?.takeIf { it < value } ?: value
                val body = Bodies.bill(name, min, value, start, freq, isNew = a == null)
                busy = true
                scope.launch {
                    error = change { saveBill(existing?.id, body) }
                    busy = false
                    if (error == null) onSaved()
                }
            }) { if (busy) CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.height(18.dp)) else Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancelar") } },
    )
}

// ---------------- Piggy banks ----------------

@Composable
fun PiggyBanksScreen(nav: NavController) {
    val loader = rememberLoader("piggies") { piggyBanks().filter { it.attributes.active } }
    var moving by remember { mutableStateOf<Pair<Item<PiggyBank>, Boolean>?>(null) }   // piggy, adding?
    var creating by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<Item<PiggyBank>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val f = LocalFinance.current

    ManageScaffold(nav, "Mealheiros", loader, onAdd = { creating = true }, error = error) { list ->
        if (list.isEmpty()) {
            EmptyState(Ti.piggy, "Sem mealheiros", "Um mealheiro separa dinheiro de uma conta para um objetivo, como férias ou um fundo de emergência.")
            return@ManageScaffold
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            list.forEach { item ->
                val p = item.attributes
                val current = Money.parse(p.current_amount)
                val target = p.target_amount?.let(Money::parse)?.takeIf { it.signum() > 0 }
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBubble(Ti.piggy, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer, 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium)
                            Text(p.accounts?.mapNotNull { it.name }?.joinToString() ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RowMenu(listOf("Apagar" to { deleting = item }))
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        AmountText(current, p.currency_symbol, style = MaterialTheme.typography.headlineSmall)
                        if (target != null) Text("  de ${money(target, p.currency_symbol)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (target != null) {
                        Spacer(Modifier.height(8.dp))
                        ProgressBar(current.toFloat() / target.toFloat(), if (current >= target) f.income else MaterialTheme.colorScheme.secondary, height = 10.dp)
                    }
                    val extra = listOfNotNull(
                        p.target_date?.let { "Até ${Dates.short(it)}" },
                        p.save_per_month?.let(Money::parse)?.takeIf { it.signum() > 0 }?.let { "poupa ${money(it, p.currency_symbol)}/mês" },
                    )
                    if (extra.isNotEmpty()) Text(extra.joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = { moving = item to true }, modifier = Modifier.weight(1f)) { TIcon(Ti.plus, size = 18.dp); Spacer(Modifier.width(6.dp)); Text("Pôr") }
                        OutlinedButton(onClick = { moving = item to false }, modifier = Modifier.weight(1f), enabled = current.signum() > 0) { TIcon(Ti.minus, size = 18.dp); Spacer(Modifier.width(6.dp)); Text("Tirar") }
                    }
                }
            }
        }
    }
    moving?.let { (item, adding) ->
        InputDialog(if (adding) "Pôr em «${item.attributes.name}»" else "Tirar de «${item.attributes.name}»", "Valor", numeric = true, busy = busy, error = error,
            onDismiss = { moving = null; error = null },
            onConfirm = { text, _ ->
                val value = Money.parseInput(text)
                if (value == null || value.signum() <= 0) { error = "Valor inválido."; return@InputDialog }
                busy = true
                scope.launch {
                    error = change { movePiggyMoney(item, if (adding) value else value.negate()) }
                    busy = false; if (error == null) moving = null
                }
            })
    }
    if (creating) PiggyDialog(onDismiss = { creating = false })
    deleting?.let { p ->
        ConfirmDialog("Apagar «${p.attributes.name}»?", "O dinheiro continua na conta; só o objetivo desaparece.", onConfirm = {
            scope.launch { error = change { deletePiggyBank(p.id) } }
        }, onDismiss = { deleting = null })
    }
}

@Composable
private fun PiggyDialog(onDismiss: () -> Unit) {
    val api by Session.api.collectAsState()
    val accounts = rememberLoader("piggy-accounts") { accounts("asset").filter { it.attributes.active } }
    var name by remember { mutableStateOf("") }
    var target by remember { mutableStateOf(amountField("")) }
    var account by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val options = accounts.data.orEmpty().map { it.id to it.attributes.name }
    if (account == null) options.firstOrNull { true }?.let { account = it.first }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Novo mealheiro") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Objetivo") }, placeholder = { Text("Ex.: Férias") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(target, { target = autoCommaField(it) }, label = { Text("Valor a juntar") }, placeholder = { Text("0,00") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                if (options.isNotEmpty()) Dropdown("Conta onde está o dinheiro", account ?: "", options) { account = it }
                ErrorBanner(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && name.isNotBlank() && account != null, onClick = {
                val value = Money.parseInput(target.text)
                if (value == null || value.signum() <= 0) { error = "Indica o valor a juntar."; return@TextButton }
                val currency = accounts.data.orEmpty().firstOrNull { it.id == account }?.attributes?.currency_code ?: "EUR"
                val body = Bodies.piggyBank(name, value, account!!, currency)
                busy = true
                scope.launch {
                    error = change { savePiggyBank(null, body) }
                    busy = false
                    if (error == null) onDismiss()
                }
            }) { Text("Criar") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancelar") } },
    )
    if (api == null) onDismiss()
}
