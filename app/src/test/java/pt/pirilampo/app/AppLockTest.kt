package pt.pirilampo.app

import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import pt.pirilampo.app.data.AppLock

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppLockTest {
    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Before fun setUp() {
        AppLock.init(context)
        AppLock.disable()
    }

    @Test fun codeIsStoredOnlyAsAHash() {
        AppLock.setPin("246810")
        val stored = context.getSharedPreferences("pirilampo_lock", 0).all.values.joinToString()
        assertFalse("o código ficou guardado em claro", stored.contains("246810"))
        assertEquals(AppLock.Check.Ok, AppLock.check("246810"))
        assertTrue(AppLock.check("135790") is AppLock.Check.Wrong)
        assertTrue(AppLock.settings.value.enabled)
    }

    @Test fun waitsGrowAfterFiveWrongCodes() {
        assertEquals(0L, AppLock.waitFor(4))
        assertEquals(30_000L, AppLock.waitFor(5))
        assertEquals(60_000L, AppLock.waitFor(6))
        assertEquals(900_000L, AppLock.waitFor(20))

        AppLock.setPin("246810")
        repeat(4) { i -> assertEquals(AppLock.Check.Wrong(4 - i, 0), AppLock.check("000001")) }
        val fifth = AppLock.check("000001") as AppLock.Check.Wrong
        assertEquals(30_000L, fifth.waitMs)
        // While waiting, even the right code is refused...
        assertTrue(AppLock.check("246810") is AppLock.Check.Wait)
        // ...and the wait survives the app being restarted.
        AppLock.init(context)
        assertTrue(AppLock.waitRemainingMs() > 25_000)
    }

    @Test fun locksOnStartAndAfterTheChosenTimeAway() {
        AppLock.setPin("246810")
        AppLock.init(context)                       // new process
        assertTrue(AppLock.locked.value)
        AppLock.unlock("teste")
        assertFalse(AppLock.locked.value)

        AppLock.setTimeout(60_000L)                 // 1 minute: a quick trip away doesn't lock
        AppLock.onBackground(); AppLock.onForeground()
        assertFalse(AppLock.locked.value)

        AppLock.setTimeout(0L)                      // immediately
        AppLock.onBackground(); AppLock.onForeground()
        assertTrue(AppLock.locked.value)
    }

    @Test fun signOutForgetsTheCode() {
        AppLock.setPin("246810")
        pt.pirilampo.app.data.Session.init(context)
        pt.pirilampo.app.data.Session.signOut()
        assertFalse(AppLock.settings.value.enabled)
        assertFalse(AppLock.locked.value)
    }

    @Test fun onlySixDigits() {
        assertTrue(AppLock.isValidPin("012345"))
        assertFalse(AppLock.isValidPin("12345"))
        assertFalse(AppLock.isValidPin("12345a"))
    }
}
