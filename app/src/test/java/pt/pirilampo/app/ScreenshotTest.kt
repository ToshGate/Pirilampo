package pt.pirilampo.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.data.ThemeMode

/**
 * Draws the real screens against a real Firefly III (FIREFLY_URL + FIREFLY_TOKEN) and saves PNGs in build/shots.
 * Not a regression test: it is how the screens were checked without an emulator.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private val url = System.getenv("FIREFLY_URL").orEmpty()
    private val token = System.getenv("FIREFLY_TOKEN").orEmpty()

    private fun shot(name: String) = captureScreenRoboImage("build/shots/$name.png")

    private fun waitText(text: String, timeout: Long = 30_000) =
        rule.waitUntil(timeout) { rule.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }

    private fun signIn(theme: ThemeMode = ThemeMode.LIGHT) {
        assumeTrue(url.isNotBlank() && token.isNotBlank())
        Session.setTheme(theme)
        rule.runOnUiThread { Session.signIn(url, token, "demo@exemplo.pt", "6.7.15") }
    }

    @Test fun login() {
        Session.setTheme(ThemeMode.LIGHT)
        rule.runOnUiThread { Session.signOut() }
        waitText("Ligar ao Firefly III")
        rule.onNodeWithText("Ver").performClick()
        rule.waitForIdle()
        shot("01-login")
    }

    @Test fun mainScreens() {
        signIn()
        waitText("Saldo atual das contas"); waitText("Ver todas"); Thread.sleep(1500)
        rule.waitForIdle(); shot("02-painel")

        rule.onNodeWithText("Movimentos").performClick()
        waitText("Receitas"); waitText("Compras do mês")
        rule.waitForIdle(); shot("03-movimentos")

        rule.onNodeWithText("Contas").performClick()
        waitText("Conta conjunta")
        rule.waitForIdle(); shot("04-contas")

        rule.onNodeWithText("Mais").performClick()
        waitText("Mealheiros")
        rule.onNodeWithText("Orçamentos").performClick()
        waitText("Gasto em orçamentos")
        rule.waitForIdle(); shot("05-orcamentos")
    }

    @Test fun expenseWithNewCategoryAndTag() {
        signIn()
        waitText("Saldo atual das contas")
        rule.onAllNodesWithText("Despesa").onFirst().performClick()
        waitText("Pago com"); waitText("Activobank")
        rule.onNodeWithText("Sem categoria").performClick()
        waitText("Procurar ou criar")
        val cat = "Ginásio " + (System.currentTimeMillis() % 1000)
        rule.onNode(hasText("Procurar ou criar…")).performTextInput(cat)
        waitText("Criar categoria «$cat»")
        rule.waitForIdle(); shot("06-criar-categoria")

        rule.onNodeWithText("Criar categoria «$cat»").performClick()
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("Criar categoria", substring = true)).fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithText("Adicionar").performClick()
        waitText("Procurar ou criar")
        rule.onNode(hasText("Procurar ou criar…")).performTextInput("crossfit$cat".takeLast(11))
        waitText("Criar etiqueta")
        rule.onNode(hasText("Criar etiqueta", substring = true)).performClick()
        waitText("Concluído")
        rule.waitForIdle(); shot("07-etiquetas")
        rule.onNodeWithText("Concluído").performClick()
        rule.onNode(hasText("0,00")).performTextInput("3")
        rule.onNode(hasText("0,03")).performTextInput("3")
        rule.onNode(hasText("0,33")).performTextInput("6")
        rule.onNode(hasText("3,36")).performTextInput("9")
        waitText("33,69")
        rule.onNode(hasText("33,69")).performTextInput(",")
        rule.onNode(hasText("33,69")).performTextInput("5")
        waitText("336,95")
        rule.waitForIdle(); shot("08-formulario")
    }

    private fun systemBack() = rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }

    @Test fun leavingAFilledFormAsksFirst() {
        signIn()
        waitText("Saldo atual das contas")

        // Nothing typed: back leaves straight away.
        rule.onAllNodesWithText("Despesa").onFirst().performClick()
        waitText("Pago com"); waitText("Activobank")
        systemBack()
        waitText("Saldo atual das contas")

        // Amount typed: system back asks; "Continuar a editar" keeps the form.
        rule.onAllNodesWithText("Despesa").onFirst().performClick()
        waitText("Pago com"); waitText("Activobank")
        rule.onNode(hasText("0,00")).performTextInput("1250")
        waitText("12,50")
        systemBack()
        waitText("Descartar este registo?")
        rule.waitForIdle(); shot("10-confirmar-saida")
        rule.onNodeWithText("Continuar a editar").performClick()
        waitText("12,50")

        // The arrow in the top bar asks too; "Descartar" leaves.
        rule.onNodeWithContentDescription("Voltar").performClick()
        waitText("Descartar este registo?")
        rule.onNodeWithText("Descartar").performClick()
        waitText("Saldo atual das contas")
    }

    private fun waitEdit() = rule.waitUntil(20_000) {
        rule.onAllNodes(androidx.compose.ui.test.hasContentDescription("Editar")).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun editingAsksOnlyWhenSomethingChanged() {
        signIn()
        waitText("Saldo atual das contas")
        rule.onNodeWithText("Movimentos").performClick()
        waitText("Compras do mês")
        rule.onNodeWithText("Compras do mês").performClick()
        waitEdit()
        rule.onNodeWithContentDescription("Editar").performClick()
        waitText("Editar movimento"); waitText("82,30")

        // Opened but not changed: leaves without asking.
        systemBack()
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("Editar movimento")).fetchSemanticsNodes().isEmpty() }
        assert(rule.onAllNodes(hasText("Descartar", substring = true)).fetchSemanticsNodes().isEmpty())

        // Changed: asks.
        waitEdit()
        rule.onNodeWithContentDescription("Editar").performClick()
        waitText("Editar movimento"); waitText("82,30")
        rule.onNode(hasText("82,30")).performTextInput("1")
        waitText("823,01")
        systemBack()
        waitText("Descartar as alterações?")
        rule.waitForIdle(); shot("11-confirmar-edicao")
        rule.onNodeWithText("Descartar").performClick()
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("Editar movimento")).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun listKeepsItsPositionAfterOpeningATransaction() {
        signIn()
        waitText("Saldo atual das contas")
        rule.onNodeWithText("Movimentos").performClick()
        waitText("Compras do mês")
        rule.onNode(androidx.compose.ui.test.hasScrollAction()).performScrollToNode(hasText("Pagamento do cartão"))
        rule.waitForIdle()
        // Scrolled down: the filter chips at the top are no longer on screen.
        assert(rule.onAllNodes(hasText("Todos")).fetchSemanticsNodes().isEmpty())
        rule.onNodeWithText("Pagamento do cartão").performClick()
        waitEdit()
        systemBack()
        waitText("Pagamento do cartão")
        rule.waitForIdle()
        rule.onNodeWithText("Pagamento do cartão").assertIsDisplayed()
        assert(rule.onAllNodes(hasText("Todos")).fetchSemanticsNodes().isEmpty()) { "a lista voltou ao topo" }
        shot("12-lista-mantem-posicao")
    }

    private fun tab(label: String) =
        rule.onNode(hasText(label) and androidx.compose.ui.test.hasClickAction() and androidx.compose.ui.test.isSelectable()).performClick()

    @Test fun painelAlwaysGoesHome() {
        signIn()
        waitText("Saldo atual das contas")

        // Dashboard "Ver todas" -> Contas, then the Painel button.
        rule.onNodeWithText("Ver todas").performClick()
        waitText("As minhas")
        tab("Painel")
        waitText("Saldo atual das contas")

        // Dashboard "Ver todos" -> Movimentos, then Painel.
        rule.onAllNodes(androidx.compose.ui.test.hasScrollToIndexAction()).onFirst().performScrollToNode(hasText("Ver todos"))
        rule.onNodeWithText("Ver todos").performClick()
        waitText("Receitas"); waitText("Saldo")
        tab("Painel")
        // Back on the dashboard where it was left (scrolled down to "Últimos movimentos").
        waitText("Últimos movimentos")

        // A screen deeper inside another tab: Mais -> Orçamentos, then Painel.
        tab("Mais")
        rule.onNodeWithText("Orçamentos").performClick()
        waitText("Gasto em orçamentos")
        systemBack()
        waitText("Mealheiros")
        tab("Painel")
        waitText("Últimos movimentos")

        // And the tabs still work afterwards.
        tab("Contas")
        waitText("As minhas")
    }

    @Test fun privateDataStaysOutOfTheLog() {
        signIn()
        pt.pirilampo.app.util.AppLog.enabled = true
        pt.pirilampo.app.util.AppLog.clear()
        Thread.sleep(300)
        val n = System.currentTimeMillis() % 100000
        val category = "Categoria Secreta $n"
        val tag = "etiquetasecreta$n"
        val payee = "Loja Secreta $n"
        waitText("Saldo atual das contas")
        rule.onAllNodesWithText("Despesa").onFirst().performClick()
        waitText("Pago com"); waitText("Activobank")
        rule.onNode(hasText("0,00")).performTextInput("4217")
        waitText("42,17")
        rule.onNode(hasText("Pago a")).performTextInput(payee)
        rule.onNodeWithText("Sem categoria").performClick()
        rule.onNode(hasText("Procurar ou criar…")).performTextInput(category)
        rule.onNodeWithText("Criar categoria «$category»").performClick()
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("Criar categoria", substring = true)).fetchSemanticsNodes().isEmpty() }
        rule.onNodeWithText("Adicionar").performClick()
        rule.onNode(hasText("Procurar ou criar…")).performTextInput(tag)
        rule.onNodeWithText("Criar etiqueta «$tag»").performClick()
        waitText("Concluído")
        rule.onNodeWithText("Concluído").performClick()
        // «Concluído» waits for the tag being created; the sheet closes only after it is on the expense.
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("Concluído")).fetchSemanticsNodes().isEmpty() }
        waitText(tag)
        rule.onNodeWithText("Guardar").performClick()
        // Saved: back on the dashboard; open it from Movimentos and then its tag (the tag name goes in the URL).
        rule.waitUntil(20_000) { rule.onAllNodes(hasText("Novo movimento")).fetchSemanticsNodes().isEmpty() }
        tab("Movimentos")
        waitText(payee)
        rule.onNode(hasText(payee) and androidx.compose.ui.test.hasClickAction()).performClick()
        waitEdit()
        waitText("Movimento")
        Thread.sleep(500); rule.waitForIdle(); shot("13-detalhe-privacidade")
        rule.onAllNodes(androidx.compose.ui.test.hasScrollToIndexAction()).onFirst().performScrollToNode(hasText(tag))
        rule.onNodeWithText(tag).performClick()
        waitText("Etiqueta")
        Thread.sleep(1500) // the log is written in the background
        val log = pt.pirilampo.app.util.AppLog.readAll()
        println(log.lines().filter { it.isNotBlank() }.takeLast(30).joinToString("\n"))
        assert(log.contains("POST /transactions")) { "o registo devia ter os pedidos" }
        listOf(category, tag, payee, "42,17", "42.17", "demo@exemplo.pt", "localhost:8080", token.take(20)).forEach {
            assert(!log.contains(it)) { "«$it» apareceu no registo" }
        }
    }

    private fun typePin(pin: String) {
        pin.forEach { rule.onNodeWithText(it.toString()).performClick() }
        Thread.sleep(400) // the code check runs in the background
        rule.waitForIdle()
    }

    private fun turnOnLock(pin: String) {
        rule.onNodeWithContentDescription("Definições").performClick()
        waitText("Segurança")
        rule.onNodeWithText("Bloquear com código").performClick()
        waitText("Escolhe um código de 6 algarismos")
        typePin("111111")
        waitText("fácil de adivinhar")
        typePin(pin)
        waitText("Confirma o código")
        typePin("999999")
        waitText("não coincidem")
        typePin(pin); waitText("Confirma o código"); typePin(pin)
        // The phone has a fingerprint: the app offers to use it too.
        waitText("Usar também a impressão digital?")
        rule.waitForIdle(); shot("14a-oferta-impressao-digital")
        rule.onNodeWithText("Agora não").performClick()
        waitText("Alterar código")
    }

    private fun goAwayAndBack() = rule.runOnUiThread { pt.pirilampo.app.data.AppLock.onBackground(); pt.pirilampo.app.data.AppLock.onForeground() }

    @Test fun lockWithCode() {
        signIn()
        rule.runOnUiThread { pt.pirilampo.app.data.AppLock.disable() }
        waitText("Saldo atual das contas")
        turnOnLock("246810")
        rule.waitForIdle(); shot("14-seguranca")

        goAwayAndBack()
        waitText("Introduz o código")
        // The app underneath is hidden from touch and accessibility.
        assert(rule.onAllNodes(hasText("Segurança")).fetchSemanticsNodes().isEmpty())
        rule.waitForIdle(); shot("15-bloqueio")
        typePin("135790")
        waitText("Restam 4 tentativas")
        rule.waitForIdle(); shot("16-codigo-errado")
        typePin("246810")
        waitText("Segurança")

        // Change the code: needs the current one first.
        rule.onNodeWithText("Alterar código").performClick()
        waitText("Introduz o código atual")
        typePin("246810"); waitText("Escolhe o código novo")
        typePin("135792"); waitText("Confirma o código"); typePin("135792")
        waitText("Alterar código")
        goAwayAndBack(); waitText("Introduz o código")
        typePin("135792"); waitText("Segurança")

        // Turn it off: also needs the code.
        rule.onNodeWithText("Bloquear com código").performClick()
        waitText("Introduz o código atual")
        typePin("135792")
        rule.waitUntil(10_000) { rule.onAllNodes(hasText("Alterar código")).fetchSemanticsNodes().isEmpty() }
        goAwayAndBack(); rule.waitForIdle()
        assert(rule.onAllNodes(hasText("Introduz o código")).fetchSemanticsNodes().isEmpty()) { "bloqueou depois de desativado" }
    }

    @Test fun lockScreenWithFingerprintAndPrivacy() {
        signIn()
        rule.runOnUiThread { pt.pirilampo.app.data.AppLock.disable(); if (pt.pirilampo.app.data.Session.hideAmounts.value) pt.pirilampo.app.data.Session.toggleHideAmounts() }
        waitText("Saldo atual das contas")
        turnOnLock("246810")
        rule.runOnUiThread { pt.pirilampo.app.data.AppLock.setBiometric(true) }
        goAwayAndBack()
        waitText("Introduz o código")
        Thread.sleep(800); rule.waitForIdle()
        // No fingerprint prompt on its own: the code screen stays, with the fingerprint key on the pad.
        val before = pt.pirilampo.app.ui.screens.Biometric.promptsShown
        Thread.sleep(800); rule.waitForIdle()
        assert(pt.pirilampo.app.ui.screens.Biometric.promptsShown == before) { "a impressão digital foi pedida sozinha" }
        rule.onNodeWithContentDescription("Usar impressão digital").assertIsDisplayed()
        // Only the key opens it.
        rule.onNodeWithContentDescription("Usar impressão digital").performClick()
        rule.waitForIdle()
        assert(pt.pirilampo.app.ui.screens.Biometric.promptsShown == before + 1) { "a tecla não abriu a impressão digital" }
        // Privacy: hide the amounts before unlocking.
        rule.onNodeWithText("Modo de privacidade").performClick()
        rule.waitUntil(5_000) { pt.pirilampo.app.data.Session.hideAmounts.value }
        rule.onNode(hasText("Modo de privacidade") and androidx.compose.ui.test.isSelected()).assertIsDisplayed()
        rule.waitForIdle(); shot("18-bloqueio-privacidade")
        typePin("246810")
        rule.onNodeWithContentDescription("Voltar").performClick()
        waitText("Saldo atual das contas")
        waitText("•••")
        assert(pt.pirilampo.app.data.Session.hideAmounts.value)
        rule.runOnUiThread { pt.pirilampo.app.data.Session.toggleHideAmounts() }
    }

    @Test fun tooManyWrongCodesMakeYouWait() {
        signIn()
        rule.runOnUiThread { pt.pirilampo.app.data.AppLock.disable() }
        waitText("Saldo atual das contas")
        turnOnLock("246810")
        goAwayAndBack(); waitText("Introduz o código")
        repeat(5) { typePin("135790") }
        waitText("Demasiadas tentativas")
        rule.waitForIdle(); shot("17-espera")
        // The right code is not accepted while waiting (keys are off).
        typePin("246810")
        assert(rule.onAllNodes(hasText("Introduz o código")).fetchSemanticsNodes().isNotEmpty())
    }

    @Test fun forgotTheCodeSignsOut() {
        signIn()
        rule.runOnUiThread { pt.pirilampo.app.data.AppLock.disable() }
        waitText("Saldo atual das contas")
        turnOnLock("246810")
        goAwayAndBack(); waitText("Introduz o código")
        rule.onNodeWithText("Esqueci-me do código").performClick()
        waitText("Esqueceste-te do código?")
        rule.onNodeWithText("Terminar sessão").performClick()
        waitText("Ligar ao Firefly III")
        assert(!pt.pirilampo.app.data.AppLock.settings.value.enabled)
    }

    private val proxyUrl = System.getenv("PROXY_URL").orEmpty()

    @Test fun signInThroughCloudflareAccess() {
        assumeTrue(proxyUrl.isNotBlank() && token.isNotBlank())
        Session.setTheme(ThemeMode.LIGHT)
        rule.runOnUiThread { Session.signOut() }
        waitText("Ligar ao Firefly III")
        rule.onNode(hasText("Endereço", substring = true).and(androidx.compose.ui.test.hasSetTextAction())).performTextInput(proxyUrl)
        rule.onNode(hasText("Token", substring = true).and(androidx.compose.ui.test.hasSetTextAction())).performTextInput(token)
        rule.onNodeWithText("Autenticação do proxy (opcional)").performClick()
        rule.onNodeWithText("Cloudflare").performClick()
        rule.onNode(hasText("Client ID").and(androidx.compose.ui.test.hasSetTextAction())).performTextInput("pirilampo.access")
        // First a wrong secret: the error must point at Access, not at the Firefly token.
        rule.onNode(hasText("Client Secret").and(androidx.compose.ui.test.hasSetTextAction())).performTextInput("errado")
        rule.waitForIdle(); shot("20-login-proxy")
        rule.onNodeWithText("Ligar").performClick()
        waitText("Cloudflare Access recusou")
        rule.waitForIdle(); shot("21-login-proxy-recusado")
        rule.onNode(hasText("Client Secret").and(androidx.compose.ui.test.hasSetTextAction())).performTextReplacement("segredo-teste")
        rule.onNodeWithText("Ligar").performClick()
        waitText("Saldo atual das contas")
        check(Session.proxy.mode == pt.pirilampo.app.data.ProxyAuth.CLOUDFLARE)
        // Settings → Ligação ao servidor shows it, and the secret stays hidden.
        rule.onNodeWithText("Mais").performClick()
        waitText("Definições"); rule.onNodeWithText("Definições").performClick()
        waitText("Aspeto")
        rule.onNode(androidx.compose.ui.test.hasScrollAction()).performScrollToNode(hasText("Proxy: Cloudflare Access", substring = true))
        rule.waitForIdle(); shot("22-definicoes-ligacao")
        rule.onNodeWithText("Proxy: Cloudflare Access", substring = true).performClick()
        waitText("Testar e guardar")
        rule.waitForIdle(); shot("23-ligacao-ao-servidor")
        // Turning the proxy off must fail the test and keep the working settings.
        rule.onNodeWithText("Nenhuma").performClick()
        rule.onNodeWithText("Testar e guardar").performClick()
        waitText("bloqueado antes de chegar")
        rule.waitForIdle(); shot("24-ligacao-sem-proxy-falha")
        check(Session.proxy.mode == pt.pirilampo.app.data.ProxyAuth.CLOUDFLARE)
        // The diagnostic log never holds the service token.
        val log = pt.pirilampo.app.util.AppLog.readAll()
        check("segredo-teste" !in log && "errado" !in log && "pirilampo.access" !in log) { "segredo do proxy no registo" }
        check("Cloudflare Access" in log)
        rule.runOnUiThread { Session.signOut() }
    }

    @Test fun othersOnTheDashboardOpensOnlyTheOthers() {
        signIn()
        waitText("Saldo atual das contas"); waitText("Ver todas"); Thread.sleep(1000)
        rule.onAllNodes(androidx.compose.ui.test.hasScrollToIndexAction()).onFirst().performScrollToNode(hasText("Outras"))
        rule.waitForIdle(); shot("25a-painel-outras")
        rule.onNode(hasText("Outras") and androidx.compose.ui.test.hasClickAction()).performClick()
        waitText("Outras categorias e sem categoria")
        waitText(" de dezembro")
        Thread.sleep(500); rule.waitForIdle(); shot("25b-outras")
        // «Casa» is the biggest category, so it has its own slice and is not in «Outras».
        check(rule.onAllNodes(hasText("Renda")).fetchSemanticsNodes().isEmpty()) { "Casa não devia aparecer em Outras" }
    }

    @Test fun darkDashboard() {
        signIn(ThemeMode.DARK)
        waitText("Saldo atual das contas"); waitText("Ver todas"); Thread.sleep(1500)
        rule.waitForIdle(); shot("09-painel-escuro")
    }
}
