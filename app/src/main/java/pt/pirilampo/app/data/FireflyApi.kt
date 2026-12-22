package pt.pirilampo.app.data

import android.os.SystemClock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import pt.pirilampo.app.util.AppLog
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/** The server answered with an error. [message] is ready to show to the user. */
class ApiException(val code: Int, override val message: String) : IOException(message)

/**
 * Client for the Firefly III REST API (v1), authenticated with a Personal Access Token.
 * Every call runs on the IO dispatcher and is logged (method, path, status, time; never the token or body).
 */
class FireflyApi(baseUrl: String, private val token: String, private val proxy: ProxyAuth = ProxyAuth(), client: OkHttpClient? = null) {
    private val base: HttpUrl = (baseUrl.trimEnd('/') + "/api/v1/").toHttpUrlOrNull()
        ?: throw IllegalArgumentException("Endereço inválido")

    private val http = client ?: OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    companion object {
        val json = Json { ignoreUnknownKeys = true; isLenient = true; coerceInputValues = true; explicitNulls = false }
        private val JSON_TYPE = "application/json".toMediaType()
        private const val TAG = "Api"
        private val ENDPOINT_WORDS = setOf(
            "about", "user", "summary", "basic", "insight", "expense", "category", "no-category", "accounts", "transactions",
            "search", "categories", "tags", "budgets", "budget-limits", "limits", "bills", "piggy-banks", "autocomplete",
        )
    }

    // ---------- transport ----------

    private fun url(path: String, params: Map<String, Any?>): HttpUrl {
        val builder = base.newBuilder()
        path.trimStart('/').split('/').forEach { builder.addPathSegment(it) }
        params.forEach { (k, v) ->
            when (v) {
                null -> Unit
                is List<*> -> v.forEach { builder.addQueryParameter(k, it.toString()) }
                else -> builder.addQueryParameter(k, v.toString())
            }
        }
        return builder.build()
    }

    /**
     * The path as it goes to the log: endpoint names only, every id or name replaced by "*"
     * (a tag name in tags/NAME/transactions becomes a star). Query strings are never logged.
     */
    internal fun logPath(path: String): String =
        "/" + path.trim('/').split('/').joinToString("/") { if (it in ENDPOINT_WORDS) it else "*" }

