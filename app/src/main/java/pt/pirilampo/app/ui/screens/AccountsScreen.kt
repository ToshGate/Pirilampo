package pt.pirilampo.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import pt.pirilampo.app.data.Account
import pt.pirilampo.app.data.Bodies
import pt.pirilampo.app.data.Item
import pt.pirilampo.app.data.Money
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.ui.Routes
import pt.pirilampo.app.ui.popAfterSave
import pt.pirilampo.app.ui.components.AmountText
import pt.pirilampo.app.ui.components.AppTopBar
import pt.pirilampo.app.ui.components.ConfirmDialog
import pt.pirilampo.app.ui.components.EmptyState
import pt.pirilampo.app.ui.components.ErrorBanner
import pt.pirilampo.app.ui.components.ErrorState
import pt.pirilampo.app.ui.components.IconBubble
import pt.pirilampo.app.ui.components.ListRow
import pt.pirilampo.app.ui.components.LoadingBox
import pt.pirilampo.app.ui.components.SectionCard
import pt.pirilampo.app.ui.components.TIcon
import pt.pirilampo.app.ui.components.Ti
import pt.pirilampo.app.ui.components.friendly
import pt.pirilampo.app.ui.components.rememberLoader
import pt.pirilampo.app.ui.components.rememberPaged
import pt.pirilampo.app.ui.theme.LocalFinance
import java.math.BigDecimal
import java.time.LocalDate

private val accountTabs = listOf("asset" to "As minhas", "liabilities" to "Passivos", "expense" to "Despesas", "revenue" to "Receitas")

fun roleLabel(role: String?) = when (role) {
    "defaultAsset" -> "Conta à ordem"
    "sharedAsset" -> "Conta partilhada"
    "savingAsset" -> "Poupança"
    "ccAsset" -> "Cartão de crédito"
    "cashWalletAsset" -> "Carteira"
    else -> null
}

