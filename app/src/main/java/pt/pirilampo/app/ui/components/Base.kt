package pt.pirilampo.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import pt.pirilampo.app.R

/** Tabler icon (MIT) converted to a vector drawable. */
@Composable
fun TIcon(@DrawableRes res: Int, modifier: Modifier = Modifier, tint: Color = LocalContentColor.current, size: Dp = 22.dp, contentDescription: String? = null) {
    Icon(painterResource(res), contentDescription, modifier.size(size), tint = tint)
}

object Ti {
    val dashboard = R.drawable.ti_layout_dashboard
    val transactions = R.drawable.ti_arrows_exchange
    val wallet = R.drawable.ti_wallet
    val bank = R.drawable.ti_building_bank
    val card = R.drawable.ti_credit_card
    val piggy = R.drawable.ti_pig_money
    val pie = R.drawable.ti_chart_pie
    val donut = R.drawable.ti_chart_donut
    val category = R.drawable.ti_category
    val tag = R.drawable.ti_tag
    val tags = R.drawable.ti_tags
    val subscription = R.drawable.ti_calendar_repeat
    val receipt = R.drawable.ti_receipt
    val plus = R.drawable.ti_plus
    val minus = R.drawable.ti_minus
    val close = R.drawable.ti_x
    val check = R.drawable.ti_check
    val search = R.drawable.ti_search
    val filter = R.drawable.ti_filter
    val settings = R.drawable.ti_settings
    val logout = R.drawable.ti_logout
    val refresh = R.drawable.ti_refresh
    val trash = R.drawable.ti_trash
    val edit = R.drawable.ti_pencil
    val chevronRight = R.drawable.ti_chevron_right
    val chevronLeft = R.drawable.ti_chevron_left
    val chevronDown = R.drawable.ti_chevron_down
    val expense = R.drawable.ti_arrow_up_right
    val income = R.drawable.ti_arrow_down_left
    val transfer = R.drawable.ti_arrows_right_left
    val arrowRight = R.drawable.ti_arrow_right
    val calendar = R.drawable.ti_calendar
    val notes = R.drawable.ti_notes
    val more = R.drawable.ti_dots_vertical
    val eye = R.drawable.ti_eye
    val eyeOff = R.drawable.ti_eye_off
    val cash = R.drawable.ti_cash
    val coins = R.drawable.ti_coins
    val budget = R.drawable.ti_target_arrow
    val moon = R.drawable.ti_moon
    val sun = R.drawable.ti_sun
    val phone = R.drawable.ti_device_mobile
    val bug = R.drawable.ti_bug
    val share = R.drawable.ti_share
    val download = R.drawable.ti_download
    val server = R.drawable.ti_server
    val key = R.drawable.ti_key
    val alert = R.drawable.ti_alert_circle
    val info = R.drawable.ti_info_circle
    val ok = R.drawable.ti_circle_check
    val clock = R.drawable.ti_clock
    val user = R.drawable.ti_user
    val trendUp = R.drawable.ti_trending_up
    val trendDown = R.drawable.ti_trending_down
    val banknote = R.drawable.ti_cash_banknote
    val repeat = R.drawable.ti_repeat
    val history = R.drawable.ti_history
    val sparkles = R.drawable.ti_sparkles
    val grid = R.drawable.ti_layout_grid
    val report = R.drawable.ti_report_money
    val circlePlus = R.drawable.ti_circle_plus
    val store = R.drawable.ti_building_store
    val list = R.drawable.ti_list_details
    val copy = R.drawable.ti_copy
    val world = R.drawable.ti_world
    val lock = R.drawable.ti_lock
    val text = R.drawable.ti_file_text
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            if (onBack != null) IconButton(onClick = onBack) { TIcon(Ti.chevronLeft, contentDescription = "Voltar") }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

/** White rounded block that groups related rows. */
@Composable
fun SectionCard(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(16.dp), content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer, tonalElevation = 0.dp) {
        Column(Modifier.padding(padding), content = content)
    }
}

@Composable
fun SectionHeader(title: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(
                action, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAction).padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

/** Round colored badge with an icon, used at the start of rows. */
@Composable
fun IconBubble(@DrawableRes icon: Int, tint: Color, background: Color, size: Dp = 40.dp) {
    Box(Modifier.size(size).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        TIcon(icon, tint = tint, size = size * 0.5f)
    }
}

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 4.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leading != null) { leading(); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (trailing != null) { Spacer(Modifier.width(8.dp)); trailing() }
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(strokeWidth = 3.dp) }
}

@Composable
fun EmptyState(@DrawableRes icon: Int, title: String, message: String? = null, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Column(modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IconBubble(icon, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer, 64.dp)
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (message != null) {
            Spacer(Modifier.height(6.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
        if (action != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onAction) { Text(action) }
        }
    }
}

@Composable
fun ErrorState(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        IconBubble(Ti.alert, MaterialTheme.colorScheme.error, MaterialTheme.colorScheme.error.copy(alpha = 0.12f), 56.dp)
        Spacer(Modifier.height(12.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onRetry) { TIcon(Ti.refresh, size = 18.dp); Spacer(Modifier.width(8.dp)); Text("Tentar de novo") }
    }
}

/** Small inline error banner (forms, dialogs). */
@Composable
fun ErrorBanner(message: String?) {
    AnimatedVisibility(visible = message != null) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.10f)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TIcon(Ti.alert, tint = MaterialTheme.colorScheme.error, size = 20.dp)
            Spacer(Modifier.width(10.dp))
            Text(message ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
fun ProgressBar(fraction: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 8.dp) {
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(height).clip(CircleShape).background(color))
    }
}

@Composable
fun ConfirmDialog(title: String, message: String, confirm: String = "Apagar", onConfirm: () -> Unit, onDismiss: () -> Unit, destructive: Boolean = true, dismissLabel: String = "Cancelar") {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) {
                Text(confirm, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } },
    )
}

/** Dialog with one or two text fields, e.g. to name a category or set a budget amount. */
@Composable
fun InputDialog(
    title: String,
    label: String,
    initial: String = "",
    confirm: String = "Guardar",
    numeric: Boolean = false,
    secondLabel: String? = null,
    secondInitial: String = "",
    secondNumeric: Boolean = false,
    error: String? = null,
    busy: Boolean = false,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var field by remember { mutableStateOf(amountField(initial)) }
    var secondField by remember { mutableStateOf(amountField(secondInitial)) }
    val value = field.text
    val second = secondField.text
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    field, { field = if (numeric) autoCommaField(it) else it }, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    placeholder = if (numeric) ({ Text("0,00") }) else null,
                    keyboardOptions = if (numeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
                )
                if (secondLabel != null) {
                    OutlinedTextField(
                        secondField, { secondField = if (secondNumeric) autoCommaField(it) else it }, label = { Text(secondLabel) }, modifier = Modifier.fillMaxWidth(),
                        placeholder = if (secondNumeric) ({ Text("0,00") }) else null,
                        keyboardOptions = if (secondNumeric) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
                    )
                }
                ErrorBanner(error)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.trim(), second.trim()) }, enabled = value.isNotBlank() && !busy) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text(confirm)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy) { Text("Cancelar") } },
    )
}