    private suspend fun call(method: String, path: String, params: Map<String, Any?> = emptyMap(), body: JsonObject? = null): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder()
                .url(url(path, params))
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/vnd.api+json, application/json")
                .method(method, body?.toString()?.toRequestBody(JSON_TYPE))
            // Proxy credentials (Cloudflare Access service token or custom headers), never logged.
            proxy.requestHeaders().forEach { (name, value) -> builder.header(name, value) }
            val request = builder.build()
            val t0 = SystemClock.elapsedRealtime()
            try {
                http.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    val ms = SystemClock.elapsedRealtime() - t0
                    if (blockedByProxy(response, text)) {
                        AppLog.w(TAG, "$method ${logPath(path)} -> ${response.code} em $ms ms (recusado pelo proxy)")
                        throw ApiException(response.code, proxyMessage())
                    }
                    if (!response.isSuccessful) {
                        // Only the status code: the server's message can repeat names or amounts.
                        AppLog.w(TAG, "$method ${logPath(path)} -> ${response.code} em $ms ms")
                        throw ApiException(response.code, errorMessage(response.code, text))
                    }
                    AppLog.d(TAG, "$method ${logPath(path)} -> ${response.code} em $ms ms")
                    text
                }
            } catch (e: ApiException) {
                throw e
            } catch (e: IOException) {
                // The exception text carries the server address: log only its kind.
                AppLog.w(TAG, "$method ${logPath(path)} falhou: ${e.javaClass.simpleName}")
                throw IOException("Não foi possível ligar ao Firefly III (${e.message ?: e.javaClass.simpleName})", e)
            }
        }

    /**
     * True when the answer came from the proxy, not from Firefly III:
     * - redirected to a login page (Cloudflare Access without the 401 option, Authelia, Authentik...);
     * - an HTML page where Firefly would send JSON;
     * - 401/403 without Firefly's JSON error ({"message": ...}), e.g. Cloudflare Access with "Return 401 Response".
     */
    internal fun blockedByProxy(response: okhttp3.Response, body: String): Boolean {
        val finalUrl = response.request.url
        val redirectedAway = finalUrl.host != base.host || finalUrl.port != base.port ||
            finalUrl.encodedPath.contains("/cdn-cgi/access") || !finalUrl.encodedPath.startsWith(base.encodedPath.removeSuffix("api/v1/"))
        if (redirectedAway) return true
        val html = response.header("Content-Type")?.contains("text/html", ignoreCase = true) == true
        if (response.isSuccessful) return html
        if (response.code == 401 || response.code == 403) {
            val fireflyJson = runCatching { json.parseToJsonElement(body).jsonObject.containsKey("message") }.getOrDefault(false)
            return !fireflyJson
        }
        return false
    }

    internal fun proxyMessage(): String = when (proxy.mode) {
        ProxyAuth.CLOUDFLARE -> "A Cloudflare Access recusou o pedido. Confirma o Client ID e o Client Secret e que a política Service Auth inclui este service token."
        ProxyAuth.HEADERS -> "O proxy recusou o pedido. Confirma os cabeçalhos em Autenticação do proxy."
        else -> "O pedido foi bloqueado antes de chegar ao Firefly III, provavelmente por um proxy como a Cloudflare Access. Configura a Autenticação do proxy."
    }

    /** Turns Firefly's error JSON ({ message, errors: { field: [..] } }) into one readable line. */
    internal fun errorMessage(code: Int, body: String): String {
        val parsed = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        val fieldError = parsed?.get("errors")?.let { errors ->
            runCatching { errors.jsonObject.values.firstOrNull()?.jsonArray?.firstOrNull()?.jsonPrimitive?.contentOrNull }.getOrNull()
        }
        val message = parsed?.get("message")?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
        return when {
            code == 401 -> "O Firefly III recusou o token (401). Confirma-o em Definições."
            code == 404 -> "Não encontrado (404)."
            fieldError != null -> fieldError
            !message.isNullOrBlank() -> message
            else -> "Erro do servidor ($code)."
        }
    }

    private suspend inline fun <reified T> get(path: String, params: Map<String, Any?> = emptyMap()): T =
        json.decodeFromString(call("GET", path, params))

    private suspend inline fun <reified T> page(path: String, page: Int, params: Map<String, Any?> = emptyMap()): Page<T> {
        val res: Many<T> = get(path, params + mapOf("page" to page, "limit" to 50))
        val p = res.meta?.pagination
        return Page(res.data, p?.current_page ?: page, p?.total_pages ?: page)
    }

    /** All pages of a list that is normally short (accounts, categories, tags...). */
    private suspend inline fun <reified T> all(path: String, params: Map<String, Any?> = emptyMap()): List<Item<T>> {
        val out = mutableListOf<Item<T>>()
        var page = 1
        while (true) {
            val res: Many<T> = get(path, params + mapOf("page" to page, "limit" to 200))
            out += res.data
            val total = res.meta?.pagination?.total_pages ?: 1
            if (page >= total || page >= 50) break
            page++
        }
        return out
    }

    private suspend inline fun <reified T> send(method: String, path: String, body: JsonObject): Item<T> =
        json.decodeFromString<One<T>>(call(method, path, body = body)).data

    private suspend fun delete(path: String) {
        call("DELETE", path)
    }

    private fun d(date: LocalDate) = date.toString()

    // ---------- about ----------

    suspend fun about(): About = json.decodeFromString<AboutResponse>(call("GET", "about")).data
    suspend fun user(): AboutUser = get<One<AboutUser>>("about/user").data.attributes

    // ---------- summary & insight ----------

    suspend fun summary(start: LocalDate, end: LocalDate): Map<String, SummaryEntry> =
        get("summary/basic", mapOf("start" to d(start), "end" to d(end)))

    suspend fun expenseByCategory(start: LocalDate, end: LocalDate): List<InsightEntry> =
        get("insight/expense/category", mapOf("start" to d(start), "end" to d(end)))

    suspend fun expenseWithoutCategory(start: LocalDate, end: LocalDate): List<InsightEntry> =
        get("insight/expense/no-category", mapOf("start" to d(start), "end" to d(end)))

    // ---------- accounts ----------

    /** type: asset, expense, revenue, liabilities (or all). */
    suspend fun accounts(type: String, date: LocalDate? = null): List<Item<Account>> =
        all("accounts", mapOf("type" to type, "date" to date?.let(::d)))

    suspend fun account(id: String): Item<Account> = get<One<Account>>("accounts/$id").data

    suspend fun accountTransactions(id: String, page: Int, start: LocalDate? = null, end: LocalDate? = null): Page<TransactionGroup> =
        page("accounts/$id/transactions", page, mapOf("start" to start?.let(::d), "end" to end?.let(::d)))

    suspend fun saveAccount(id: String?, body: JsonObject): Item<Account> =
        if (id == null) send("POST", "accounts", body) else send("PUT", "accounts/$id", body)

    suspend fun deleteAccount(id: String) = delete("accounts/$id")

    suspend fun autocompleteAccounts(query: String, types: List<String>): List<AutocompleteAccount> =
        get("autocomplete/accounts", mapOf("query" to query, "limit" to 20, "types" to types.joinToString(",")))

    // ---------- transactions ----------

    /** type: all, withdrawal, deposit, transfer. */
    suspend fun transactions(page: Int, type: String = "all", start: LocalDate? = null, end: LocalDate? = null): Page<TransactionGroup> =
        page("transactions", page, mapOf("type" to type, "start" to start?.let(::d), "end" to end?.let(::d)))

    suspend fun search(query: String, page: Int): Page<TransactionGroup> = page("search/transactions", page, mapOf("query" to query))

    suspend fun transaction(id: String): Item<TransactionGroup> = get<One<TransactionGroup>>("transactions/$id").data

    suspend fun saveTransaction(id: String?, body: JsonObject): Item<TransactionGroup> =
        if (id == null) send("POST", "transactions", body) else send("PUT", "transactions/$id", body)

    suspend fun deleteTransaction(id: String) = delete("transactions/$id")

    // ---------- categories ----------

    suspend fun categories(): List<Item<Category>> = all("categories")

    suspend fun category(id: String, start: LocalDate, end: LocalDate): Item<Category> =
        get<One<Category>>("categories/$id", mapOf("start" to d(start), "end" to d(end))).data

    suspend fun categoryTransactions(id: String, page: Int): Page<TransactionGroup> = page("categories/$id/transactions", page)

    suspend fun saveCategory(id: String?, name: String, notes: String? = null): Item<Category> {
        val body = buildJsonObject { put("name", name); if (notes != null) put("notes", notes) }
        return if (id == null) send("POST", "categories", body) else send("PUT", "categories/$id", body)
    }

    suspend fun deleteCategory(id: String) = delete("categories/$id")

    // ---------- tags ----------

    suspend fun tags(): List<Item<Tag>> = all("tags")

    suspend fun tagTransactions(tag: String, page: Int): Page<TransactionGroup> = page("tags/$tag/transactions", page)

    suspend fun saveTag(id: String?, tag: String, description: String? = null): Item<Tag> {
        val body = buildJsonObject { put("tag", tag); if (description != null) put("description", description) }
        return if (id == null) send("POST", "tags", body) else send("PUT", "tags/$id", body)
    }

    suspend fun deleteTag(id: String) = delete("tags/$id")

    // ---------- budgets ----------

    suspend fun budgets(start: LocalDate, end: LocalDate): List<Item<Budget>> =
        all("budgets", mapOf("start" to d(start), "end" to d(end)))

    suspend fun budgetLimits(start: LocalDate, end: LocalDate): List<Item<BudgetLimit>> =
        get<Many<BudgetLimit>>("budget-limits", mapOf("start" to d(start), "end" to d(end))).data

    suspend fun budgetTransactions(id: String, page: Int, start: LocalDate, end: LocalDate): Page<TransactionGroup> =
        page("budgets/$id/transactions", page, mapOf("start" to d(start), "end" to d(end)))

    suspend fun saveBudget(id: String?, name: String): Item<Budget> {
        val body = buildJsonObject { put("name", name); put("active", true) }
        return if (id == null) send("POST", "budgets", body) else send("PUT", "budgets/$id", body)
    }

    suspend fun deleteBudget(id: String) = delete("budgets/$id")

    /** Sets the budget amount for a period: updates the existing limit or creates one. */
    suspend fun setBudgetLimit(budgetId: String, limitId: String?, amount: String, start: LocalDate, end: LocalDate) {
        val body = buildJsonObject {
            put("budget_id", budgetId); put("amount", amount); put("start", d(start)); put("end", d(end)); put("fire_webhooks", true)
        }
        if (limitId == null) send<BudgetLimit>("POST", "budgets/$budgetId/limits", body)
        else send<BudgetLimit>("PUT", "budgets/$budgetId/limits/$limitId", body)
    }

    suspend fun deleteBudgetLimit(budgetId: String, limitId: String) = delete("budgets/$budgetId/limits/$limitId")

    // ---------- subscriptions (bills) ----------

    suspend fun bills(start: LocalDate, end: LocalDate): List<Item<Bill>> = all("bills", mapOf("start" to d(start), "end" to d(end)))

    suspend fun billTransactions(id: String, page: Int): Page<TransactionGroup> = page("bills/$id/transactions", page)

    suspend fun saveBill(id: String?, body: JsonObject): Item<Bill> =
        if (id == null) send("POST", "bills", body) else send("PUT", "bills/$id", body)

    suspend fun deleteBill(id: String) = delete("bills/$id")

    // ---------- piggy banks ----------

    suspend fun piggyBanks(): List<Item<PiggyBank>> = all("piggy-banks")

    suspend fun savePiggyBank(id: String?, body: JsonObject): Item<PiggyBank> =
        if (id == null) send("POST", "piggy-banks", body) else send("PUT", "piggy-banks/$id", body)

    /** Puts money in (positive) or takes it out (negative) of a piggy bank, on its first account. */
    suspend fun movePiggyMoney(piggy: Item<PiggyBank>, delta: java.math.BigDecimal) {
        val account = piggy.attributes.accounts?.firstOrNull() ?: throw ApiException(422, "O mealheiro não tem conta associada.")
        val current = Money.parse(account.current_amount ?: piggy.attributes.current_amount)
        val next = (current + delta).max(java.math.BigDecimal.ZERO)
        val body = buildJsonObject {
            putJsonArray("accounts") {
                add(buildJsonObject { put("account_id", account.accountId ?: ""); put("current_amount", next.toPlainString()) })
            }
        }
        send<PiggyBank>("PUT", "piggy-banks/${piggy.id}", body)
    }

    suspend fun deletePiggyBank(id: String) = delete("piggy-banks/$id")
}

