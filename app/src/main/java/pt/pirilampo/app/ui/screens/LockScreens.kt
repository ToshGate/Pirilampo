package pt.pirilampo.app.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.navigation.NavController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import pt.pirilampo.app.R
import pt.pirilampo.app.data.AppLock
import pt.pirilampo.app.data.Lookups
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.ui.components.AppTopBar
import pt.pirilampo.app.ui.components.ConfirmDialog
import pt.pirilampo.app.ui.components.TIcon
import pt.pirilampo.app.ui.components.Ti
import pt.pirilampo.app.ui.theme.Brand

// ---------------- fingerprint ----------------

object Biometric {
    /** True when the phone has a strong biometric (fingerprint) enrolled. */
    fun available(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    /** How many times the prompt was opened (for tests: it must never open on its own). */
    @Volatile var promptsShown = 0
        private set

    fun prompt(activity: FragmentActivity, subtitle: String, onSuccess: () -> Unit, onFail: (String?) -> Unit = {}) {
        promptsShown++
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onSuccess()
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                // Cancelled or "Usar código" are not errors worth showing.
                val quiet = errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON || errorCode == BiometricPrompt.ERROR_USER_CANCELED || errorCode == BiometricPrompt.ERROR_CANCELED
                onFail(if (quiet) null else errString.toString())
            }
        })
        prompt.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle("Pirilampo")
                .setSubtitle(subtitle)
                .setNegativeButtonText("Usar código")
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .build(),
        )
    }
}

private fun Context.fragmentActivity(): FragmentActivity? {
    var c: Context? = this
    while (c is android.content.ContextWrapper) {
        if (c is FragmentActivity) return c
        c = c.baseContext
    }
    return null
}

// ---------------- code pad ----------------

/** Six dots and a number pad. [onComplete] gets the code when the sixth digit is typed. */
@Composable
fun PinPad(
    title: String,
    message: String?,
    isError: Boolean,
    enabled: Boolean,
    onComplete: (String) -> Unit,
    shakeKey: Int = 0,
    onBiometric: (() -> Unit)? = null,
    resetKey: Any? = null,
) {
    var pin by remember(resetKey, shakeKey) { mutableStateOf("") }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(shakeKey) {
        if (shakeKey == 0) return@LaunchedEffect
        for (x in listOf(18f, -14f, 10f, -6f, 0f)) shake.animateTo(x, tween(55))
    }
    fun press(d: Char) {
        if (!enabled || pin.length >= AppLock.PIN_LENGTH) return
        pin += d
        if (pin.length == AppLock.PIN_LENGTH) onComplete(pin)
    }

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier.offset { IntOffset(shake.value.dp.roundToPx(), 0) }.semantics { contentDescription = "${pin.length} de ${AppLock.PIN_LENGTH} algarismos" },
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            repeat(AppLock.PIN_LENGTH) { i ->
                val filled = i < pin.length
                Box(
                    Modifier.size(16.dp).clip(CircleShape)
                        .background(if (filled) (if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) else MaterialTheme.colorScheme.surfaceContainer)
                        .border(1.5.dp, if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline, CircleShape),
                )
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            message ?: " ", style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 24.dp).height(44.dp),
        )
        Spacer(Modifier.height(8.dp))
        val rows = listOf("123", "456", "789")
        rows.forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) { row.forEach { d -> Key(d.toString(), enabled) { press(d) } } }
            Spacer(Modifier.height(14.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onBiometric != null) {
                IconKey(R.drawable.ti_fingerprint, "Usar impressão digital", enabled, onBiometric)
            } else Spacer(Modifier.size(76.dp))
            Key("0", enabled) { press('0') }
            IconKey(R.drawable.ti_backspace, "Apagar", enabled && pin.isNotEmpty()) { pin = pin.dropLast(1) }
        }
    }
}

