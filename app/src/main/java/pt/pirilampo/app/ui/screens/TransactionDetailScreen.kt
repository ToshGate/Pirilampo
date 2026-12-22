package pt.pirilampo.app.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AssistChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import pt.pirilampo.app.data.Dates
import pt.pirilampo.app.data.Money
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.data.Split
import pt.pirilampo.app.ui.Routes
import pt.pirilampo.app.ui.popAfterSave
import pt.pirilampo.app.ui.components.AmountText
import pt.pirilampo.app.ui.components.AppTopBar
import pt.pirilampo.app.ui.components.ConfirmDialog
import pt.pirilampo.app.ui.components.ErrorBanner
import pt.pirilampo.app.ui.components.ErrorState
import pt.pirilampo.app.ui.components.IconBubble
import pt.pirilampo.app.ui.components.LoadingBox
import pt.pirilampo.app.ui.components.SectionCard
import pt.pirilampo.app.ui.components.TIcon
import pt.pirilampo.app.ui.components.Ti
import pt.pirilampo.app.ui.components.TxKind
import pt.pirilampo.app.ui.components.friendly
import pt.pirilampo.app.ui.components.kindColors
import pt.pirilampo.app.ui.components.kindIcon
import pt.pirilampo.app.ui.components.kindLabel
import pt.pirilampo.app.ui.components.rememberLoader
import pt.pirilampo.app.ui.components.summarize

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionDetailScreen(nav: NavController, id: String) {
    val loader = rememberLoader(id) { transaction(id) }
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val item = loader.data

    Scaffold(
        topBar = {
            AppTopBar("Movimento", onBack = { nav.popBackStack() }, actions = {
                if (item != null) {
                    IconButton(onClick = { nav.navigate(Routes.editTx(id)) }, enabled = item.attributes.transactions.size == 1) { TIcon(Ti.edit, contentDescription = "Editar") }
                    IconButton(onClick = { confirmDelete = true }) { TIcon(Ti.trash, contentDescription = "Apagar") }
                }
            })
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        when {
            item == null && loader.error != null -> ErrorState(loader.error!!, loader::reload, Modifier.padding(padding))
            item == null -> LoadingBox(Modifier.padding(padding))
            else -> {
                val tx = summarize(item)
                val (color, bg) = kindColors(tx.kind)
                LazyColumn(Modifier.padding(padding).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item {
                        Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            IconBubble(kindIcon(tx.kind), color, bg, 64.dp)
                            Spacer(Modifier.height(12.dp))
                            Text(tx.title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                            Spacer(Modifier.height(4.dp))
                            AmountText(
                                if (tx.kind == TxKind.EXPENSE) tx.total.negate() else tx.total, tx.first.currency_symbol,
                                color = if (tx.kind == TxKind.EXPENSE) MaterialTheme.colorScheme.onSurface else color,
                                style = MaterialTheme.typography.headlineLarge, signed = tx.kind == TxKind.INCOME,
                                decimals = tx.first.currency_decimal_places,
                            )
                            Text("${kindLabel(tx.kind)} · ${tx.date?.let(Dates::long) ?: ""}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        ErrorBanner(error)
                        if (item.attributes.transactions.size > 1) {
                            Text(
                                "Este movimento tem ${item.attributes.transactions.size} divisões. Para o editar usa o Firefly III no browser.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    item.attributes.transactions.forEachIndexed { index, split ->
                        item { SplitCard(split, index, item.attributes.transactions.size, nav) }
                    }
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog("Apagar movimento?", "Esta ação não pode ser desfeita.", onConfirm = {
            scope.launch {
                try {
                    Session.api.value?.deleteTransaction(id)
                    Session.changed()
                    nav.popAfterSave()
                } catch (e: Exception) {
                    error = e.friendly()
                }
            }
        }, onDismiss = { confirmDelete = false })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SplitCard(s: Split, index: Int, count: Int, nav: NavController) {
    SectionCard {
        if (count > 1) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Divisão ${index + 1}: ${s.description}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                AmountText(Money.parse(s.amount), s.currency_symbol, style = MaterialTheme.typography.titleSmall)
            }
            Spacer(Modifier.height(8.dp))
        }
        DetailRow(Ti.arrowRight, "De", s.source_name ?: "—") { s.source_id?.let { if (s.source_type?.contains("Asset") == true || s.source_type?.contains("Loan") == true || s.source_type?.contains("Debt") == true) nav.navigate(Routes.account(it)) } }
        DetailRow(Ti.arrowRight, "Para", s.destination_name ?: "—") { s.destination_id?.let { if (s.destination_type?.contains("Asset") == true) nav.navigate(Routes.account(it)) } }
        DetailRow(Ti.category, "Categoria", s.category_name ?: "Sem categoria") { s.category_id?.let { nav.navigate(Routes.of("category", it, s.category_name ?: "")) } }
        if (s.budget_name != null) DetailRow(Ti.budget, "Orçamento", s.budget_name) { s.budget_id?.let { nav.navigate(Routes.of("budget", it, s.budget_name)) } }
        if (s.billOrSubscriptionName != null) DetailRow(Ti.subscription, "Subscrição", s.billOrSubscriptionName!!) { s.billOrSubscriptionId?.let { nav.navigate(Routes.of("bill", it, s.billOrSubscriptionName!!)) } }
        DetailRow(Ti.calendar, "Data", Dates.parse(s.date)?.let(Dates::full) ?: s.date, null)
        if (s.foreign_amount != null && Money.parse(s.foreign_amount).signum() != 0) {
            DetailRow(Ti.coins, "Moeda estrangeira", Money.format(s.foreign_amount, s.foreign_currency_symbol ?: s.foreign_currency_code ?: ""), null)
        }
        if (!s.tags.isNullOrEmpty()) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                s.tags.forEach { tag ->
                    AssistChip(onClick = { nav.navigate(Routes.of("tag", tag, tag)) }, label = { Text(tag) }, leadingIcon = { TIcon(Ti.tag, size = 16.dp) })
                }
            }
        }
        if (!s.notes.isNullOrBlank()) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
            Row {
                TIcon(Ti.notes, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp)
                Spacer(Modifier.width(12.dp))
                Text(s.notes, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun DetailRow(icon: Int, label: String, value: String, onClick: (() -> Unit)?) {
    pt.pirilampo.app.ui.components.ListRow(
        title = value,
        subtitle = label,
        leading = { TIcon(icon, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp) },
        trailing = if (onClick != null) ({ TIcon(Ti.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp) }) else null,
        onClick = onClick,
    )
}
