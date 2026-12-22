package pt.pirilampo.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import pt.pirilampo.app.data.ApiException
import pt.pirilampo.app.data.Bodies
import pt.pirilampo.app.data.FireflyApi
import pt.pirilampo.app.data.Money
import pt.pirilampo.app.data.TransactionBody
import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.YearMonth
import java.time.ZoneOffset

/**
 * Walks through what the app does, against a real Firefly III (FIREFLY_URL + FIREFLY_TOKEN).
 * Uses the same body builders as the screens.
 */
class FireflyIntegrationTest {
    private lateinit var api: FireflyApi
    private val month = YearMonth.now()
    private val start = month.atDay(1)
    private val end = month.atEndOfMonth()
    private fun now() = OffsetDateTime.now(ZoneOffset.UTC).withNano(0).toString()

    @Before fun setUp() {
        val url = System.getenv("FIREFLY_URL").orEmpty()
        val token = System.getenv("FIREFLY_TOKEN").orEmpty()
        assumeTrue("FIREFLY_URL/FIREFLY_TOKEN not set", url.isNotBlank() && token.isNotBlank())
        api = FireflyApi(url, token)
    }

    @Test fun fullFlow() = runBlocking {
        val about = api.about()
        println("Firefly III ${about.version}, user ${api.user().email}")

        // Accounts like the user's: own, joint, credit card.
        val stamp = System.currentTimeMillis() % 100000
        val own = api.saveAccount(null, Bodies.account(true, "Activobank $stamp", "asset", "defaultAsset", "debt", BigDecimal("1000"), start.toString(), null, "", "", true))
        val joint = api.saveAccount(null, Bodies.account(true, "Conjunta $stamp", "asset", "sharedAsset", "debt", BigDecimal("500"), start.toString(), null, "", "", true))
        val card = api.saveAccount(null, Bodies.account(true, "Cartão $stamp", "asset", "ccAsset", "debt", BigDecimal("-250"), start.toString(), 5, "", "", true))
        val loan = api.saveAccount(null, Bodies.account(true, "Empréstimo $stamp", "liabilities", "defaultAsset", "loan", BigDecimal("3000"), start.toString(), null, "", "", true))
        assertEquals("ccAsset", card.attributes.account_role)
        assertEquals("sharedAsset", joint.attributes.account_role)
        assertTrue(api.accounts("liabilities").any { it.id == loan.id })
        println("accounts ok: own=${own.attributes.current_balance} card=${card.attributes.current_balance}")

        // Created on the fly from the form.
        val category = api.saveCategory(null, "Subscrições $stamp")
        val tag1 = api.saveTag(null, "ginásio-$stamp")
        val tag2 = api.saveTag(null, "casa-$stamp")
        val budget = api.saveBudget(null, "Lazer $stamp")
        api.setBudgetLimit(budget.id, null, "50.00", start, end)
        val bill = api.saveBill(null, Bodies.bill("Hevy $stamp", BigDecimal("3.49"), BigDecimal("3.49"), LocalDate.now(), "monthly", isNew = true))
        println("lookups ok: category=${category.id} tags=${tag1.id},${tag2.id} budget=${budget.id} bill=${bill.id}")

        // Expense with everything set, new expense account by name.
        val created = api.saveTransaction(null, TransactionBody.build(
            "withdrawal", now(), "3.49", "Subscrição Hevy", own.id, null, null, "Hevy $stamp",
            category.attributes.name, budget.id, bill.id, listOf(tag1.attributes.tag, tag2.attributes.tag), "Débito direto",
        ))
        var s = api.transaction(created.id).attributes.transactions.first()
        assertEquals("withdrawal", s.type)
        assertEquals(0, Money.parse(s.amount).compareTo(BigDecimal("3.49")))
        assertEquals("Hevy $stamp", s.destination_name)
        assertEquals(category.attributes.name, s.category_name)
        assertEquals(budget.id, s.budget_id)
        assertEquals(bill.id, s.billOrSubscriptionId)
        assertEquals(setOf(tag1.attributes.tag, tag2.attributes.tag), s.tags.orEmpty().toSet())
        assertEquals("Débito direto", s.notes)
        println("expense ok: ${created.id}")

        // Edit: clear category, budget, subscription and notes, keep one tag.
        api.saveTransaction(created.id, TransactionBody.build(
            "withdrawal", s.date, "4.99", "Subscrição Hevy", own.id, null, s.destination_id, s.destination_name,
            null, null, null, listOf(tag1.attributes.tag), null, journalId = s.transaction_journal_id,
        ))
        s = api.transaction(created.id).attributes.transactions.first()
        assertEquals(0, Money.parse(s.amount).compareTo(BigDecimal("4.99")))
        assertNull("category cleared", s.category_name)
        assertNull("budget cleared", s.budget_id)
        assertNull("bill cleared", s.billOrSubscriptionId)
        assertTrue("notes cleared", s.notes.isNullOrBlank())
        assertEquals(listOf(tag1.attributes.tag), s.tags)
        println("edit ok")

        // Income from a new revenue account into the joint account; transfers own -> joint and paying the card.
        val income = api.saveTransaction(null, TransactionBody.build("deposit", now(), "250", "Contribuição", null, "Família $stamp", joint.id, null, null, null, null, emptyList(), null))
        val transfer = api.saveTransaction(null, TransactionBody.build("transfer", now(), "100", "Para a conjunta", own.id, null, joint.id, null, null, null, null, emptyList(), null))
        val payCard = api.saveTransaction(null, TransactionBody.build("transfer", now(), "250", "Pagamento cartão", own.id, null, card.id, null, null, null, null, emptyList(), null))
        assertEquals("deposit", api.transaction(income.id).attributes.transactions.first().type)
        assertEquals("transfer", api.transaction(transfer.id).attributes.transactions.first().type)
        val jointNow = api.account(joint.id).attributes
        assertEquals(0, Money.parse(jointNow.current_balance).compareTo(BigDecimal("850")))
        assertEquals(0, Money.parse(api.account(card.id).attributes.current_balance).compareTo(BigDecimal.ZERO))
        println("deposit/transfer ok: joint=${jointNow.current_balance}")

        // A categorized expense on the joint account for the dashboard.
        val groceries = api.saveCategory(null, "Supermercado $stamp")
        api.saveTransaction(null, TransactionBody.build("withdrawal", now(), "42.30", "Compras", joint.id, null, null, "Continente $stamp", groceries.attributes.name, budget.id, null, emptyList(), null))

        // Lists and dashboard data.
        val page = api.transactions(1, "all", start, end)
        assertTrue(page.items.size >= 5)
        assertTrue(api.transactions(1, "withdrawal", start, end).items.all { it.attributes.transactions.first().type == "withdrawal" })
        assertTrue(api.accountTransactions(joint.id, 1).items.isNotEmpty())
        val summary = api.summary(start, end)
        println("summary keys: ${summary.keys.sorted()}")
        assertTrue(summary.keys.any { it.startsWith("spent-in-") })
        val byCategory = api.expenseByCategory(start, end)
        assertTrue(byCategory.any { it.name == groceries.attributes.name && Money.parse(it.difference).abs().compareTo(BigDecimal("42.30")) == 0 })
        val noCategory = api.expenseWithoutCategory(start, end)
        assertTrue(noCategory.isNotEmpty())
        val budgets = api.budgets(start, end)
        val spent = budgets.first { it.id == budget.id }.attributes.spent.orEmpty().sumOf { Money.parse(it.sum).abs() }
        assertEquals(0, spent.compareTo(BigDecimal("42.30")))
        assertTrue(api.budgetLimits(start, end).any { it.attributes.budget_id == budget.id && Money.parse(it.attributes.amount).compareTo(BigDecimal("50")) == 0 })
        println("dashboard data ok")

        // Budget limit update and removal.
        val limit = api.budgetLimits(start, end).first { it.attributes.budget_id == budget.id }
        api.setBudgetLimit(budget.id, limit.id, "80.00", start, end)
        assertTrue(api.budgetLimits(start, end).any { it.id == limit.id && Money.parse(it.attributes.amount).compareTo(BigDecimal("80")) == 0 })

        // Subscription paid status: link a transaction to the bill this month.
        api.saveTransaction(null, TransactionBody.build("withdrawal", now(), "3.49", "Hevy", own.id, null, null, "Hevy $stamp", category.attributes.name, null, bill.id, emptyList(), null))
        val billNow = api.bills(start, end).first { it.id == bill.id }.attributes
        println("bill: pay_dates=${billNow.pay_dates} paid=${billNow.paid_dates?.size}")
        assertFalse(billNow.paid_dates.isNullOrEmpty())
        assertTrue(api.billTransactions(bill.id, 1).items.isNotEmpty())

        // Category/tag lists and search.
        assertTrue(api.categories().any { it.id == category.id })
        assertTrue(api.tags().any { it.id == tag1.id })
        assertTrue(api.categoryTransactions(groceries.id, 1).items.isNotEmpty())
        assertTrue(api.tagTransactions(tag1.id, 1).items.isNotEmpty())
        val found = api.search("Compras", 1)
        assertTrue(found.items.isNotEmpty())
        val suggestions = api.autocompleteAccounts("Contin", listOf("Expense account"))
        assertTrue(suggestions.any { it.name == "Continente $stamp" })
        println("lists/search ok")

        // Piggy bank: create, put money, take some out.
        val piggy = api.savePiggyBank(null, Bodies.piggyBank("Férias $stamp", BigDecimal("600"), own.id, own.attributes.currency_code))
        api.movePiggyMoney(piggy, BigDecimal("120"))
        var p = api.piggyBanks().first { it.id == piggy.id }
        assertEquals(0, Money.parse(p.attributes.current_amount).compareTo(BigDecimal("120")))
        api.movePiggyMoney(p, BigDecimal("-20"))
        p = api.piggyBanks().first { it.id == piggy.id }
        assertEquals(0, Money.parse(p.attributes.current_amount).compareTo(BigDecimal("100")))
        println("piggy ok")

        // Rename and validation errors are readable.
        assertEquals("Ginásio $stamp", api.saveCategory(category.id, "Ginásio $stamp").attributes.name)
        assertEquals("treino-$stamp", api.saveTag(tag2.id, "treino-$stamp").attributes.tag)
        val error = runCatching { api.saveTransaction(null, TransactionBody.build("withdrawal", now(), "0", "x", own.id, null, null, "y", null, null, null, emptyList(), null)) }.exceptionOrNull()
        assertTrue(error is ApiException && error.code == 422)
        println("validation message: ${error!!.message}")

        // Delete what can be deleted from the app.
        api.deleteTransaction(created.id)
        assertTrue(runCatching { api.transaction(created.id) }.exceptionOrNull() is ApiException)
        api.deleteTag(tag2.id)
        api.deleteBudgetLimit(budget.id, limit.id)
        assertNotNull(api.about())
        println("delete ok")
    }

    @Test fun badTokenIsExplained() = runBlocking {
        val bad = FireflyApi(System.getenv("FIREFLY_URL")!!, "not-a-token")
        val e = runCatching { bad.about() }.exceptionOrNull()
        assertTrue(e is ApiException && e.code == 401)
        assertTrue(e!!.message!!.contains("token"))
    }
}
