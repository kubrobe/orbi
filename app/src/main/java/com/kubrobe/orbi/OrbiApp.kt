package com.kubrobe.orbi

import android.app.Application
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.db.OrbiDatabase
import com.kubrobe.orbi.data.prefs.SettingsStore

/** Simple manual dependency container (no Hilt): fewer moving parts for a 1-week build. */
class AppContainer(app: Application) {
    val database: OrbiDatabase by lazy { OrbiDatabase.build(app) }
    val repository: OrbiRepository by lazy { OrbiRepository(database) }
    val settings: SettingsStore by lazy { SettingsStore(app) }
}

class OrbiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
