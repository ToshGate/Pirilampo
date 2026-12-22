package pt.pirilampo.app.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import pt.pirilampo.app.util.AppLog

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Server address, token and app preferences. The token never goes to the log. */
object Session {
    private lateinit var prefs: SharedPreferences

    private val _api = MutableStateFlow<FireflyApi?>(null)
    /** Null while signed out. */
    val api: StateFlow<FireflyApi?> = _api

    private val _theme = MutableStateFlow(ThemeMode.SYSTEM)
    val theme: StateFlow<ThemeMode> = _theme

    private val _hideAmounts = MutableStateFlow(false)
    /** Privacy: shows "•••" instead of balances on the dashboard and lists. */
    val hideAmounts: StateFlow<Boolean> = _hideAmounts

    /** Bumped after every change on the server, so open screens reload. */
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes

    fun init(context: Context) {
        prefs = context.getSharedPreferences("pirilampo", Context.MODE_PRIVATE)
        _theme.value = runCatching { ThemeMode.valueOf(prefs.getString("theme", "SYSTEM")!!) }.getOrDefault(ThemeMode.SYSTEM)
        _hideAmounts.value = prefs.getBoolean("hideAmounts", false)
        val url = serverUrl
        val token = prefs.getString("token", null)
        if (url != null && !token.isNullOrBlank()) {
            _api.value = runCatching { FireflyApi(url, token, proxy) }.getOrNull()
        }
    }

    val serverUrl: String? get() = prefs.getString("url", null)
    val email: String? get() = prefs.getString("email", null)
    val serverVersion: String? get() = prefs.getString("version", null)

    var loggingEnabled: Boolean
        get() = prefs.getBoolean("logging_enabled", true)
        set(value) {
            prefs.edit().putBoolean("logging_enabled", value).apply()
            AppLog.enabled = value
        }

    /** Proxy credentials (Cloudflare Access or custom headers). Never logged. */
    val proxy: ProxyAuth
        get() = prefs.getString("proxy", null)?.let { runCatching { FireflyApi.json.decodeFromString<ProxyAuth>(it) }.getOrNull() } ?: ProxyAuth()

    private fun saveProxy(proxy: ProxyAuth) {
        prefs.edit().putString("proxy", FireflyApi.json.encodeToString(ProxyAuth.serializer(), proxy)).apply()
    }

    fun signIn(url: String, token: String, email: String, version: String, proxy: ProxyAuth = ProxyAuth()) {
        prefs.edit().putString("url", url).putString("token", token).putString("email", email).putString("version", version).apply()
        saveProxy(proxy)
        _api.value = FireflyApi(url, token, proxy)
        AppLog.i("Session", "Autenticação do proxy: ${proxy.summary()}")
        AppLog.i("Session", "Sessão iniciada (Firefly III $version)")
    }

    /**
     * Changes the server address and/or the proxy credentials of the current session: tries them first
     * (with the saved Firefly token) and only keeps them if Firefly III answers. Returns the error, if any.
     */
    suspend fun changeConnection(url: String, proxy: ProxyAuth): String? {
        val token = prefs.getString("token", null) ?: return "Não há sessão iniciada."
        return try {
            val api = FireflyApi(url, token, proxy)
            val about = api.about()
            prefs.edit().putString("url", url).putString("version", about.version).apply()
            saveProxy(proxy)
            _api.value = api
            AppLog.i("Session", "Ligação alterada (proxy: ${proxy.summary()})")
            changed()
            null
        } catch (e: Exception) {
            e.message ?: "Não foi possível ligar."
        }
    }

    fun signOut() {
        prefs.edit().remove("token").remove("email").apply()
        // A new sign-in may be someone else: the code goes with the session.
        AppLock.disable()
        _api.value = null
        AppLog.i("Session", "Sessão terminada")
    }

    fun setTheme(mode: ThemeMode) {
        prefs.edit().putString("theme", mode.name).apply()
        _theme.value = mode
    }

    fun toggleHideAmounts() {
        _hideAmounts.value = !_hideAmounts.value
        prefs.edit().putBoolean("hideAmounts", _hideAmounts.value).apply()
    }

    fun changed() {
        _changes.value++
    }

    /** Accepts "192.168.1.x:8080", "https://firefly.exemplo.pt/" and the like. Defaults to http for LAN addresses. */
    fun normalizeUrl(raw: String): String? {
        var value = raw.trim().trimEnd('/')
        if (value.isEmpty()) return null
        if (!value.contains("://")) {
            val host = value.substringBefore('/').substringBefore(':')
            val local = host.matches(Regex("""\d+\.\d+\.\d+\.\d+""")) || host.endsWith(".local") || host.endsWith(".lan") || !host.contains('.')
            value = (if (local) "http://" else "https://") + value
        }
        value = value.removeSuffix("/api/v1").removeSuffix("/api")
        val scheme = value.substringBefore("://").lowercase()
        if (scheme != "http" && scheme != "https") return null
        return value
    }
}
