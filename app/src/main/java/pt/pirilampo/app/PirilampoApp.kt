package pt.pirilampo.app

import android.app.Activity
import android.app.Application
import android.os.Bundle
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import pt.pirilampo.app.data.AppLock
import pt.pirilampo.app.data.Session
import pt.pirilampo.app.util.AppLog

class PirilampoApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Session.init(this)
        AppLog.init(this, Session.loggingEnabled)
        AppLock.init(this)
        // Whole-app foreground/background (ignores rotations): locks again after the chosen time away.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = AppLock.onForeground()
            override fun onStop(owner: LifecycleOwner) = AppLock.onBackground()
        })
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { AppLog.i("App", "Ecrã visível") }
            override fun onActivityStopped(a: Activity) { AppLog.i("App", "Ecrã deixou de estar visível (a mudar de configuração: ${a.isChangingConfigurations})") }
            override fun onActivityCreated(a: Activity, s: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, o: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }
}
