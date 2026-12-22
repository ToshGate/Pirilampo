package pt.pirilampo.app.ui

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import pt.pirilampo.app.ui.components.TIcon
import pt.pirilampo.app.ui.components.Ti
import pt.pirilampo.app.ui.screens.AccountFormScreen
import pt.pirilampo.app.ui.screens.AccountScreen
import pt.pirilampo.app.ui.screens.AccountsScreen
import pt.pirilampo.app.ui.screens.BillsScreen
import pt.pirilampo.app.ui.screens.BudgetsScreen
import pt.pirilampo.app.ui.screens.CategoriesScreen
import pt.pirilampo.app.ui.screens.DashboardScreen
import pt.pirilampo.app.ui.screens.LogScreen
import pt.pirilampo.app.ui.screens.ConnectionScreen
import pt.pirilampo.app.ui.screens.PinSetupScreen
import pt.pirilampo.app.ui.screens.MoreScreen
import pt.pirilampo.app.ui.screens.PiggyBanksScreen
import pt.pirilampo.app.ui.screens.SettingsScreen
import pt.pirilampo.app.ui.screens.TagsScreen
import pt.pirilampo.app.ui.screens.TransactionDetailScreen
import pt.pirilampo.app.ui.screens.TransactionFormScreen
import pt.pirilampo.app.ui.screens.TransactionsOfScreen
import pt.pirilampo.app.ui.screens.TransactionsScreen

/** Every place the app can go. */
object Routes {
    const val DASHBOARD = "dashboard"
    const val TRANSACTIONS = "transactions"
    const val ACCOUNTS = "accounts"
    const val MORE = "more"
    const val CATEGORIES = "categories"
    const val TAGS = "tags"
    const val BUDGETS = "budgets"
    const val BILLS = "bills"
    const val PIGGIES = "piggies"
    const val SETTINGS = "settings"
    const val LOG = "log"

    private fun e(s: String) = Uri.encode(s)
    fun tx(id: String) = "tx/$id"
    fun newTx(type: String = "withdrawal", accountId: String? = null) = "txform?type=$type" + (accountId?.let { "&account=$it" } ?: "")
    fun editTx(id: String) = "txform?id=$id"
    fun account(id: String) = "account/$id"
    fun newAccount(type: String) = "accountform?type=$type"
    fun editAccount(id: String) = "accountform?id=$id"
    /** Transactions of a category, tag, budget or subscription. */
    fun of(kind: String, id: String, title: String) = "of/$kind/${e(id)}?title=${e(title)}"
}

private data class Tab(val route: String, val label: String, @DrawableRes val icon: Int)

private val tabs = listOf(
    Tab(Routes.DASHBOARD, "Painel", Ti.dashboard),
    Tab(Routes.TRANSACTIONS, "Movimentos", Ti.transactions),
    Tab(Routes.ACCOUNTS, "Contas", Ti.wallet),
    Tab(Routes.MORE, "Mais", Ti.grid),
)

/** Leaves the screen after a server call: navigation must run on the main thread. */
suspend fun NavController.popAfterSave() = withContext(Dispatchers.Main.immediate) { popBackStack() }

/**
 * Switches to a bottom-bar tab. Every link that leads to a tab screen must use this, not navigate():
 * a plain navigate() stacks the tab on top of the current one and the "Painel" button then
 * restores that stack instead of going home.
 */
fun NavController.goTab(route: String) {
    if (route == Routes.DASHBOARD) {
        // Home is the start of the graph: always go back to it, whatever is on top.
        if (!popBackStack(Routes.DASHBOARD, inclusive = false)) navigate(Routes.DASHBOARD)
        return
    }
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun AppNav(newExpenseRequest: MutableStateFlow<Boolean>) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = tabs.any { it.route == route }

    val shortcut by newExpenseRequest.collectAsState()
    LaunchedEffect(shortcut) {
        if (shortcut) {
            newExpenseRequest.value = false
            nav.navigate(Routes.newTx())
        }
    }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { nav.goTab(tab.route) },
                            icon = { TIcon(tab.icon) },
                            label = { Text(tab.label) },
                            colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                        )
                    }
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        NavHost(
            nav, startDestination = Routes.DASHBOARD, modifier = Modifier.padding(bottom = padding.calculateBottomPadding())
                .consumeWindowInsets(PaddingValues(bottom = padding.calculateBottomPadding())),
            enterTransition = { fadeIn() }, exitTransition = { fadeOut() },
        ) {
            composable(Routes.DASHBOARD) { DashboardScreen(nav) }
            composable(Routes.TRANSACTIONS) { TransactionsScreen(nav) }
            composable(Routes.ACCOUNTS) { AccountsScreen(nav) }
            composable(Routes.MORE) { MoreScreen(nav) }
            composable(Routes.CATEGORIES) { CategoriesScreen(nav) }
            composable(Routes.TAGS) { TagsScreen(nav) }
            composable(Routes.BUDGETS) { BudgetsScreen(nav) }
            composable(Routes.BILLS) { BillsScreen(nav) }
            composable(Routes.PIGGIES) { PiggyBanksScreen(nav) }
            composable(Routes.SETTINGS) { SettingsScreen(nav) }
            composable(Routes.LOG) { LogScreen(nav) }
            composable("connection") { ConnectionScreen(nav) }
            composable("pin/{mode}") { PinSetupScreen(nav, it.arguments?.getString("mode") ?: "set") }
            composable("tx/{id}") { TransactionDetailScreen(nav, it.arguments?.getString("id")!!) }
            composable(
                "txform?id={id}&type={type}&account={account}",
                arguments = listOf(
                    navArgument("id") { type = NavType.StringType; nullable = true },
                    navArgument("type") { type = NavType.StringType; defaultValue = "withdrawal" },
                    navArgument("account") { type = NavType.StringType; nullable = true },
                ),
            ) {
                TransactionFormScreen(nav, it.arguments?.getString("id"), it.arguments?.getString("type") ?: "withdrawal", it.arguments?.getString("account"))
            }
            composable("account/{id}") { AccountScreen(nav, it.arguments?.getString("id")!!) }
            composable(
                "accountform?id={id}&type={type}",
                arguments = listOf(
                    navArgument("id") { type = NavType.StringType; nullable = true },
                    navArgument("type") { type = NavType.StringType; defaultValue = "asset" },
                ),
            ) { AccountFormScreen(nav, it.arguments?.getString("id"), it.arguments?.getString("type") ?: "asset") }
            composable(
                "of/{kind}/{id}?title={title}",
                arguments = listOf(navArgument("title") { type = NavType.StringType; defaultValue = "" }),
            ) {
                TransactionsOfScreen(nav, it.arguments?.getString("kind")!!, it.arguments?.getString("id")!!, it.arguments?.getString("title") ?: "")
            }
        }
    }
}
