package pt.pirilampo.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import pt.pirilampo.app.data.FireflyApi
import pt.pirilampo.app.data.Money
import pt.pirilampo.app.ui.screens.OthersFilter
import pt.pirilampo.app.ui.screens.othersPage
import java.math.BigDecimal
import java.time.YearMonth

/** «Outras» on the dashboard opens exactly the expenses that make up its slice. */
class OthersIntegrationTest {
    @Test fun othersListAddsUpToTheSlice() = runBlocking {
        val url = System.getenv("FIREFLY_URL").orEmpty(); val token = System.getenv("FIREFLY_TOKEN").orEmpty()
        assumeTrue(url.isNotBlank() && token.isNotBlank())
        val api = FireflyApi(url, token)
        val month = YearMonth.now()
        val start = month.atDay(1); val end = month.atEndOfMonth()

        // Same rule as the dashboard: the five biggest categories get their own slice, the rest plus «sem categoria» is «Outras».
        val entries = api.expenseByCategory(start, end).filter { it.currency_code == "EUR" || it.currency_code.isEmpty() }
            .map { it.id to Money.parse(it.difference).abs() }.filter { it.second.signum() > 0 }.sortedByDescending { it.second }
        assumeTrue("precisa de mais de 5 categorias com despesas", entries.size > 5)
        val shown = entries.take(5).mapNotNull { it.first }
        val slice = entries.drop(5).fold(BigDecimal.ZERO) { a, e -> a + e.second } +
            api.expenseWithoutCategory(start, end).fold(BigDecimal.ZERO) { a, e -> a + Money.parse(e.difference).abs() }

        val filter = OthersFilter.decode(OthersFilter(month, "EUR", shown).encode())
        assertEquals(shown, filter.shown)
        var page = 1; var total = BigDecimal.ZERO; var groups = 0
        while (true) {
            val res = api.othersPage(filter, page)
            res.items.forEach { g ->
                groups++
                assertTrue("só movimentos das outras categorias", filter.matches(g.attributes))
                g.attributes.transactions.filter { it.type == "withdrawal" && it.category_id !in shown }
                    .forEach { total += Money.parse(it.amount).abs() }
            }
            if (!res.hasMore) break
            page = res.page + 1
        }
        assertTrue(groups > 0)
        assertEquals("a lista soma o mesmo que a fatia «Outras»", 0, slice.compareTo(total))
    }
}
