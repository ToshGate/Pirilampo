package pt.pirilampo.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.currentCompositeKeyHash
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import pt.pirilampo.app.data.FireflyApi
import pt.pirilampo.app.data.Item
import pt.pirilampo.app.data.Page
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.util.AppLog

fun Throwable.friendly(): String = message?.takeIf { it.isNotBlank() } ?: "Ocorreu um erro (${javaClass.simpleName})."

/**
 * Keeps a screen's loaded data while the screen is on the back stack (one per navigation entry).
 * Coming back from a detail screen shows the same list at the same scroll position instead of
 * starting over; it only reloads when something changed on the server or the user asks.
 */
class ScreenData : ViewModel() {
    val loaders = mutableMapOf<String, Loader<*>>()
    val pages = mutableMapOf<String, Paged<*>>()
}

private fun cacheKey(hash: Int, keys: Array<out Any?>) = hash.toString() + "|" + keys.joinToString("|")

@Stable
class Loader<T> {
    var data by mutableStateOf<T?>(null)
    var error by mutableStateOf<String?>(null)
    var loading by mutableStateOf(true)
    internal var trigger by mutableIntStateOf(0)
    /** Server-change counter and trigger of the last load; equal ones mean the data is current. */
    internal var loadedFor: Pair<Int, Int>? = null
    fun reload() { trigger++ }
}

/** Loads [block] with the current API; reloads when [keys] change, after any server change, and on [Loader.reload]. */
@Composable
fun <T> rememberLoader(vararg keys: Any?, block: suspend FireflyApi.() -> T): Loader<T> {
    val api by Session.api.collectAsState()
    val changes by Session.changes.collectAsState()
    val store: ScreenData = viewModel()
    @Suppress("UNCHECKED_CAST")
    val loader = store.loaders.getOrPut(cacheKey(currentCompositeKeyHash, keys)) { Loader<T>() } as Loader<T>
    LaunchedEffect(api, changes, loader.trigger, *keys) {
        val current = api ?: return@LaunchedEffect
        val wanted = changes to loader.trigger
        if (loader.loadedFor == wanted && loader.data != null) return@LaunchedEffect
        loader.loading = true
        try {
            loader.data = current.block()
            loader.error = null
            loader.loadedFor = wanted
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AppLog.w("Load", "Falhou: ${e.javaClass.simpleName}${(e as? pt.pirilampo.app.data.ApiException)?.let { " ${it.code}" } ?: ""}")
            loader.error = e.friendly()
        } finally {
            loader.loading = false
        }
    }
    return loader
}

/** A list that loads page after page as the user scrolls. */
@Stable
class Paged<T>(private val scope: CoroutineScope, private val fetch: suspend FireflyApi.(Int) -> Page<T>) {
    val items = mutableStateListOf<Item<T>>()
    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var hasMore by mutableStateOf(true)
    var loaded by mutableStateOf(false)
    /** Server-change counter of the last refresh. */
    internal var loadedFor: Int? = null
    private var page = 0
    private var job: Job? = null

    fun refresh() {
        job?.cancel()
        page = 0
        hasMore = true
        loadMore(reset = true)
    }

    fun loadMore(reset: Boolean = false) {
        if (!reset && (loading || !hasMore)) return
        val api = Session.api.value ?: return
        loading = true
        job = scope.launch {
            try {
                val next = api.fetch(page + 1)
                if (reset) items.clear()
                items.addAll(next.items)
                page = next.page
                hasMore = next.hasMore
                error = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.friendly()
            } finally {
                loading = false
                loaded = true
            }
        }
    }
}

@Composable
fun <T> rememberPaged(vararg keys: Any?, fetch: suspend FireflyApi.(Int) -> Page<T>): Paged<T> {
    val changes by Session.changes.collectAsState()
    val store: ScreenData = viewModel()
    @Suppress("UNCHECKED_CAST")
    val paged = store.pages.getOrPut(cacheKey(currentCompositeKeyHash, keys)) { Paged(store.viewModelScope, fetch) } as Paged<T>
    LaunchedEffect(changes, *keys) {
        // Back from a detail screen with nothing changed: keep the pages already loaded (and the scroll position).
        if (paged.loadedFor == changes) return@LaunchedEffect
        paged.loadedFor = changes
        paged.refresh()
    }
    return paged
}
