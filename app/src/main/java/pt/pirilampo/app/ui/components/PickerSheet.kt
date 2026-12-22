package pt.pirilampo.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.text.Normalizer

data class PickOption(val id: String, val label: String, val subtitle: String? = null)

private fun String.fold(): String =
    Normalizer.normalize(lowercase().trim(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

/**
 * Bottom sheet to pick one or several items, with search. When [onCreate] is given and the typed text
 * matches nothing exactly, the first row offers to create it on the spot; the new item is selected
 * right away and the user never leaves the form.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickerSheet(
    title: String,
    options: List<PickOption>,
    selected: Set<String>,
    onDismiss: () -> Unit,
    multi: Boolean = false,
    noneLabel: String? = null,
    createLabel: (String) -> String = { "Criar «$it»" },
    onCreate: (suspend (String) -> PickOption)? = null,
    onPick: (PickOption?) -> Unit = {},
    onToggle: (PickOption) -> Unit = {},
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val focus = remember { FocusRequester() }

    val folded = query.fold()
    val filtered = if (folded.isEmpty()) options else options.filter { it.label.fold().contains(folded) }
    val exact = options.any { it.label.fold() == folded }
    val canCreate = onCreate != null && folded.isNotEmpty() && !exact

    // Closing while a new item is being created would lose it: wait for the server and close after.
    var closeWhenDone by remember { mutableStateOf(false) }
    fun close() { if (busy) closeWhenDone = true else onDismiss() }

    fun create() {
        val name = query.trim()
        if (name.isEmpty() || busy || onCreate == null) return
        busy = true
        error = null
        scope.launch {
            try {
                val created = onCreate(name)
                query = ""
                if (multi) { onToggle(created); if (closeWhenDone) onDismiss() } else { onPick(created); onDismiss() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.friendly()
                closeWhenDone = false
            } finally {
                busy = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = ::close, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).imePadding()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (multi) Button(onClick = ::close, enabled = !closeWhenDone) { Text("Concluído") }
            }
            Spacer(Modifier.size(12.dp))
            OutlinedTextField(
                value = query,
                onValueChange = { query = it; error = null },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                placeholder = { Text(if (onCreate != null) "Procurar ou criar…" else "Procurar…") },
                leadingIcon = { TIcon(Ti.search, size = 20.dp) },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = if (canCreate) ImeAction.Done else ImeAction.Search),
                keyboardActions = KeyboardActions(onDone = { create() }),
            )
            ErrorBanner(error)
            LazyColumn(Modifier.fillMaxWidth().heightIn(max = 460.dp).padding(top = 8.dp, bottom = 16.dp)) {
                if (canCreate) {
                    item(key = "__create") {
                        Row(
                            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(enabled = !busy) { create() }.padding(vertical = 12.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                else TIcon(Ti.plus, tint = MaterialTheme.colorScheme.onPrimaryContainer, size = 20.dp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(createLabel(query.trim()), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                if (noneLabel != null && !multi && folded.isEmpty()) {
                    item(key = "__none") {
                        OptionRow(PickOption("", noneLabel), selected = selected.isEmpty(), muted = true) { onPick(null); onDismiss() }
                    }
                }
                items(filtered, key = { it.id }) { option ->
                    OptionRow(option, selected = option.id in selected) {
                        if (multi) onToggle(option) else { onPick(option); onDismiss() }
                    }
                }
                if (filtered.isEmpty() && !canCreate) {
                    item { Text("Nada encontrado.", color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 16.dp)) }
                }
            }
        }
    }
    LaunchedEffect(Unit) { if (onCreate != null || options.size > 8) runCatching { focus.requestFocus() } }
}

@Composable
private fun OptionRow(option: PickOption, selected: Boolean, muted: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick).padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(option.label, color = if (muted) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
            option.subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        if (selected) TIcon(Ti.check, tint = MaterialTheme.colorScheme.primary, size = 20.dp)
    }
}