fun liabilityLabel(type: String?) = when (type?.lowercase()) {
    "loan" -> "Empréstimo"
    "debt" -> "Dívida"
    "mortgage" -> "Crédito à habitação"
    else -> "Passivo"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(nav: NavController) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val type = accountTabs[tab].first
    val loader = rememberLoader(type) { accounts(type).sortedWith(compareBy({ !it.attributes.active }, { it.attributes.name.lowercase() })) }

    Scaffold(
        topBar = { AppTopBar("Contas") },
        floatingActionButton = {
            if (type == "asset" || type == "liabilities") {
                FloatingActionButton(onClick = { nav.navigate(Routes.newAccount(type)) }, containerColor = MaterialTheme.colorScheme.primary) { TIcon(Ti.plus, tint = MaterialTheme.colorScheme.onPrimary) }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(Modifier.padding(padding)) {
            PrimaryScrollableTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background, edgePadding = 16.dp) {
                accountTabs.forEachIndexed { i, (_, label) -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(label) }) }
            }
            PullToRefreshBox(isRefreshing = loader.loading && loader.data != null, onRefresh = loader::reload, modifier = Modifier.fillMaxSize()) {
                val list = loader.data
                LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
                    when {
                        list == null && loader.error != null -> item { ErrorState(loader.error!!, loader::reload) }
                        list == null -> item { LoadingBox() }
                        list.isEmpty() -> item { EmptyState(Ti.wallet, "Sem contas deste tipo", if (type == "expense" || type == "revenue") "São criadas sozinhas quando registas movimentos." else null) }
                        else -> {
                            if (type == "asset" || type == "liabilities") {
                                item { TotalCard(list, if (type == "asset") "Total" else "Total em dívida") }
                            }
                            item {
                                SectionCard(padding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                                    list.forEach { item -> AccountRow(item) { nav.navigate(Routes.account(item.id)) } }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TotalCard(list: List<Item<Account>>, label: String) {
    val byCurrency = list.filter { it.attributes.active && it.attributes.include_net_worth }.groupBy { it.attributes.currency_symbol }
    SectionCard {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        byCurrency.forEach { (symbol, items) ->
            val total = items.fold(BigDecimal.ZERO) { a, i -> a + Money.parse(i.attributes.current_balance) }
            AmountText(total, symbol, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

@Composable
private fun AccountRow(item: Item<Account>, onClick: () -> Unit) {
    val a = item.attributes
    val balance = Money.parse(a.current_balance)
    val subtitle = listOfNotNull(
        roleLabel(a.account_role) ?: if (a.type == "liabilities" || a.type == "liability") liabilityLabel(a.liability_type) else null,
        a.iban?.takeIf { it.isNotBlank() }?.let { "•••• " + it.takeLast(4) },
        if (!a.active) "Inativa" else null,
    ).joinToString(" · ")
    ListRow(
        a.name, subtitle = subtitle,
        leading = { IconBubble(accountIcon(a), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer) },
        trailing = {
            if (a.type == "asset" || a.type == "liabilities" || a.type == "liability") {
                AmountText(balance, a.currency_symbol, color = if (balance.signum() < 0) LocalFinance.current.expense else MaterialTheme.colorScheme.onSurface)
            } else TIcon(Ti.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
        },
        onClick = onClick,
    )
}

@Composable
fun AccountScreen(nav: NavController, id: String) {
    val loader = rememberLoader(id) { account(id) }
    val paged = rememberPaged("account", id) { page -> accountTransactions(id, page) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val item = loader.data
    val own = item?.attributes?.type in setOf("asset", "liabilities", "liability")

    Scaffold(
        topBar = {
            AppTopBar(item?.attributes?.name ?: "Conta", onBack = { nav.popBackStack() }, actions = {
                if (item != null) {
                    IconButton(onClick = { nav.navigate(Routes.editAccount(id)) }) { TIcon(Ti.edit, contentDescription = "Editar") }
                    IconButton(onClick = { confirmDelete = true }) { TIcon(Ti.trash, contentDescription = "Apagar") }
                }
            })
        },
        floatingActionButton = {
            if (own) FloatingActionButton(onClick = { nav.navigate(Routes.newTx("withdrawal", id)) }, containerColor = MaterialTheme.colorScheme.primary) { TIcon(Ti.plus, tint = MaterialTheme.colorScheme.onPrimary) }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val listState = rememberLazyListState()
        LoadMoreOnScroll(listState, paged)
        LazyColumn(Modifier.padding(padding).fillMaxSize(), state = listState, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp)) {
            item {
                ErrorBanner(error)
                when {
                    item == null && loader.error != null -> ErrorState(loader.error!!, loader::reload)
                    item == null -> LoadingBox()
                    else -> {
                        val a = item.attributes
                        SectionCard {
                            Text(
                                roleLabel(a.account_role) ?: when (a.type) { "expense" -> "Conta de despesa"; "revenue" -> "Conta de receita"; else -> liabilityLabel(a.liability_type) },
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (own) {
                                AmountText(Money.parse(a.current_balance), a.currency_symbol, style = MaterialTheme.typography.headlineMedium)
                            }
                            a.iban?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            if (a.account_role == "ccAsset" && a.monthly_payment_date != null) {
                                Text("Pagamento mensal: dia ${pt.pirilampo.app.data.Dates.parse(a.monthly_payment_date)?.dayOfMonth ?: "?"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (!a.notes.isNullOrBlank()) { Spacer(Modifier.height(6.dp)); Text(a.notes, style = MaterialTheme.typography.bodyMedium) }
                        }
                    }
                }
            }
            transactionItems(paged, nav, "Sem movimentos", null, perspectiveAccountId = if (own) id else null)
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            "Apagar conta?", "Os movimentos desta conta também são apagados no Firefly III. Esta ação não pode ser desfeita.",
            onConfirm = {
                scope.launch {
                    try { Session.api.value?.deleteAccount(id); Session.changed(); nav.popAfterSave() } catch (e: Exception) { error = e.friendly() }
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountFormScreen(nav: NavController, id: String?, initialType: String) {
    val existing = rememberLoader(id) { id?.let { account(it) } }
    var loadedOnce by remember { mutableStateOf(id == null) }
    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(initialType) }
    var role by rememberSaveable { mutableStateOf("defaultAsset") }
    var liability by rememberSaveable { mutableStateOf("debt") }
    var opening by rememberSaveable { mutableStateOf("") }
    var iban by rememberSaveable { mutableStateOf("") }
    var notes by rememberSaveable { mutableStateOf("") }
    var active by rememberSaveable { mutableStateOf(true) }
    var paymentDay by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(existing.data) {
        val a = existing.data?.attributes ?: return@LaunchedEffect
        if (loadedOnce) return@LaunchedEffect
        name = a.name; type = if (a.type == "liability") "liabilities" else a.type; role = a.account_role ?: "defaultAsset"
        liability = a.liability_type ?: "debt"; iban = a.iban ?: ""; notes = a.notes ?: ""; active = a.active
        opening = a.opening_balance?.let { if (Money.parse(it).signum() == 0) "" else Money.parse(it).toPlainString().replace('.', ',') } ?: ""
        paymentDay = pt.pirilampo.app.data.Dates.parse(a.monthly_payment_date)?.dayOfMonth?.toString() ?: ""
        loadedOnce = true
    }

    fun save() {
        if (name.isBlank()) { error = "Dá um nome à conta."; return }
        val openingValue = if (opening.isBlank()) null else Money.parseInput(opening) ?: run { error = "Saldo inicial inválido."; return }
        val body = Bodies.account(
            isNew = id == null, name = name, type = type, role = role, liabilityType = liability, opening = openingValue,
            openingDate = existing.data?.attributes?.opening_balance_date?.take(10), paymentDay = paymentDay.toIntOrNull(),
            iban = iban, notes = notes, active = active,
        )
        saving = true; error = null
        scope.launch {
            try {
                Session.api.value!!.saveAccount(id, body)
                Session.changed()
                nav.popAfterSave()
            } catch (e: Exception) {
                error = e.friendly()
            } finally { saving = false }
        }
    }

    Scaffold(topBar = { AppTopBar(if (id == null) "Nova conta" else "Editar conta", onBack = { nav.popBackStack() }) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        if (!loadedOnce) { LoadingBox(Modifier.padding(padding)); return@Scaffold }
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCard {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Nome") }, singleLine = true)
                Spacer(Modifier.height(8.dp))
                if (type == "asset") {
                    Dropdown("Tipo de conta", role, listOf("defaultAsset", "sharedAsset", "savingAsset", "ccAsset", "cashWalletAsset").map { it to roleLabel(it)!! }) { role = it }
                } else if (type == "liabilities") {
                    Dropdown("Tipo de passivo", liability, listOf("loan", "debt", "mortgage").map { it to liabilityLabel(it) }) { liability = it }
                }
                if (type == "asset" && role == "ccAsset") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(paymentDay, { paymentDay = it.filter(Char::isDigit).take(2) }, Modifier.fillMaxWidth(), label = { Text("Dia de pagamento do cartão") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                }
                if (type == "asset" || type == "liabilities") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        opening, { opening = it }, Modifier.fillMaxWidth(),
                        label = { Text(if (type == "liabilities") "Valor em dívida" else "Saldo inicial") },
                        supportingText = { Text(if (type == "asset" && role == "ccAsset") "Num cartão, o valor em dívida vai em negativo (ex.: −250)." else "Saldo no dia em que começas a usar o Firefly III.") },
                        singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    )
                    OutlinedTextField(iban, { iban = it }, Modifier.fillMaxWidth(), label = { Text("IBAN (opcional)") }, singleLine = true)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Notas") }, minLines = 2)
                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Ativa", Modifier.weight(1f))
                    Switch(active, { active = it })
                }
            }
            ErrorBanner(error)
            Button(onClick = ::save, enabled = !saving, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                if (saving) CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.height(20.dp)) else Text("Guardar")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Dropdown(label: String, value: String, options: List<Pair<String, String>>, onSelect: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = it }) {
        OutlinedTextField(
            value = options.firstOrNull { it.first == value }?.second ?: value, onValueChange = {}, readOnly = true,
            label = { Text(label) }, trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (key, text) -> DropdownMenuItem(text = { Text(text) }, onClick = { onSelect(key); open = false }) }
        }
    }
}
