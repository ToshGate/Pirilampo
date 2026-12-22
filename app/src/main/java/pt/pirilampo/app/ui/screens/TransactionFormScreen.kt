package pt.pirilampo.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import pt.pirilampo.app.ui.components.ConfirmDialog
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import pt.pirilampo.app.ui.components.amountField
import pt.pirilampo.app.ui.components.autoCommaField
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import pt.pirilampo.app.data.AutocompleteAccount
import pt.pirilampo.app.data.Dates
import pt.pirilampo.app.data.Lookups
import pt.pirilampo.app.data.Money
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.data.TransactionBody
import pt.pirilampo.app.ui.components.AppTopBar
import pt.pirilampo.app.ui.popAfterSave
import pt.pirilampo.app.ui.components.ErrorBanner
import pt.pirilampo.app.ui.components.LoadingBox
import pt.pirilampo.app.ui.components.PickOption
import pt.pirilampo.app.ui.components.PickerSheet
import pt.pirilampo.app.ui.components.SectionCard
import pt.pirilampo.app.ui.components.TIcon
import pt.pirilampo.app.ui.components.Ti
import pt.pirilampo.app.ui.components.TxKind
import pt.pirilampo.app.ui.components.friendly
import pt.pirilampo.app.ui.components.kindColors
import pt.pirilampo.app.ui.components.kindOf
import pt.pirilampo.app.ui.theme.AmountStyle
import pt.pirilampo.app.util.AppLog
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private enum class Sheet { SOURCE, DESTINATION, CATEGORY, TAGS, BUDGET, BILL }

/** What the user can change in the form; compared with the starting point to know if leaving loses work. */
private data class FormSnapshot(
    val type: String, val amount: String, val description: String, val date: String,
    val source: String?, val destination: String?, val counterparty: String, val category: String?,
    val tags: List<String>, val budget: String?, val bill: String?, val notes: String,
)

/** Account picked from the list (id) or typed by name (Firefly creates expense/revenue accounts by name). */
private data class AccountRef(val id: String?, val name: String)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionFormScreen(nav: NavController, editId: String?, initialType: String, accountId: String?) {
    val api by Session.api.collectAsState()
    val lookups by Lookups.data.collectAsState()
    val scope = rememberCoroutineScope()

