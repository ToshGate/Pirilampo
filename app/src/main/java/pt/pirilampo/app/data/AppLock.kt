package pt.pirilampo.app.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import pt.pirilampo.app.util.AppLog
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Locks the app behind a 6-digit code, optionally opened with the fingerprint.
 *
 * - The code is never stored: only a PBKDF2-HMAC-SHA256 hash with a random salt.
 * - After [FREE_ATTEMPTS] wrong codes the next try has to wait, doubling each time (30 s up to 15 min).
 *   The count and the wait survive closing the app.
 * - The app locks when it starts and when it comes back after [timeoutMs] in the background.
 * - Nothing about the code is ever logged.
 */
object AppLock {
    const val PIN_LENGTH = 6
    const val FREE_ATTEMPTS = 5
    private const val ITERATIONS = 120_000
    private const val TAG = "Lock"

    /** Choices for "lock after": immediately, 1, 5 or 15 minutes in the background. */
    val TIMEOUTS = listOf(0L to "Imediatamente", 60_000L to "1 minuto", 300_000L to "5 minutos", 900_000L to "15 minutos")

    private lateinit var prefs: SharedPreferences
    private val _locked = MutableStateFlow(false)
    /** True while the lock screen must cover the app. */
    val locked: StateFlow<Boolean> = _locked

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings

    data class Settings(val enabled: Boolean = false, val biometric: Boolean = false, val timeoutMs: Long = 0L)

    sealed class Check {
        data object Ok : Check()
        /** Wrong code; [attemptsLeft] before a wait is imposed (0 when the next one already waits). */
        data class Wrong(val attemptsLeft: Int, val waitMs: Long) : Check()
        /** Too many wrong codes: no attempt is accepted for [waitMs]. */
        data class Wait(val waitMs: Long) : Check()
    }

    private var backgroundSince: Long? = null

    fun init(context: Context) {
        prefs = context.getSharedPreferences("pirilampo_lock", Context.MODE_PRIVATE)
        reloadSettings()
        // A new process always starts locked.
        _locked.value = _settings.value.enabled
    }

    private fun reloadSettings() {
        _settings.value = Settings(
            enabled = prefs.contains("hash"),
            biometric = prefs.contains("hash") && prefs.getBoolean("biometric", false),
            timeoutMs = prefs.getLong("timeout", 0L),
        )
    }

    // ---------- code ----------

    fun isValidPin(pin: String) = pin.length == PIN_LENGTH && pin.all(Char::isDigit)

    /** Sets (or replaces) the code and turns the lock on. */
    fun setPin(pin: String) {
        require(isValidPin(pin))
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit()
            .putString("salt", Base64.encodeToString(salt, Base64.NO_WRAP))
            .putString("hash", Base64.encodeToString(hash(pin, salt), Base64.NO_WRAP))
            .putInt("failures", 0).remove("waitUntil")
            .apply()
        reloadSettings()
        AppLog.i(TAG, "Código definido")
    }

    /** Checks the code; counts failures and imposes waits. */
    fun check(pin: String): Check {
        val wait = waitRemainingMs()
        if (wait > 0) return Check.Wait(wait)
        val salt = prefs.getString("salt", null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return Check.Wrong(0, 0)
        val stored = prefs.getString("hash", null)?.let { Base64.decode(it, Base64.NO_WRAP) } ?: return Check.Wrong(0, 0)
        if (MessageDigest.isEqual(hash(pin, salt), stored)) {
            prefs.edit().putInt("failures", 0).remove("waitUntil").apply()
            return Check.Ok
        }
        val failures = prefs.getInt("failures", 0) + 1
        val waitMs = waitFor(failures)
        prefs.edit().putInt("failures", failures).apply {
            if (waitMs > 0) putLong("waitUntil", System.currentTimeMillis() + waitMs)
        }.apply()
        AppLog.w(TAG, "Código errado (tentativa $failures)")
        return Check.Wrong((FREE_ATTEMPTS - failures).coerceAtLeast(0), waitMs)
    }

    /** No wait for the first [FREE_ATTEMPTS] failures, then 30 s, 1 min, 2 min... up to 15 min. */
    fun waitFor(failures: Int): Long {
        if (failures < FREE_ATTEMPTS) return 0
        val steps = (failures - FREE_ATTEMPTS).coerceAtMost(5)
        return (30_000L shl steps).coerceAtMost(900_000L)
    }

    fun waitRemainingMs(): Long =
        (prefs.getLong("waitUntil", 0L) - System.currentTimeMillis()).coerceAtLeast(0L)

    private fun hash(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    // ---------- settings ----------

    fun setBiometric(on: Boolean) {
        prefs.edit().putBoolean("biometric", on).apply()
        reloadSettings()
        AppLog.i(TAG, if (on) "Impressão digital ativada" else "Impressão digital desativada")
    }

    fun setTimeout(ms: Long) {
        prefs.edit().putLong("timeout", ms).apply()
        reloadSettings()
    }

    /** Turns the lock off and forgets the code (also on sign-out). */
    fun disable() {
        prefs.edit().clear().apply()
        reloadSettings()
        _locked.value = false
        AppLog.i(TAG, "Bloqueio desativado")
    }

    // ---------- locking ----------

    fun unlock(how: String) {
        _locked.value = false
        backgroundSince = null
        AppLog.i(TAG, "Desbloqueado ($how)")
    }

    /** The app left the screen (not a rotation). */
    fun onBackground() {
        if (_settings.value.enabled && !_locked.value) backgroundSince = SystemClock.elapsedRealtime()
    }

    /** The app is visible again: lock if it was away longer than the chosen time. */
    fun onForeground() {
        val since = backgroundSince ?: return
        backgroundSince = null
        if (_settings.value.enabled && SystemClock.elapsedRealtime() - since >= _settings.value.timeoutMs) {
            _locked.value = true
        }
    }

    /** Used while the system fingerprint or file picker is on top, which also stops the activity. */
    fun ignoreNextBackground() {
        backgroundSince = null
    }
}
