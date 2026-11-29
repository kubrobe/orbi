package com.kubrobe.orbi

import android.app.Application
import com.kubrobe.orbi.capture.CaptureAccess
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.capture.CaptureRepository
import com.kubrobe.orbi.data.capture.CaptureSettings
import com.kubrobe.orbi.data.db.OrbiDatabase
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.data.rates.RatesRepository
import com.kubrobe.orbi.security.AppLock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Simple manual dependency container (no Hilt): fewer moving parts for a 1-week build. */
class AppContainer(app: Application) {
    val database: OrbiDatabase by lazy { OrbiDatabase.build(app) }
    val repository: OrbiRepository by lazy { OrbiRepository(database) }
    val settings: SettingsStore by lazy { SettingsStore(app) }
    val rates: RatesRepository by lazy { RatesRepository(app) }
    val captureSettings: CaptureSettings by lazy { CaptureSettings(app) }
    val captureRepository: CaptureRepository by lazy { CaptureRepository(database, repository) }

    /** App-wide scope for small background jobs (rate refresh). Lives as long as the process. */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Fingerprint lock state (Day 4). Created eagerly so it starts reading settings at launch. */
    val appLock: AppLock = AppLock(settings.settings, appScope)
}

class OrbiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        // Refresh exchange rates in the background; cached rates are used until this finishes.
        container.appScope.launch { container.rates.refreshIfStale() }
        // If the phone's battery manager disconnected the notification listener, reconnect it.
        CaptureAccess.requestRebind(this)
    }
}
