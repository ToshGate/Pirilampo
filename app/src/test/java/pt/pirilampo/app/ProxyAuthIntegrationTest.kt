package pt.pirilampo.app

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import pt.pirilampo.app.data.ApiException
import pt.pirilampo.app.data.FireflyApi
import pt.pirilampo.app.data.ProxyAuth

/**
 * The app behind a proxy like Cloudflare Access (scripts/fake_access.py in front of a real Firefly III):
 * PROXY_URL answers 401 without the service token, PROXY_REDIRECT_URL redirects to a login page.
 */
class ProxyAuthIntegrationTest {
    private lateinit var token: String
    private lateinit var proxyUrl: String
    private lateinit var redirectUrl: String
    private val cloudflare = ProxyAuth(mode = ProxyAuth.CLOUDFLARE, cfClientId = "pirilampo.access", cfClientSecret = "segredo-teste")

    @Before fun setUp() {
        token = System.getenv("FIREFLY_TOKEN").orEmpty()
        proxyUrl = System.getenv("PROXY_URL").orEmpty()
        redirectUrl = System.getenv("PROXY_REDIRECT_URL").orEmpty()
        assumeTrue("PROXY_URL/FIREFLY_TOKEN not set", token.isNotBlank() && proxyUrl.isNotBlank())
    }

    private fun failure(block: suspend () -> Unit): ApiException =
        runCatching { runBlocking { block() } }.exceptionOrNull() as? ApiException ?: throw AssertionError("devia ter falhado com ApiException")

    @Test fun cloudflareServiceTokenGetsThrough() = runBlocking {
        val api = FireflyApi(proxyUrl, token, cloudflare)
        assertEquals("6.7.15", api.about().version)
        assertTrue(api.accounts("asset").isNotEmpty())
        // Writing works too (the Firefly token still travels in Authorization).
        val created = api.saveCategory(null, "Proxy ${System.currentTimeMillis() % 100000}")
        api.deleteCategory(created.id)
    }

    @Test fun customHeaderGetsThrough() = runBlocking {
        val api = FireflyApi(proxyUrl, token, ProxyAuth(mode = ProxyAuth.HEADERS, headers = listOf(ProxyAuth.Header("X-Pirilampo-Key", "chave-teste"))))
        assertEquals("6.7.15", api.about().version)
    }

    @Test fun refusedByAccessIsExplained() {
        // Without credentials: tells the user a proxy is in the way.
        val none = failure { FireflyApi(proxyUrl, token).about() }
        assertEquals(401, none.code)
        assertTrue(none.message, none.message.contains("proxy"))
        // Wrong secret: names Cloudflare Access, not the Firefly token.
        val wrong = failure { FireflyApi(proxyUrl, token, cloudflare.copy(cfClientSecret = "errado")).about() }
        assertTrue(wrong.message, wrong.message.contains("Cloudflare Access"))
        assertTrue(!wrong.message.contains("token (401)"))
    }

    @Test fun redirectToTheLoginPageIsExplained() {
        assumeTrue(redirectUrl.isNotBlank())
        val e = failure { FireflyApi(redirectUrl, token, cloudflare.copy(cfClientSecret = "errado")).about() }
        assertTrue(e.message, e.message.contains("Cloudflare Access"))
        // With the right token the redirect never happens.
        runBlocking { assertEquals("6.7.15", FireflyApi(redirectUrl, token, cloudflare).about().version) }
    }

    @Test fun badFireflyTokenBehindAGoodProxyBlamesTheFireflyToken() {
        val e = failure { FireflyApi(proxyUrl, "token-errado", cloudflare).about() }
        assertEquals(401, e.code)
        assertTrue(e.message, e.message.contains("recusou o token"))
    }

    @Test fun validation() {
        assertNull(cloudflare.problem())
        assertTrue(ProxyAuth(mode = ProxyAuth.CLOUDFLARE, cfClientId = "x").problem()!!.contains("Client Secret"))
        assertTrue(ProxyAuth(mode = ProxyAuth.HEADERS, headers = listOf(ProxyAuth.Header("Authorization", "x"))).problem()!!.contains("Authorization"))
        assertTrue(ProxyAuth(mode = ProxyAuth.HEADERS, headers = listOf(ProxyAuth.Header("Mau nome", "x"))).problem() != null)
        assertEquals(emptyList<Pair<String, String>>(), ProxyAuth(mode = ProxyAuth.CLOUDFLARE).requestHeaders())
    }
}
