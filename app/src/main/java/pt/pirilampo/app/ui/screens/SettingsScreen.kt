package pt.pirilampo.app.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.navigation.NavController
import pt.pirilampo.app.BuildConfig
import pt.pirilampo.app.R
import pt.pirilampo.app.data.AppLock
import pt.pirilampo.app.data.Lookups
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.data.ThemeMode
import pt.pirilampo.app.ui.Routes
import pt.pirilampo.app.ui.components.AppTopBar
import pt.pirilampo.app.ui.components.ChipRow
import pt.pirilampo.app.ui.components.ConfirmDialog
import pt.pirilampo.app.ui.components.IconBubble
import pt.pirilampo.app.ui.components.ListRow
import pt.pirilampo.app.ui.components.SectionCard
import pt.pirilampo.app.ui.components.SectionHeader
import pt.pirilampo.app.ui.components.TIcon
import pt.pirilampo.app.ui.components.Ti
import pt.pirilampo.app.util.AppLog

@Composable
fun SettingsScreen(nav: NavController) {
    val context = LocalContext.current
    val theme by Session.theme.collectAsState()
    val hide by Session.hideAmounts.collectAsState()
    var logging by remember { mutableStateOf(Session.loggingEnabled) }
    var logVersion by remember { mutableIntStateOf(0) }
    val logSize = remember(logVersion, logging) { AppLog.sizeBytes() }
    var confirmLogout by remember { mutableStateOf(false) }
    val lock by AppLock.settings.collectAsState()
    val biometricAvailable = remember { Biometric.available(context) }

    Scaffold(topBar = { AppTopBar("Definições", onBack = { nav.popBackStack() }) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                SectionCard {
                    SectionHeader("Aspeto")
                    ChipRow(listOf(ThemeMode.SYSTEM to "Sistema", ThemeMode.LIGHT to "Claro", ThemeMode.DARK to "Escuro"), theme, Session::setTheme)
                    Spacer(Modifier.padding(4.dp))
                    SwitchRow(Ti.eyeOff, "Modo de privacidade", "Mostra «•••» em vez dos montantes. Também no olho do painel e no ecrã de bloqueio.", hide) { Session.toggleHideAmounts() }
                }
            }
            item {
                SectionCard {
                    SectionHeader("Segurança")
                    SwitchRow(Ti.lock, "Bloquear com código", "Pede um código de 6 algarismos para abrir a app.", lock.enabled) { on ->
                        nav.navigate(if (on) "pin/set" else "pin/disable")
                    }
                    if (lock.enabled) {
                        SwitchRow(
                            R.drawable.ti_fingerprint, "Desbloquear com impressão digital",
                            if (biometricAvailable) "O código continua a funcionar se a impressão digital falhar."
                            else "Este telemóvel não tem impressão digital configurada.",
                            lock.biometric && biometricAvailable,
                            enabled = biometricAvailable,
                        ) { on -> if (on) enableBiometric(context) {} else AppLock.setBiometric(false) }
                        Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
                            Text("Bloquear depois de sair da app", style = MaterialTheme.typography.bodyLarge)
                            Spacer(Modifier.padding(3.dp))
                            ChipRow(AppLock.TIMEOUTS.map { it.first to it.second.replace("Imediatamente", "Logo").replace(" minutos", " min").replace(" minuto", " min") }, lock.timeoutMs, AppLock::setTimeout)
                        }
                        ListRow("Alterar código", leading = { TIcon(Ti.key, size = 20.dp) }, onClick = { nav.navigate("pin/change") })
                    }
                }
            }
            item {
                SectionCard {
                    SectionHeader("Registo de diagnóstico")
                    SwitchRow(Ti.bug, "Guardar registo de diagnóstico", "Guarda no telemóvel o que a app vai fazendo, para ajudar a perceber problemas. Ocupa no máximo 2 MB e só sai do telemóvel se o partilhares. Não guarda o token, palavras-passe, nomes de contas, categorias ou etiquetas, valores, email nem o endereço do servidor.", logging) {
                        logging = it; Session.loggingEnabled = it
                    }
                    val hasLog = logSize > 0
                    ListRow("Ver registo", subtitle = if (hasLog) sizeLabel(logSize) else "Ainda não há nada guardado", leading = { TIcon(Ti.text, size = 20.dp) }, onClick = if (hasLog) ({ nav.navigate(Routes.LOG) }) else null)
                    ListRow("Partilhar", leading = { TIcon(Ti.share, size = 20.dp) }, onClick = if (hasLog) ({
                        AppLog.exportFile()?.let { file ->
                            val uri = FileProvider.getUriForFile(context, context.packageName + ".logs", file)
                            val send = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                putExtra(Intent.EXTRA_SUBJECT, "Registo Pirilampo")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(send, "Partilhar registo"))
                        }
                    }) else null)
                    ListRow("Guardar no telemóvel", subtitle = "Em Transferências/Pirilampo", leading = { TIcon(Ti.download, size = 20.dp) }, onClick = if (hasLog) ({
                        val saved = AppLog.saveToDownloads(context)
                        Toast.makeText(context, if (saved != null) "Guardado em Transferências/Pirilampo/$saved" else "Não foi possível guardar o registo", Toast.LENGTH_LONG).show()
                    }) else null)
                    ListRow("Limpar", leading = { TIcon(Ti.trash, size = 20.dp) }, onClick = if (hasLog) ({ AppLog.clear(); logVersion++ }) else null)
                }
            }
            item {
                SectionCard {
                    SectionHeader("Ligação")
                    ListRow(
                        Session.serverUrl ?: "—", subtitle = "Firefly III ${Session.serverVersion ?: ""} · Proxy: ${Session.proxy.summary()}",
                        leading = { TIcon(Ti.server, size = 20.dp) },
                        trailing = { TIcon(Ti.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 18.dp) },
                        onClick = { nav.navigate("connection") },
                    )
                    ListRow(Session.email ?: "—", subtitle = "Utilizador", leading = { TIcon(Ti.user, size = 20.dp) })
                    ListRow("Terminar sessão", subtitle = "Apaga o token deste telemóvel", leading = { TIcon(Ti.logout, tint = MaterialTheme.colorScheme.error, size = 20.dp) }, onClick = { confirmLogout = true })
                }
            }
            item {
                SectionCard {
                    SectionHeader("Sobre")
                    ListRow("Pirilampo ${BuildConfig.VERSION_NAME}", subtitle = "Cliente Android para o Firefly III", leading = { IconBubble(Ti.sparkles, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer, 36.dp) })
                    Text(
                        "Ícones: Tabler Icons (licença MIT). Firefly III é um projeto independente; esta app não é oficial.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(4.dp),
                    )
                }
            }
        }
    }
    if (confirmLogout) {
        ConfirmDialog("Terminar sessão?", "Vais precisar de colar o token outra vez para voltar a entrar.", confirm = "Terminar", onConfirm = {
            Lookups.clear(); Session.signOut()
        }, onDismiss = { confirmLogout = false })
    }
}

private fun sizeLabel(bytes: Long) = if (bytes < 1024 * 1024) "${(bytes + 1023) / 1024} KB" else String.format("%.1f MB", bytes / 1048576.0)

@Composable
private fun SwitchRow(icon: Int, title: String, subtitle: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    // The whole row toggles, not just the switch.
    Row(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TIcon(icon, size = 20.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
fun LogScreen(nav: NavController) {
    val text = remember { AppLog.readAll().lines().takeLast(800).joinToString("\n") }
    Scaffold(topBar = { AppTopBar("Registo", onBack = { nav.popBackStack() }) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        SelectionContainer(Modifier.padding(padding).fillMaxSize()) {
            Text(
                text.ifBlank { "Vazio." },
                fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 15.sp,
                modifier = Modifier.verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState()).padding(12.dp),
            )
        }
    }
}
