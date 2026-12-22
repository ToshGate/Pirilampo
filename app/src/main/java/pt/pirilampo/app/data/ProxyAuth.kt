package pt.pirilampo.app.data

import kotlinx.serialization.Serializable

/**
 * Credentials for a proxy in front of Firefly III, sent with every request next to the Firefly token
 * (which keeps its own Authorization header).
 *
 * - Cloudflare Access: a service token, sent as CF-Access-Client-Id / CF-Access-Client-Secret.
 * - Custom headers: name/value pairs for Authelia, Authentik, an nginx rule and the like.
 *
 * Stored only on the phone; never logged.
 */
@Serializable
data class ProxyAuth(
    val mode: String = NONE,
    val cfClientId: String = "",
    val cfClientSecret: String = "",
    val headers: List<Header> = emptyList(),
) {
    @Serializable
    data class Header(val name: String = "", val value: String = "")

    /** The headers to add to each request (empty when off or incomplete). */
    fun requestHeaders(): List<Pair<String, String>> = when (mode) {
        CLOUDFLARE -> if (cfClientId.isBlank() || cfClientSecret.isBlank()) emptyList()
        else listOf("CF-Access-Client-Id" to cfClientId.trim(), "CF-Access-Client-Secret" to cfClientSecret.trim())
        HEADERS -> headers.filter { it.name.isNotBlank() }.map { it.name.trim() to it.value.trim() }
        else -> emptyList()
    }

    val enabled: Boolean get() = requestHeaders().isNotEmpty()

    /** Short description for the settings row. */
    fun summary(): String = when {
        mode == CLOUDFLARE && enabled -> "Cloudflare Access"
        mode == HEADERS && enabled -> requestHeaders().size.let { if (it == 1) "1 cabeçalho personalizado" else "$it cabeçalhos personalizados" }
        else -> "Desligada"
    }

    /** A message for what is missing or invalid, or null when it can be used. */
    fun problem(): String? = when (mode) {
        CLOUDFLARE -> when {
            cfClientId.isBlank() -> "Cola o Client ID do service token."
            cfClientSecret.isBlank() -> "Cola o Client Secret do service token."
            !isValidValue(cfClientId) || !isValidValue(cfClientSecret) -> "O Client ID ou o Client Secret têm caracteres inválidos."
            else -> null
        }
        HEADERS -> {
            val used = headers.filter { it.name.isNotBlank() || it.value.isNotBlank() }
            when {
                used.isEmpty() -> "Acrescenta pelo menos um cabeçalho."
                used.any { it.name.isBlank() } -> "Há um cabeçalho sem nome."
                used.any { !isValidName(it.name.trim()) } -> "O nome de um cabeçalho só pode ter letras, números e hífenes."
                used.any { it.name.trim().equals("Authorization", ignoreCase = true) } ->
                    "O cabeçalho Authorization é usado pelo token do Firefly III. Usa outro nome e traduz no proxy."
                used.any { !isValidValue(it.value.trim()) } -> "O valor de um cabeçalho tem caracteres inválidos."
                else -> null
            }
        }
        else -> null
    }

    companion object {
        const val NONE = "none"
        const val CLOUDFLARE = "cloudflare"
        const val HEADERS = "headers"

        private val tokenChars = Regex("[!#$%&'*+.^_`|~0-9A-Za-z-]+")
        fun isValidName(name: String) = name.matches(tokenChars)
        /** Visible ASCII and spaces only, as HTTP header values allow. */
        fun isValidValue(value: String) = value.all { it == '\t' || it.code in 0x20..0x7E }
    }
}