@Composable
private fun Key(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(76.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, fontSize = 28.sp, fontWeight = FontWeight.Medium, color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun IconKey(icon: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(76.dp).clip(CircleShape).clickable(enabled = enabled, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        TIcon(icon, tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, size = 30.dp)
    }
}

/**
 * PBKDF2 takes a moment, so [work] runs off the main thread; [then] runs on the main thread,
 * where navigation and UI state must be changed.
 */
private suspend fun <T> offMain(work: () -> T, then: (T) -> Unit) {
    val result = withContext(Dispatchers.Default) { work() }
    withContext(Dispatchers.Main.immediate) { then(result) }
}

private fun waitLabel(ms: Long): String {
    val s = (ms + 999) / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

private fun wrongMessage(result: AppLock.Check.Wrong) = when {
    result.waitMs > 0 -> "Código errado. Espera ${waitLabel(result.waitMs)} para tentar de novo."
    result.attemptsLeft == 1 -> "Código errado. Resta 1 tentativa antes de teres de esperar."
    else -> "Código errado. Restam ${result.attemptsLeft} tentativas."
}

// ---------------- lock screen ----------------

/** Covers the whole app until the right code or fingerprint is given. */
@Composable
fun LockScreen() {
    val context = LocalContext.current
    val activity = remember { context.fragmentActivity() }
    val settings by AppLock.settings.collectAsState()
    val scope = rememberCoroutineScope()
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var checking by remember { mutableStateOf(false) }
    var shake by remember { mutableStateOf(0) }
    var waitMs by remember { mutableLongStateOf(AppLock.waitRemainingMs()) }
    var forgot by remember { mutableStateOf(false) }
    val canBiometric = settings.biometric && activity != null && remember { Biometric.available(context) }
    val hide by Session.hideAmounts.collectAsState()

    fun biometric() {
        activity ?: return
        Biometric.prompt(activity, "Toca no sensor para abrir a app", onSuccess = { AppLock.unlock("impressão digital") }) { error ->
            if (error != null) { message = error; isError = true }
        }
    }

    BackHandler { activity?.moveTaskToBack(true) }
    // The fingerprint is never asked for on its own: the code screen comes first and the
    // fingerprint key on the pad opens the prompt when the user wants it.
    // Countdown while attempts are blocked.
    LaunchedEffect(waitMs > 0) {
        while (waitMs > 0) {
            message = "Demasiadas tentativas. Tenta de novo daqui a ${waitLabel(waitMs)}."
            isError = true
            delay(1000)
            waitMs = AppLock.waitRemainingMs()
        }
        if (message?.startsWith("Demasiadas") == true) { message = null; isError = false }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(72.dp).clip(CircleShape).background(Brand), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.ic_launcher_foreground), null, Modifier.size(108.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("Pirilampo", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            PinPad(
                title = "Introduz o código",
                message = message,
                isError = isError,
                enabled = !checking && waitMs == 0L,
                shakeKey = shake,
                onBiometric = if (canBiometric) ::biometric else null,
                onComplete = { pin ->
                    checking = true
                    scope.launch {
                        offMain({ AppLock.check(pin) }) { result ->
                            checking = false
                            when (result) {
                                AppLock.Check.Ok -> AppLock.unlock("código")
                                is AppLock.Check.Wrong -> {
                                    message = wrongMessage(result); isError = true; shake++
                                    waitMs = result.waitMs
                                }
                                is AppLock.Check.Wait -> { waitMs = result.waitMs; shake++ }
                            }
                        }
                    }
                },
            )
            Spacer(Modifier.weight(1f))
            // Privacy: open the app with the amounts already hidden (same setting as the eye on the dashboard).
            FilterChip(
                selected = hide,
                onClick = Session::toggleHideAmounts,
                label = { Text("Modo de privacidade") },
                leadingIcon = { TIcon(if (hide) Ti.eyeOff else Ti.eye, size = 18.dp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            )
            TextButton(onClick = { forgot = true }) { Text("Esqueci-me do código") }
            Spacer(Modifier.height(12.dp))
        }
    }
    if (forgot) {
        ConfirmDialog(
            "Esqueceste-te do código?",
            "Para tua segurança, a sessão termina neste telemóvel. Entras outra vez com o endereço e o token do Firefly III e escolhes um código novo. Os teus dados no Firefly III não são afetados.",
            confirm = "Terminar sessão",
            onConfirm = { Lookups.clear(); Session.signOut() },
            onDismiss = { forgot = false },
        )
    }
}

// ---------------- set, change or turn off the code ----------------

/** mode: "set" (turn on), "change" or "disable". */
@Composable
fun PinSetupScreen(nav: NavController, mode: String) {
    val context = LocalContext.current
    val activity = remember { context.fragmentActivity() }
    val scope = rememberCoroutineScope()
    // Steps: "current" (confirm the existing code), "new", "confirm".
    var step by rememberSaveable { mutableStateOf(if (mode == "set") "new" else "current") }
    var first by rememberSaveable { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    var shake by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var offerBiometric by remember { mutableStateOf(false) }
    var waitMs by remember { mutableLongStateOf(if (mode == "set") 0L else AppLock.waitRemainingMs()) }

    LaunchedEffect(waitMs > 0) {
        while (waitMs > 0) {
            message = "Demasiadas tentativas. Tenta de novo daqui a ${waitLabel(waitMs)}."; isError = true
            delay(1000); waitMs = AppLock.waitRemainingMs()
        }
    }

    fun finish() { nav.popBackStack() }

    val title = when (mode) { "set" -> "Bloquear com código"; "change" -> "Alterar código"; else -> "Desativar bloqueio" }
    Scaffold(topBar = { AppTopBar(title, onBack = ::finish) }, containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.padding(padding).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            PinPad(
                title = when (step) {
                    "current" -> "Introduz o código atual"
                    "new" -> if (mode == "change") "Escolhe o código novo" else "Escolhe um código de 6 algarismos"
                    else -> "Confirma o código"
                },
                message = message ?: if (step == "new") "Vais usá-lo sempre que abrires a app." else null,
                isError = isError,
                enabled = !busy && waitMs == 0L,
                shakeKey = shake,
                resetKey = step,
                onComplete = { pin ->
                    when (step) {
                        "current" -> {
                            busy = true
                            scope.launch {
                                offMain({ AppLock.check(pin) }) { result ->
                                    busy = false
                                    when (result) {
                                        AppLock.Check.Ok -> if (mode == "disable") { AppLock.disable(); finish() } else { step = "new"; message = null; isError = false }
                                        is AppLock.Check.Wrong -> { message = wrongMessage(result); isError = true; shake++; waitMs = result.waitMs }
                                        is AppLock.Check.Wait -> { waitMs = result.waitMs; shake++ }
                                    }
                                }
                            }
                        }
                        "new" -> {
                            if (pin.all { it == pin[0] } || "0123456789".contains(pin) || "9876543210".contains(pin)) {
                                message = "Esse código é fácil de adivinhar. Escolhe outro."; isError = true; shake++
                            } else { first = pin; step = "confirm"; message = null; isError = false }
                        }
                        else -> {
                            if (pin != first) {
                                first = ""; step = "new"; message = "Os códigos não coincidem. Escolhe de novo."; isError = true; shake++
                            } else {
                                busy = true
                                scope.launch {
                                    offMain({ AppLock.setPin(pin) }) {
                                        busy = false
                                        if (mode == "set" && activity != null && Biometric.available(context)) offerBiometric = true else finish()
                                    }
                                }
                            }
                        }
                    }
                },
            )
        }
    }
    if (offerBiometric) {
        AlertDialog(
            onDismissRequest = { offerBiometric = false; finish() },
            icon = { TIcon(R.drawable.ti_fingerprint, size = 32.dp) },
            title = { Text("Usar também a impressão digital?") },
            text = { Text("Abres a app só com o dedo. O código continua a funcionar se a impressão digital falhar.") },
            confirmButton = {
                TextButton(onClick = {
                    offerBiometric = false
                    Biometric.prompt(activity!!, "Confirma a tua impressão digital", onSuccess = { AppLock.setBiometric(true); finish() }) { finish() }
                }) { Text("Usar") }
            },
            dismissButton = { TextButton(onClick = { offerBiometric = false; finish() }) { Text("Agora não") } },
        )
    }
}

/** Turns fingerprint unlocking on after confirming a fingerprint now. */
fun enableBiometric(context: Context, onDone: (Boolean) -> Unit) {
    val activity = context.fragmentActivity() ?: return onDone(false)
    Biometric.prompt(activity, "Confirma a tua impressão digital", onSuccess = { AppLock.setBiometric(true); onDone(true) }) { onDone(false) }
}