/** Builds the body for creating or updating a transaction with a single split. */
object TransactionBody {
    fun build(
        type: String,
        date: String,
        amount: String,
        description: String,
        sourceId: String?, sourceName: String?,
        destinationId: String?, destinationName: String?,
        categoryName: String?,
        budgetId: String?,
        billId: String?,
        tags: List<String>,
        notes: String?,
        journalId: String? = null,
    ): JsonObject = buildJsonObject {
        if (journalId == null) {
            put("error_if_duplicate_hash", false)
        }
        put("apply_rules", true)
        put("fire_webhooks", true)
        putJsonArray("transactions") {
            add(buildJsonObject {
                if (journalId != null) put("transaction_journal_id", journalId)
                put("type", type)
                put("date", date)
                put("amount", amount)
                put("description", description)
                fun account(prefix: String, id: String?, name: String?) {
                    if (!id.isNullOrBlank()) put("${prefix}_id", id)
                    else if (!name.isNullOrBlank()) put("${prefix}_name", name.trim())
                }
                account("source", sourceId, sourceName)
                account("destination", destinationId, destinationName)
                // A null name clears the category; "0" means "none" for budgets and subscriptions
                // (Firefly's BelongsUser rule accepts 0 for those two, but not for category_id).
                if (categoryName.isNullOrBlank()) put("category_name", JsonNull) else put("category_name", categoryName.trim())
                put("budget_id", budgetId ?: "0")
                put("bill_id", billId ?: "0")
                put("tags", JsonArray(tags.map(::JsonPrimitive)))
                if (notes.isNullOrBlank()) put("notes", JsonNull) else put("notes", notes)
            })
        }
    }
}
