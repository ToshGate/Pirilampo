package pt.pirilampo.app

import android.content.Intent
import android.os.Bundle
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import pt.pirilampo.app.data.AppLock
import pt.pirilampo.app.ui.screens.LockScreen
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import kotlinx.coroutines.flow.MutableStateFlow
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.ui.AppNav
import pt.pirilampo.app.ui.screens.LoginScreen
import pt.pirilampo.app.ui.theme.PirilampoTheme

/** FragmentActivity because the fingerprint prompt needs one. */
class MainActivity : FragmentActivity() {
    /** Set by the "Nova despesa" launcher shortcut; the navigation opens the form once and clears it. */
    val newExpenseRequest = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handle(intent)
        // With the lock on, the recent-apps preview doesn't show the balances (screenshots still work).
        lifecycleScope.launch {
            AppLock.settings.collect { if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!it.enabled) }
        }
        setContent {
            val theme by Session.theme.collectAsState()
            val api by Session.api.collectAsState()
            val locked by AppLock.locked.collectAsState()
            PirilampoTheme(theme) {
                if (api == null) {
                    LoginScreen()
                } else {
                    // The app stays composed under the lock (keeps its place), hidden from touch and accessibility.
                    Box(Modifier.fillMaxSize()) {
                        Box(if (locked) Modifier.fillMaxSize().clearAndSetSemantics {} else Modifier.fillMaxSize()) { AppNav(newExpenseRequest) }
                        if (locked) LockScreen()
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        if (intent?.action == "pt.pirilampo.app.NEW_EXPENSE") newExpenseRequest.value = true
    }
}
