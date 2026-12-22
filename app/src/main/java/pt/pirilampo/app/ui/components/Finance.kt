package pt.pirilampo.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import pt.pirilampo.app.data.Dates
import pt.pirilampo.app.data.Item
import pt.pirilampo.app.data.Money
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.data.Split
import pt.pirilampo.app.data.TransactionGroup
import pt.pirilampo.app.ui.theme.AmountStyle
import pt.pirilampo.app.ui.theme.LocalFinance
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/** Money as text, hidden as "•••" while the privacy toggle is on. */
@Composable
fun money(amount: BigDecimal, symbol: String = "€", decimals: Int = 2, signed: Boolean = false): String {
    val hide by Session.hideAmounts.collectAsState()
    return if (hide) "••• $symbol" else Money.format(amount, symbol, decimals, signed)
}

@Composable
fun money(amount: String?, symbol: String = "€", decimals: Int = 2, signed: Boolean = false) = money(Money.parse(amount), symbol, decimals, signed)

@Composable
fun AmountText(amount: BigDecimal, symbol: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurface, style: TextStyle = MaterialTheme.typography.bodyLarge, signed: Boolean = false, decimals: Int = 2) {
    Text(money(amount, symbol, decimals, signed), modifier = modifier, color = color, style = style.merge(AmountStyle), maxLines = 1)
}

enum class TxKind { EXPENSE, INCOME, TRANSFER, OTHER }

fun kindOf(type: String): TxKind = when (type.lowercase()) {
    "withdrawal" -> TxKind.EXPENSE
    "deposit" -> TxKind.INCOME
    "transfer" -> TxKind.TRANSFER
    else -> TxKind.OTHER
}

fun kindLabel(kind: TxKind) = when (kind) {
    TxKind.EXPENSE -> "Despesa"
    TxKind.INCOME -> "Receita"
    TxKind.TRANSFER -> "Transferência"
    TxKind.OTHER -> "Outro"
}

@Composable
fun kindColors(kind: TxKind): Pair<Color, Color> {
    val f = LocalFinance.current
    return when (kind) {
        TxKind.EXPENSE -> f.expense to f.expenseBg
        TxKind.INCOME -> f.income to f.incomeBg
        TxKind.TRANSFER -> f.transfer to f.transferBg
        TxKind.OTHER -> MaterialTheme.colorScheme.onSurfaceVariant to MaterialTheme.colorScheme.surfaceContainerHighest
    }
}

fun kindIcon(kind: TxKind) = when (kind) {
    TxKind.EXPENSE -> Ti.expense
    TxKind.INCOME -> Ti.income
    TxKind.TRANSFER -> Ti.transfer
    TxKind.OTHER -> Ti.receipt
}

/** Totals of a group (all splits) with the first split's details. */
data class TxSummary(val id: String, val first: Split, val splits: Int, val total: BigDecimal, val title: String, val kind: TxKind, val date: LocalDate?)

fun summarize(item: Item<TransactionGroup>): TxSummary {
    val splits = item.attributes.transactions
    val first = splits.firstOrNull() ?: Split()
    val total = splits.fold(BigDecimal.ZERO) { acc, s -> acc + Money.parse(s.amount).abs() }
    val title = item.attributes.group_title?.takeIf { it.isNotBlank() && splits.size > 1 } ?: first.description
    return TxSummary(item.id, first, splits.size, total, title, kindOf(first.type), Dates.parse(first.date))
}

/**
 * One transaction in a list. [perspectiveAccountId]: inside an account's screen, a transfer shows as
 * money in or out of that account.
 */
@Composable
fun TransactionRow(tx: TxSummary, onClick: () -> Unit, perspectiveAccountId: String? = null, showDate: Boolean = false) {
    val (color, bg) = kindColors(tx.kind)
    val s = tx.first
    val subtitle = buildList {
        s.category_name?.takeIf { it.isNotBlank() }?.let(::add)
        when (tx.kind) {
            TxKind.EXPENSE -> s.destination_name?.takeIf { it != "(cash)" }?.let(::add)
            TxKind.INCOME -> s.source_name?.takeIf { it != "(cash)" }?.let(::add)
            TxKind.TRANSFER -> add("${s.source_name ?: "?"} → ${s.destination_name ?: "?"}")
            TxKind.OTHER -> Unit
        }
        if (tx.splits > 1) add("${tx.splits} divisões")
        if (showDate) add(Dates.short(s.date))
    }.joinToString(" · ")
    val outgoing = when {
        perspectiveAccountId != null -> s.source_id == perspectiveAccountId
        else -> tx.kind == TxKind.EXPENSE
    }
    val amountColor = when {
        tx.kind == TxKind.TRANSFER && perspectiveAccountId == null -> LocalFinance.current.transfer
        outgoing -> MaterialTheme.colorScheme.onSurface
        else -> LocalFinance.current.income
    }
    val signed = if (outgoing && (tx.kind != TxKind.TRANSFER || perspectiveAccountId != null)) tx.total.negate() else tx.total
    ListRow(
        title = tx.title.ifBlank { kindLabel(tx.kind) },
        subtitle = subtitle,
        leading = { IconBubble(kindIcon(tx.kind), color, bg) },
        trailing = {
            Column(horizontalAlignment = Alignment.End) {
                AmountText(signed, s.currency_symbol, color = amountColor, signed = !outgoing && tx.kind != TxKind.TRANSFER, decimals = s.currency_decimal_places)
                if (!s.tags.isNullOrEmpty()) {
                    Text(s.tags.joinToString(" ") { "#$it" }, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(120.dp))
                }
            }
        },
        onClick = onClick,
    )
}

/** "‹ Dezembro 2026 ›" */
@Composable
fun MonthSwitcher(month: YearMonth, onChange: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        IconButton(onClick = { onChange(month.minusMonths(1)) }) { TIcon(Ti.chevronLeft, contentDescription = "Mês anterior") }
        Text(
            Dates.month(month), style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.clip(MaterialTheme.shapes.small).clickable { onChange(YearMonth.now()) }.padding(horizontal = 12.dp, vertical = 6.dp),
        )
        IconButton(onClick = { onChange(month.plusMonths(1)) }, enabled = month < YearMonth.now().plusMonths(12)) {
            TIcon(Ti.chevronRight, contentDescription = "Mês seguinte")
        }
    }
}

@Composable
fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
        }
    }
}

data class Slice(val label: String, val value: Float, val color: Color)

/** Donut chart with a label in the middle. */
@Composable
fun DonutChart(slices: List<Slice>, modifier: Modifier = Modifier, size: Dp = 150.dp, thickness: Dp = 22.dp, center: @Composable () -> Unit = {}) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val stroke = thickness.toPx()
            val diameter = this.size.minDimension - stroke
            val topLeft = Offset((this.size.width - diameter) / 2, (this.size.height - diameter) / 2)
            val arcSize = Size(diameter, diameter)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = Stroke(stroke))
            val total = slices.sumOf { it.value.toDouble() }.toFloat()
            if (total <= 0f) return@Canvas
            val gap = if (slices.size > 1) 2.5f else 0f
            var start = -90f
            slices.forEach { slice ->
                val sweep = slice.value / total * 360f
                if (sweep > gap) drawArc(slice.color, start + gap / 2, sweep - gap, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
                start += sweep
            }
        }
        center()
    }
}

@Composable
fun LegendRow(color: Color, label: String, value: String, share: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 6.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (share != null) Text(share, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 10.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium.merge(AmountStyle), fontWeight = FontWeight.Medium)
    }
}
