package pt.pirilampo.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import pt.pirilampo.app.data.FireflyApi
import pt.pirilampo.app.data.Money
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.data.TransactionBody
import pt.pirilampo.app.util.AppLog
import java.math.BigDecimal

class MoneyTest {
    @Test fun parsesWhatPeopleType() {
        assertEquals(BigDecimal("12.5"), Money.parseInput("12,5"))
        assertEquals(BigDecimal("1234.56"), Money.parseInput("1.234,56"))
        assertEquals(BigDecimal("1234.56"), Money.parseInput("1,234.56"))
        assertEquals(BigDecimal("12.50"), Money.parseInput("12.50"))
        assertEquals(BigDecimal("1234"), Money.parseInput("1 234 €"))
        assertNull(Money.parseInput("abc"))
        assertNull(Money.parseInput(""))
    }

    @Test fun autoCommaLikeAnAtm() {
        assertEquals("0,03", Money.autoComma("3"))
        assertEquals("0,33", Money.autoComma("33"))
        assertEquals("3,36", Money.autoComma("336"))
        assertEquals("33,69", Money.autoComma("3369"))
        // Keys pressed on top of the current text: a digit appended, a comma or dot ignored, backspace.
        assertEquals("336,95", Money.autoComma("33,695"))
        assertEquals("33,69", Money.autoComma("33,69,"))
        assertEquals("3,36", Money.autoComma("33,6"))
        assertEquals("0,03", Money.autoComma("0,3"))
        assertEquals("", Money.autoComma("0,0"))
        assertEquals("", Money.autoComma(""))
        // Editing keeps the stored amount: "12,50" stays 12,50.
        assertEquals("12,50", Money.autoComma(Money.toInput("12.5")))
        assertEquals(BigDecimal("33.69"), Money.parseInput(Money.autoComma("3369")))
    }

    @Test fun formatsThePortugueseWay() {
        assertEquals("1 234,56 €", Money.format(BigDecimal("1234.56")))
        assertEquals("−3,49 €", Money.format("-3.49"))
        assertEquals("+10,00 €", Money.format(BigDecimal("10"), signed = true))
        assertEquals("12.50", Money.toApi(BigDecimal("12.5")))
        assertEquals("3,49", Money.toInput("-3.490000000000"))
    }
}

class AppLogTest {
    @Test fun masksTokens() {
        val jwt = "eyJ0eXAiOiJKV1QiLCJhbGciOiJSUzI1NiJ9.eyJhdWQiOiIxIiwianRpIjoiYWJjIn0.c2lnbmF0dXJlc2lnbmF0dXJl"
        val masked = AppLog.mask("Authorization: Bearer $jwt token=xyz789 \"password\": \"segredo\"")
        assertFalse(masked.contains(jwt))
        assertFalse(masked.contains("xyz789"))
        assertFalse(masked.contains("segredo"))
        assertTrue(masked.contains("***"))
        assertEquals("GET /accounts -> 200 em 79 ms", AppLog.mask("GET /accounts -> 200 em 79 ms"))
    }

    @Test fun masksPrivateData() {
        val masked = AppLog.mask("demo@exemplo.pt pagou 1.234,56 € e 33,69 e -12.50 em http://10.0.0.5:8123/api e 10.0.0.2:8080")
        listOf("demo@exemplo.pt", "1.234,56", "33,69", "12.50", "10.0.0.5", "8123", "10.0.0.2").forEach {
            assertFalse("$it ficou no registo: $masked", masked.contains(it))
        }
        // Versions, times and counts stay readable.
        assertEquals("Firefly III 6.7.15, 8 pedidos em 120 ms, Android 17 (API 37)", AppLog.mask("Firefly III 6.7.15, 8 pedidos em 120 ms, Android 17 (API 37)"))
    }

    @Test fun pathsLoseIdsAndNames() {
        val api = FireflyApi("http://localhost", "t")
        assertEquals("/tags/*/transactions", api.logPath("tags/Férias no Algarve/transactions"))
        assertEquals("/accounts/*", api.logPath("accounts/12"))
        assertEquals("/budgets/*/limits/*", api.logPath("budgets/3/limits/7"))
        assertEquals("/summary/basic", api.logPath("summary/basic"))
        assertEquals("/insight/expense/no-category", api.logPath("insight/expense/no-category"))
    }
}

class SessionTest {
    @Test fun normalizesAddresses() {
        assertEquals("http://10.0.0.5:8123", Session.normalizeUrl("10.0.0.5:8123/"))
        assertEquals("https://firefly.example.com", Session.normalizeUrl("firefly.example.com"))
        assertEquals("http://nas.local:8123", Session.normalizeUrl("nas.local:8123"))
        assertEquals("https://f.example.com", Session.normalizeUrl("https://f.example.com/api/v1"))
        assertNull(Session.normalizeUrl("ftp://x"))
        assertNull(Session.normalizeUrl("  "))
    }
}

class ApiErrorTest {
    private val api = FireflyApi("http://localhost", "t")

    @Test fun readsValidationErrors() {
        val body = """{"message":"The given data was invalid.","errors":{"transactions.0.amount":["O valor tem de ser maior que zero."]}}"""
        assertEquals("O valor tem de ser maior que zero.", api.errorMessage(422, body))
        assertEquals("Erro do servidor (500).", api.errorMessage(500, "<html>"))
        assertTrue(api.errorMessage(401, "").contains("token"))
    }

    @Test fun emptyFieldsBecomeNone() {
        val body = TransactionBody.build("withdrawal", "2026-12-09T10:00:00+00:00", "3.49", "Hevy", "1", null, null, "Hevy", null, null, null, emptyList(), "")
        val split = body["transactions"].toString()
        assertTrue(split.contains("\"category_name\":null"))
        assertTrue(split.contains("\"budget_id\":\"0\""))
        assertTrue(split.contains("\"bill_id\":\"0\""))
        assertTrue(split.contains("\"notes\":null"))
        assertTrue(split.contains("\"destination_name\":\"Hevy\""))
    }
}
