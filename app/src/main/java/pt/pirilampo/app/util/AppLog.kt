package pt.pirilampo.app.util

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Diagnostic log kept in the app's private storage (see "Guia-AppLog-registo-de-diagnostico.md").
 * At most ~2 MB (two rotating files). Secrets are masked before anything is written; nothing leaves
 * the phone unless the user shares or saves it.
 */
object AppLog {
    private const val APP = "pirilampo"

    /** Writes to the file only while true (logcat always gets the line). */
    @Volatile var enabled: Boolean = true

    private const val MAX_BYTES = 1_000_000L
    private const val SELF = "AppLog"

    private val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "AppLog").apply { isDaemon = true } }
    private val timeFormat = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue() = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
    }

    private var dir: File? = null
    private val current: File? get() = dir?.let { File(it, "$APP.log") }
    private val previous: File? get() = dir?.let { File(it, "$APP.old.log") }

    fun init(context: Context, enabled: Boolean) {
        this.enabled = enabled
        dir = File(context.filesDir, "logs").apply { mkdirs() }

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { writeNow(format("E", "Crash", "Falha não tratada em '${thread.name}'", error)) }
            previousHandler?.uncaughtException(thread, error)
        }

        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).let { "${it.versionName} (${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(it)})" }
        }.getOrDefault("?")
        i(SELF, "Processo iniciado: $APP $version, ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        logLastExit(context)
    }

    /** Why the previous process ended (killed for memory, ANR, native crash...). API 30+. */
    private fun logLastExit(context: Context) {
        if (Build.VERSION.SDK_INT < 30) return
        runCatching {
            val am = context.getSystemService(ActivityManager::class.java)
            val last = am.getHistoricalProcessExitReasons(context.packageName, 0, 1).firstOrNull() ?: return
            val reason = when (last.reason) {
                ApplicationExitInfo.REASON_ANR -> "ANR"
                ApplicationExitInfo.REASON_CRASH -> "falha"
                ApplicationExitInfo.REASON_CRASH_NATIVE -> "falha nativa"
                ApplicationExitInfo.REASON_LOW_MEMORY -> "pouca memória"
                ApplicationExitInfo.REASON_EXIT_SELF -> "saída normal"
                ApplicationExitInfo.REASON_USER_REQUESTED -> "fechada pelo utilizador"
                ApplicationExitInfo.REASON_SIGNALED -> "terminada pelo sistema"
                else -> "motivo ${last.reason}"
            }
            i(SELF, "Saída anterior: $reason (${last.description ?: "sem descrição"})")
        }
    }

    fun d(tag: String, msg: String, error: Throwable? = null) { Log.d(tag, msg, error); write("D", tag, msg, error) }
    fun i(tag: String, msg: String, error: Throwable? = null) { Log.i(tag, msg, error); write("I", tag, msg, error) }
    fun w(tag: String, msg: String, error: Throwable? = null) { Log.w(tag, msg, error); write("W", tag, msg, error) }
    fun e(tag: String, msg: String, error: Throwable? = null) { Log.e(tag, msg, error); write("E", tag, msg, error) }

    private fun format(level: String, tag: String, msg: String, error: Throwable?): String {
        val body = buildString {
            append(msg)
            if (error != null) append('\n').append(Log.getStackTraceString(error).trimEnd())
        }
        // Masked before the timestamp is added, so the time itself is never touched.
        return timeFormat.get()!!.format(Date()) + " " + level + "/" + tag + ": " + mask(body) + "\n"
    }

    // Named secrets in URLs, headers and simple JSON.
    private val namedSecrets = Regex("(?i)(api_?key|access_?token|token|authorization|password|passwd|secret)(\"?\\s*[=:]\\s*\"?)(bearer\\s+)?[^&\\s\",]+")
    // "Bearer <token>" anywhere.
    private val bearer = Regex("(?i)bearer\\s+[A-Za-z0-9._~+/=-]+")
    // Firefly III personal access tokens are JWTs; mask any JWT even without a name.
    private val jwt = Regex("eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}")

    // Safety net for private data that slips into a message or exception text (the code itself
    // never logs names, amounts or addresses): e-mails, web addresses, IP addresses and money amounts.
    private val email = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val url = Regex("(?i)\\bhttps?://[^\\s\"']+")
    private val ip = Regex("(?<![\\d.])\\d{1,3}(\\.\\d{1,3}){3}(:\\d+)?(?![\\d.])")
    private val amount = Regex("(?<![\\d.,])-?\\d{1,3}(?:[ .\\u00A0]\\d{3})*[.,]\\d{2}(?![\\d.,])")

    /** Removes tokens, passwords and private data from a line before it is stored. Public for tests. */
    fun mask(text: String): String {
        var out = jwt.replace(text, "***")
        out = bearer.replace(out, "Bearer ***")
        out = namedSecrets.replace(out) { it.groupValues[1] + it.groupValues[2] + "***" }
        out = email.replace(out, "<email>")
        out = url.replace(out, "<endereço>")
        out = ip.replace(out, "<endereço>")
        return amount.replace(out, "<valor>")
    }

    private fun write(level: String, tag: String, msg: String, error: Throwable?) {
        if (!enabled || dir == null) return
        val line = format(level, tag, msg, error)
        executor.execute { runCatching { writeNow(line) } }
    }

    @Synchronized
    private fun writeNow(line: String) {
        val file = current ?: return
        if (file.length() > MAX_BYTES) {
            previous?.delete()
            file.renameTo(previous!!)
        }
        file.appendText(line)
    }

    fun sizeBytes(): Long = (current?.length() ?: 0L) + (previous?.length() ?: 0L)

    fun clear() {
        executor.execute { runCatching { synchronized(this) { current?.delete(); previous?.delete() } } }
    }

    /** Reads the whole log (old + current) as text, for the in-app viewer. */
    @Synchronized
    fun readAll(): String = buildString {
        previous?.takeIf { it.exists() }?.let { append(it.readText()) }
        current?.takeIf { it.exists() }?.let { append(it.readText()) }
    }

    @Synchronized
    fun exportFile(): File? {
        val folder = dir ?: return null
        if (sizeBytes() == 0L) return null
        val out = File(folder, "$APP-registo.txt")
        out.delete()
        out.outputStream().use { o ->
            previous?.takeIf { it.exists() }?.inputStream()?.use { it.copyTo(o) }
            current?.takeIf { it.exists() }?.inputStream()?.use { it.copyTo(o) }
        }
        return out
    }

    /** Copies to Download/Pirilampo. Returns the file name or null. */
    fun saveToDownloads(context: Context): String? {
        if (Build.VERSION.SDK_INT < 29) return null
        val source = exportFile() ?: return null
        val name = "$APP-registo-" + SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date()) + ".txt"
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, name)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, "Download/Pirilampo")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)!!
            resolver.openOutputStream(uri)!!.use { out -> source.inputStream().use { it.copyTo(out) } }
            name
        }.getOrNull()
    }
}