    var type by rememberSaveable { mutableStateOf(initialType) }
    var amount by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var description by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var time by rememberSaveable { mutableStateOf<String?>(null) }
    var source by remember { mutableStateOf<AccountRef?>(null) }
    var destination by remember { mutableStateOf<AccountRef?>(null) }
    var counterparty by rememberSaveable { mutableStateOf("") }
    var counterpartyId by rememberSaveable { mutableStateOf<String?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    val tags = remember { mutableStateListOf<String>() }
    var budget by remember { mutableStateOf<PickOption?>(null) }
    var bill by remember { mutableStateOf<PickOption?>(null) }
    var notes by rememberSaveable { mutableStateOf("") }
    var journalId by remember { mutableStateOf<String?>(null) }
    var baseline by remember { mutableStateOf<FormSnapshot?>(null) }
    var confirmExit by remember { mutableStateOf(false) }

    var sheet by remember { mutableStateOf<Sheet?>(null) }
    var showDate by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var prefilled by remember { mutableStateOf(editId == null) }
    var lookupsReady by remember { mutableStateOf(false) }
    val amountFocus = remember { FocusRequester() }

    fun snapshotOf() = FormSnapshot(
        type, amount.text, description.trim(), date, source?.id, destination?.id, counterparty.trim(), category,
        tags.toList(), budget?.id, bill?.id, notes.trim(),
    )

    // New: anything the user typed or picked counts (the default account and today's date don't).
    // Editing: any difference from the transaction as it was loaded.
    val dirty = if (editId == null) {
        amount.text.isNotEmpty() || description.isNotBlank() || counterparty.isNotBlank() || category != null ||
            tags.isNotEmpty() || budget != null || bill != null || notes.isNotBlank() || date != LocalDate.now().toString()
    } else {
        baseline != null && baseline != snapshotOf()
    }

    fun leave() {
        if (dirty && !saving) confirmExit = true else nav.popBackStack()
    }
    BackHandler(enabled = dirty && !saving) { confirmExit = true }

    val kind = kindOf(type)
    val (kindColor, _) = kindColors(kind)

    // Lists for the pickers, then the transaction when editing.
    LaunchedEffect(api) {
        val a = api ?: return@LaunchedEffect
        try {
            Lookups.load(a)
            lookupsReady = true
            if (editId != null && !prefilled) {
                val group = a.transaction(editId)
                val s = group.attributes.transactions.first()
                type = s.type
                journalId = s.transaction_journal_id
                amount = amountField(Money.toInput(s.amount))
                description = s.description
                Dates.parse(s.date)?.let { date = it.toString() }
                time = runCatching { OffsetDateTime.parse(s.date).toLocalTime().toString() }.getOrNull()
                val src = AccountRef(s.source_id, s.source_name ?: "")
                val dst = AccountRef(s.destination_id, s.destination_name ?: "")
                when (kindOf(s.type)) {
                    TxKind.EXPENSE -> { source = src; counterparty = dst.name.takeIf { it != "(cash)" } ?: ""; counterpartyId = dst.id.takeIf { counterparty.isNotEmpty() } }
                    TxKind.INCOME -> { destination = dst; counterparty = src.name.takeIf { it != "(cash)" } ?: ""; counterpartyId = src.id.takeIf { counterparty.isNotEmpty() } }
                    else -> { source = src; destination = dst }
                }
                category = s.category_name
                tags.clear(); tags.addAll(s.tags.orEmpty())
                budget = s.budget_id?.let { PickOption(it, s.budget_name ?: "") }
                bill = s.billOrSubscriptionId?.let { PickOption(it, s.billOrSubscriptionName ?: "") }
                notes = s.notes ?: ""
                prefilled = true
                baseline = snapshotOf()
            }
        } catch (e: Exception) {
            error = e.friendly()
        }
    }

    // Default own account: the one we came from, otherwise the first regular asset account.
    LaunchedEffect(lookupsReady, type) {
        if (!lookupsReady || editId != null) return@LaunchedEffect
        val own = lookups.ownAccounts
        val preferred = own.firstOrNull { it.id == accountId }
            ?: own.firstOrNull { it.attributes.type == "asset" && it.attributes.account_role == "defaultAsset" }
            ?: own.firstOrNull()
        val ref = preferred?.let { AccountRef(it.id, it.attributes.name) }
        when (kindOf(type)) {
            TxKind.EXPENSE -> if (source == null) source = ref
            TxKind.INCOME -> if (destination == null) destination = ref
            else -> {
                if (source == null) source = ref
                if (destination == null || destination?.id == source?.id) {
                    destination = own.firstOrNull { it.id != source?.id }?.let { AccountRef(it.id, it.attributes.name) }
                }
            }
        }
    }
    LaunchedEffect(prefilled) { if (prefilled && editId == null) runCatching { delay(250); amountFocus.requestFocus() } }

    val ownAccount = when (kind) {
        TxKind.INCOME -> destination
        else -> source
    }
    val currency = lookups.ownAccounts.firstOrNull { it.id == ownAccount?.id }?.attributes?.currency_symbol ?: "€"

    fun save() {
        val a = api ?: return
        val value = Money.parseInput(amount.text)
        if (value == null || value.signum() <= 0) { error = "Indica um valor maior que zero."; return }
        val (src, dst) = when (kind) {
            TxKind.EXPENSE -> source to AccountRef(counterpartyId, counterparty)
            TxKind.INCOME -> AccountRef(counterpartyId, counterparty) to destination
            else -> source to destination
        }
        if (kind == TxKind.EXPENSE && src?.id == null) { error = "Escolhe a conta de onde sai o dinheiro."; return }
        if (kind == TxKind.INCOME && dst?.id == null) { error = "Escolhe a conta onde entra o dinheiro."; return }
        if (kind == TxKind.TRANSFER && (src?.id == null || dst?.id == null)) { error = "Escolhe as duas contas da transferência."; return }
        if (kind == TxKind.TRANSFER && src?.id == dst?.id) { error = "As contas de origem e destino têm de ser diferentes."; return }
        val title = description.trim().ifEmpty {
            counterparty.trim().ifEmpty { category ?: when (kind) { TxKind.INCOME -> "Receita"; TxKind.TRANSFER -> "Transferência"; else -> "Despesa" } }
        }
        val day = LocalDate.parse(date)
        val clock = time?.let { runCatching { LocalTime.parse(it) }.getOrNull() } ?: if (day == LocalDate.now()) LocalTime.now().withNano(0) else LocalTime.NOON
        val offset = ZoneId.systemDefault().rules.getOffset(day.atTime(clock))
        val stamp = OffsetDateTime.of(day, clock, offset).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
        val body = TransactionBody.build(
            type = type, date = stamp, amount = Money.toApi(value), description = title,
            sourceId = src?.id, sourceName = src?.name, destinationId = dst?.id, destinationName = dst?.name,
            categoryName = category, budgetId = if (kind == TxKind.EXPENSE) budget?.id else null,
            billId = if (kind == TxKind.EXPENSE) bill?.id else null, tags = tags.toList(), notes = notes, journalId = journalId,
        )
        saving = true; error = null
        scope.launch {
            try {
                a.saveTransaction(editId, body)
                AppLog.i("Form", if (editId == null) "Movimento criado ($type)" else "Movimento atualizado")
                Session.changed()
                nav.popAfterSave()
            } catch (e: Exception) {
                error = e.friendly()
            } finally {
                saving = false
            }
        }
    }

    Scaffold(
        topBar = {
            AppTopBar(if (editId == null) "Novo movimento" else "Editar movimento", onBack = ::leave)
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.background) {
                Button(
                    onClick = ::save, enabled = !saving && prefilled,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(16.dp).height(54.dp),
                ) {
                    if (saving) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else { TIcon(Ti.check, size = 20.dp); Spacer(Modifier.width(8.dp)); Text("Guardar", fontSize = 16.sp) }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        if (!prefilled) {
            Column(Modifier.padding(padding)) { LoadingBox(); ErrorBanner(error) }
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf("withdrawal" to "Despesa", "deposit" to "Receita", "transfer" to "Transferência").forEachIndexed { i, (value, label) ->
                    SegmentedButton(
                        selected = type == value,
                        onClick = { if (editId == null || type == value) type = value },
                        enabled = editId == null || type == value,
                        shape = SegmentedButtonDefaults.itemShape(i, 3),
                        label = { Text(label, maxLines = 1) },
                    )
                }
            }

            // Amount
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Valor", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicTextField(
                        value = amount,
                        onValueChange = { new -> amount = autoCommaField(new); error = null },
                        modifier = Modifier.focusRequester(amountFocus).width(220.dp),
                        textStyle = MaterialTheme.typography.displayMedium.merge(AmountStyle).copy(color = kindColor, textAlign = TextAlign.End),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        cursorBrush = SolidColor(kindColor),
                        decorationBox = { inner ->
                            if (amount.text.isEmpty()) Text("0,00", style = MaterialTheme.typography.displayMedium.merge(AmountStyle), color = kindColor.copy(alpha = 0.3f), textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
                            inner()
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(currency, style = MaterialTheme.typography.headlineMedium, color = kindColor.copy(alpha = 0.7f))
                }
            }

            ErrorBanner(error)

            SectionCard(padding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                when (kind) {
                    TxKind.EXPENSE -> {
                        FieldRow(Ti.wallet, "Pago com", source?.name, "Escolher conta") { sheet = Sheet.SOURCE }
                        Divider()
                        CounterpartyField("Pago a", "Ex.: Continente, EDP", counterparty, listOf("Expense account"), { counterparty = it; counterpartyId = null }) { counterparty = it.name; counterpartyId = it.id }
                    }
                    TxKind.INCOME -> {
                        CounterpartyField("Recebido de", "Ex.: Empresa, Reembolso", counterparty, listOf("Revenue account"), { counterparty = it; counterpartyId = null }) { counterparty = it.name; counterpartyId = it.id }
                        Divider()
                        FieldRow(Ti.wallet, "Para a conta", destination?.name, "Escolher conta") { sheet = Sheet.DESTINATION }
                    }
                    else -> {
                        FieldRow(Ti.wallet, "De", source?.name, "Escolher conta") { sheet = Sheet.SOURCE }
                        Divider()
                        FieldRow(Ti.arrowRight, "Para", destination?.name, "Escolher conta") { sheet = Sheet.DESTINATION }
                    }
                }
                Divider()
                FieldRow(Ti.calendar, "Data", Dates.long(LocalDate.parse(date)), null) { showDate = true }
            }

            SectionCard(padding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                FieldRow(Ti.category, "Categoria", category, "Sem categoria") { sheet = Sheet.CATEGORY }
                Divider()
                Column(Modifier.fillMaxWidth().padding(vertical = 10.dp, horizontal = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TIcon(Ti.tags, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp)
                        Spacer(Modifier.width(12.dp))
                        Text("Etiquetas", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(Modifier.padding(start = 32.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.forEach { tag ->
                            InputChip(selected = true, onClick = { tags.remove(tag) }, label = { Text(tag) }, trailingIcon = { TIcon(Ti.close, size = 16.dp) })
                        }
                        AssistChip(onClick = { sheet = Sheet.TAGS }, label = { Text(if (tags.isEmpty()) "Adicionar" else "Mais") }, leadingIcon = { TIcon(Ti.plus, size = 16.dp) })
                    }
                }
                if (kind == TxKind.EXPENSE) {
                    Divider()
                    FieldRow(Ti.budget, "Orçamento", budget?.label, "Sem orçamento") { sheet = Sheet.BUDGET }
                    if (lookups.bills.isNotEmpty() || bill != null) {
                        Divider()
                        FieldRow(Ti.subscription, "Subscrição", bill?.label, "Nenhuma") { sheet = Sheet.BILL }
                    }
                }
            }

            SectionCard(padding = PaddingValues(12.dp)) {
                OutlinedTextField(
                    description, { description = it }, Modifier.fillMaxWidth(), label = { Text("Descrição") },
                    placeholder = { Text(counterparty.ifBlank { "Opcional" }) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    notes, { notes = it }, Modifier.fillMaxWidth(), label = { Text("Notas") }, minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }

    // ----- pickers -----
    val ownOptions = lookups.ownAccounts.map { PickOption(it.id, it.attributes.name, Money.format(it.attributes.current_balance, it.attributes.currency_symbol)) }
    when (sheet) {
        Sheet.SOURCE -> PickerSheet("Conta de origem", ownOptions, setOfNotNull(source?.id), { sheet = null }, onPick = { it?.let { o -> source = AccountRef(o.id, o.label) } })
        Sheet.DESTINATION -> PickerSheet("Conta de destino", ownOptions.filter { kind != TxKind.TRANSFER || it.id != source?.id }, setOfNotNull(destination?.id), { sheet = null }, onPick = { it?.let { o -> destination = AccountRef(o.id, o.label) } })
        Sheet.CATEGORY -> PickerSheet(
            "Categoria",
            lookups.categories.map { PickOption(it.attributes.name, it.attributes.name) },
            setOfNotNull(category),
            { sheet = null },
            noneLabel = "Sem categoria",
            createLabel = { "Criar categoria «$it»" },
            onCreate = { name ->
                val created = api!!.saveCategory(null, name)
                Lookups.addCategory(created)
                AppLog.i("Form", "Categoria criada no registo")
                PickOption(created.attributes.name, created.attributes.name)
            },
            onPick = { category = it?.label },
        )
        Sheet.TAGS -> PickerSheet(
            "Etiquetas",
            lookups.tags.map { PickOption(it.attributes.tag, it.attributes.tag) },
            tags.toSet(),
            { sheet = null },
            multi = true,
            createLabel = { "Criar etiqueta «$it»" },
            onCreate = { name ->
                val created = api!!.saveTag(null, name)
                Lookups.addTag(created)
                AppLog.i("Form", "Etiqueta criada no registo")
                PickOption(created.attributes.tag, created.attributes.tag)
            },
            onToggle = { o -> if (o.id in tags) tags.remove(o.id) else tags.add(o.id) },
        )
        Sheet.BUDGET -> PickerSheet(
            "Orçamento",
            lookups.budgets.map { PickOption(it.id, it.attributes.name) },
            setOfNotNull(budget?.id),
            { sheet = null },
            noneLabel = "Sem orçamento",
            createLabel = { "Criar orçamento «$it»" },
            onCreate = { name ->
                val created = api!!.saveBudget(null, name)
                Lookups.addBudget(created)
                PickOption(created.id, created.attributes.name)
            },
            onPick = { budget = it },
        )
        Sheet.BILL -> PickerSheet(
            "Subscrição",
            lookups.bills.map { PickOption(it.id, it.attributes.name, Money.format(it.attributes.amount_max, it.attributes.currency_symbol)) },
            setOfNotNull(bill?.id),
            { sheet = null },
            noneLabel = "Nenhuma",
            onPick = { bill = it },
        )
        null -> Unit
    }

    if (confirmExit) {
        ConfirmDialog(
            title = if (editId == null) "Descartar este registo?" else "Descartar as alterações?",
            message = if (editId == null) "Os dados que preencheste vão perder-se." else "As alterações que fizeste a este movimento vão perder-se.",
            confirm = "Descartar",
            onConfirm = { nav.popBackStack() },
            onDismiss = { confirmExit = false },
            dismissLabel = "Continuar a editar",
        )
    }

    if (showDate) {
        val initialMillis = LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    showDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text("Cancelar") } },
        ) { DatePicker(state) }
    }
}

@Composable
private fun Divider() = HorizontalDivider(Modifier.padding(start = 36.dp), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
private fun FieldRow(@DrawableRes icon: Int, label: String, value: String?, placeholder: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TIcon(icon, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value?.takeIf { it.isNotBlank() } ?: placeholder ?: "",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (value.isNullOrBlank()) FontWeight.Normal else FontWeight.Medium,
                color = if (value.isNullOrBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        TIcon(Ti.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp)
    }
}

/** Free text with suggestions from the server; a new name becomes a new expense/revenue account on save. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CounterpartyField(label: String, hint: String, value: String, types: List<String>, onType: (String) -> Unit, onPick: (AutocompleteAccount) -> Unit) {
    val api by Session.api.collectAsState()
    var suggestions by remember { mutableStateOf<List<AutocompleteAccount>>(emptyList()) }
    var picked by remember { mutableStateOf(false) }
    LaunchedEffect(value) {
        if (picked) { picked = false; suggestions = emptyList(); return@LaunchedEffect }
        delay(250)
        suggestions = if (value.isBlank()) emptyList() else runCatching { api?.autocompleteAccounts(value, types).orEmpty() }.getOrDefault(emptyList()).take(6)
    }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TIcon(Ti.store, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp)
            Spacer(Modifier.width(12.dp))
            OutlinedTextField(
                value, onType, Modifier.weight(1f), label = { Text(label) }, placeholder = { Text(hint) }, singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                trailingIcon = if (value.isNotEmpty()) ({ IconButton(onClick = { onType("") }) { TIcon(Ti.close, size = 18.dp) } }) else null,
            )
        }
        val exact = suggestions.any { it.name.equals(value.trim(), ignoreCase = true) }
        if (suggestions.isNotEmpty() && !exact) {
            FlowRow(Modifier.padding(start = 32.dp, top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                suggestions.forEach { s ->
                    AssistChip(onClick = { picked = true; onPick(s) }, label = { Text(s.name, maxLines = 1) })
                }
            }
        }
        if (value.isNotBlank() && suggestions.isNotEmpty() && !exact || value.isNotBlank() && suggestions.isEmpty()) {
            Text(
                "Se não escolheres uma sugestão, «${value.trim()}» é criada como nova entidade.",
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 32.dp, top = 4.dp),
            )
        }
    }
}
