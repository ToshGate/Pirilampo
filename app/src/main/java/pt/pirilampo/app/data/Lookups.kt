package pt.pirilampo.app.data

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.YearMonth

/** Lists the transaction form and filters pick from. Reloaded after changes, kept in memory otherwise. */
data class LookupData(
    val ownAccounts: List<Item<Account>> = emptyList(),
    val categories: List<Item<Category>> = emptyList(),
    val tags: List<Item<Tag>> = emptyList(),
    val budgets: List<Item<Budget>> = emptyList(),
    val bills: List<Item<Bill>> = emptyList(),
)

object Lookups {
    private val _data = MutableStateFlow(LookupData())
    val data: StateFlow<LookupData> = _data
    private val mutex = Mutex()
    private var loadedAt = -1

    suspend fun load(api: FireflyApi, force: Boolean = false): LookupData = mutex.withLock {
        val version = Session.changes.value
        if (!force && loadedAt == version && _data.value.ownAccounts.isNotEmpty()) return _data.value
        val month = YearMonth.now()
        val start: LocalDate = month.atDay(1)
        val end: LocalDate = month.atEndOfMonth()
        val loaded = coroutineScope {
            val assets = async { api.accounts("asset") }
            val liabilities = async { runCatching { api.accounts("liabilities") }.getOrDefault(emptyList()) }
            val categories = async { api.categories() }
            val tags = async { api.tags() }
            val budgets = async { runCatching { api.budgets(start, end) }.getOrDefault(emptyList()) }
            val bills = async { runCatching { api.bills(start, end) }.getOrDefault(emptyList()) }
            LookupData(
                ownAccounts = (assets.await() + liabilities.await()).filter { it.attributes.active },
                categories = categories.await().sortedBy { it.attributes.name.lowercase() },
                tags = tags.await().sortedBy { it.attributes.tag.lowercase() },
                budgets = budgets.await().filter { it.attributes.active },
                bills = bills.await().filter { it.attributes.active },
            )
        }
        _data.value = loaded
        loadedAt = version
        loaded
    }

    /** Adds something created on the fly without reloading everything. */
    fun addCategory(item: Item<Category>) {
        _data.value = _data.value.copy(categories = (_data.value.categories + item).sortedBy { it.attributes.name.lowercase() })
    }

    fun addTag(item: Item<Tag>) {
        _data.value = _data.value.copy(tags = (_data.value.tags + item).sortedBy { it.attributes.tag.lowercase() })
    }

    fun addBudget(item: Item<Budget>) {
        _data.value = _data.value.copy(budgets = _data.value.budgets + item)
    }

    fun clear() {
        _data.value = LookupData()
        loadedAt = -1
    }
}
