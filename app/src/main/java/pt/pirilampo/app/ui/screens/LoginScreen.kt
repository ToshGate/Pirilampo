package pt.pirilampo.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import pt.pirilampo.app.R
import pt.pirilampo.app.data.FireflyApi
import pt.pirilampo.app.data.Lookups
import pt.pirilampo.app.data.ProxyAuth
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.ui.components.ErrorBanner
import pt.pirilampo.app.ui.components.SectionCard
import pt.pirilampo.app.ui.components.TIcon
import pt.pirilampo.app.ui.components.Ti
import pt.pirilampo.app.ui.components.friendly
import pt.pirilampo.app.ui.theme.Brand
import pt.pirilampo.app.ui.theme.BrandDark
import pt.pirilampo.app.util.AppLog
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image

@Composable
fun LoginScreen() {
    var url by remember { mutableStateOf(Session.serverUrl ?: "") }
    var token by remember { mutableStateOf("") }
    var showToken by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var help by remember { mutableStateOf(false) }
    var proxy by remember { mutableStateOf(Session.proxy) }
    var showProxy by remember { mutableStateOf(proxy.mode != ProxyAuth.NONE) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current

    fun connect() {
        val normalized = Session.normalizeUrl(url)
        if (normalized == null) { error = "Escreve o endereço do Firefly III, por exemplo http://192.168.1.x:8080."; return }
        val cleanToken = token.trim().removePrefix("Bearer ").trim()
        if (cleanToken.length < 20) { error = "Cola o Personal Access Token completo. É um texto muito comprido."; return }
        proxy.problem()?.let { error = it; return }
        busy = true; error = null
        scope.launch {
            try {
                val api = FireflyApi(normalized, cleanToken, proxy)
                val about = api.about()
                val user = api.user()
                Lookups.clear()
                Session.signIn(normalized, cleanToken, user.email, about.version, proxy)
            } catch (e: Exception) {
                AppLog.w("Login", "Ligação falhou: ${e.javaClass.simpleName}${(e as? pt.pirilampo.app.data.ApiException)?.let { " ${it.code}" } ?: ""}")
                error = e.friendly()
            } finally {
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState()).safeDrawingPadding().imePadding()) {
        Box(
            Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Brand, BrandDark))).padding(28.dp),
        ) {
            Column {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(84.dp))
                Text("Pirilampo", style = MaterialTheme.typography.headlineLarge, color = androidx.compose.ui.graphics.Color.White)
                Spacer(Modifier.height(4.dp))
                Text("As tuas finanças do Firefly III, no bolso.", style = MaterialTheme.typography.bodyLarge, color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f))
            }
        }
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionCard {
                Text("Ligar ao Firefly III", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    url, { url = it; error = null }, Modifier.fillMaxWidth(),
                    label = { Text("Endereço") }, placeholder = { Text("http://192.168.1.x:8080") },
                    leadingIcon = { TIcon(Ti.server, size = 20.dp) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    token, { token = it; error = null }, Modifier.fillMaxWidth(),
                    label = { Text("Personal Access Token") },
                    leadingIcon = { TIcon(Ti.key, size = 20.dp) },
                    trailingIcon = {
                        Row {
                            if (token.isEmpty()) TextButton(onClick = { clipboard.getText()?.text?.let { token = it.trim() } }) { Text("Colar") }
                            else IconButton(onClick = { showToken = !showToken }) { TIcon(if (showToken) Ti.eyeOff else Ti.eye, size = 20.dp) }
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (showToken) VisualTransformation.None else PasswordVisualTransformation(),
                )
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = { showProxy = !showProxy }) {
                    TIcon(Ti.lock, size = 18.dp); Spacer(Modifier.width(6.dp))
                    Text(if (showProxy) "Autenticação do proxy" else "Autenticação do proxy (opcional)")
                }
                if (showProxy) ProxyAuthEditor(proxy) { proxy = it; error = null }
                ErrorBanner(error)
                Spacer(Modifier.height(8.dp))
                Button(onClick = ::connect, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    else Text("Ligar")
                }
            }
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TIcon(Ti.info, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Text("Onde encontro o token?", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    TextButton(onClick = { help = !help }) { Text(if (help) "Esconder" else "Ver") }
                }
                if (help) {
                    Text(
                        "1. Abre o Firefly III no browser e inicia sessão.\n" +
                            "2. Toca no ícone de pessoa, no canto superior direito, e escolhe «Remote access and tokens». " +
                            "Em versões antigas está em Opções → Perfil → OAuth.\n" +
                            "3. Em «Personal Access Tokens», cria um token novo e copia-o todo.\n\n" +
                            "O token fica guardado só neste telemóvel.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
