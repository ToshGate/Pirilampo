package pt.pirilampo.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import pt.pirilampo.app.data.ProxyAuth
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.ui.components.AppTopBar
import pt.pirilampo.app.ui.components.ChipRow
import pt.pirilampo.app.ui.components.ErrorBanner
import pt.pirilampo.app.ui.components.SectionCard
import pt.pirilampo.app.ui.components.SectionHeader
import pt.pirilampo.app.ui.components.TIcon
import pt.pirilampo.app.ui.components.Ti
import pt.pirilampo.app.ui.popAfterSave

/** Edits the proxy credentials: off, a Cloudflare Access service token, or custom headers. */
@Composable
fun ProxyAuthEditor(value: ProxyAuth, onChange: (ProxyAuth) -> Unit) {
    var showSecret by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChipRow(
            listOf(ProxyAuth.NONE to "Nenhuma", ProxyAuth.CLOUDFLARE to "Cloudflare", ProxyAuth.HEADERS to "Cabeçalhos"),
            value.mode, { onChange(value.copy(mode = it)) },
        )
        when (value.mode) {
            ProxyAuth.CLOUDFLARE -> {
                Text(
                    "Usa um service token: em Zero Trust → Access controls → Service credentials → Service Tokens. " +
                        "A política da aplicação tem de ter a ação Service Auth com este token.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value.cfClientId, { onChange(value.copy(cfClientId = it.trim())) }, Modifier.fillMaxWidth(),
                    label = { Text("Client ID") }, placeholder = { Text("…….access") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                )
                OutlinedTextField(
                    value.cfClientSecret, { onChange(value.copy(cfClientSecret = it.trim())) }, Modifier.fillMaxWidth(),
                    label = { Text("Client Secret") }, singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = { IconButton(onClick = { showSecret = !showSecret }) { TIcon(if (showSecret) Ti.eyeOff else Ti.eye, size = 20.dp, contentDescription = "Mostrar segredo") } },
                )
            }
            ProxyAuth.HEADERS -> {
                Text(
                    "Cabeçalhos enviados em todos os pedidos, por exemplo os que o teu Authelia, Authentik ou nginx exigem. " +
                        "O token do Firefly III continua no cabeçalho Authorization.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val rows = value.headers.ifEmpty { listOf(ProxyAuth.Header()) }
                rows.forEachIndexed { i, h ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            h.name, { n -> onChange(value.copy(headers = rows.toMutableList().also { it[i] = h.copy(name = n.trim()) })) },
                            Modifier.weight(1f), label = { Text("Nome") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        )
                        Spacer(Modifier.width(6.dp))
                        OutlinedTextField(
                            h.value, { v -> onChange(value.copy(headers = rows.toMutableList().also { it[i] = h.copy(value = v) })) },
                            Modifier.weight(1f), label = { Text("Valor") }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        )
                        IconButton(onClick = { onChange(value.copy(headers = rows.filterIndexed { j, _ -> j != i })) }) {
                            TIcon(Ti.trash, size = 20.dp, contentDescription = "Remover cabeçalho")
                        }
                    }
                }
                if (rows.size < 5) {
                    TextButton(onClick = { onChange(value.copy(headers = rows + ProxyAuth.Header())) }) {
                        TIcon(Ti.plus, size = 18.dp); Spacer(Modifier.width(6.dp)); Text("Acrescentar cabeçalho")
                    }
                }
            }
            else -> Text(
                "Só precisas disto se o Firefly III estiver atrás de um proxy que pede autenticação, como a Cloudflare Access.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Settings → Ligação ao servidor: change the address and the proxy credentials without signing out. */
@Composable
fun ConnectionScreen(nav: NavController) {
    var url by remember { mutableStateOf(Session.serverUrl ?: "") }
    var proxy by remember { mutableStateOf(Session.proxy) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun save() {
        val normalized = Session.normalizeUrl(url) ?: run { error = "Endereço inválido."; return }
        proxy.problem()?.let { error = it; return }
        busy = true; error = null
        scope.launch {
            val problem = Session.changeConnection(normalized, proxy)
            busy = false
            if (problem == null) nav.popAfterSave() else error = problem
        }
    }

    Scaffold(topBar = { AppTopBar("Ligação ao servidor", onBack = { nav.popBackStack() }) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            Modifier.padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionCard {
                SectionHeader("Endereço")
                OutlinedTextField(
                    url, { url = it; error = null }, Modifier.fillMaxWidth(),
                    label = { Text("Endereço do Firefly III") }, placeholder = { Text("https://ff.exemplo.pt") },
                    leadingIcon = { TIcon(Ti.server, size = 20.dp) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                Text(
                    "Fora de casa usa o endereço público. O token do Firefly III mantém-se.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp),
                )
            }
            SectionCard {
                SectionHeader("Autenticação do proxy")
                ProxyAuthEditor(proxy) { proxy = it; error = null }
            }
            ErrorBanner(error)
            Button(onClick = ::save, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text("Testar e guardar")
            }
            Text(
                "A app só guarda depois de o Firefly III responder com estes dados.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
