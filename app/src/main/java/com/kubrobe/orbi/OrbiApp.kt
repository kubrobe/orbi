package com.kubrobe.orbi

import android.app.Application
import android.util.Log
import kotlinx.coroutines.CancellationException
import com.kubrobe.orbi.capture.CaptureAccess
import com.kubrobe.orbi.data.OrbiRepository
import com.kubrobe.orbi.data.capture.CaptureRepository
import com.kubrobe.orbi.data.capture.CaptureSettings
import com.kubrobe.orbi.data.db.OrbiDatabase
import com.kubrobe.orbi.data.goals.GoalRepository
import com.kubrobe.orbi.data.receipts.ReceiptScanner
import com.kubrobe.orbi.data.receipts.ReceiptStore
import com.kubrobe.orbi.data.planning.BudgetWatcher
import com.kubrobe.orbi.data.planning.CategoryBudgetRepository
import com.kubrobe.orbi.data.planning.DebtReminderScheduler
import com.kubrobe.orbi.data.planning.DebtRepository
import com.kubrobe.orbi.data.planning.PlanningNotifier
import com.kubrobe.orbi.data.planning.TransferRepository
import com.kubrobe.orbi.data.prefs.SettingsStore
import com.kubrobe.orbi.data.rates.RatesRepository
import com.kubrobe.orbi.data.recurring.RecurringNotifier
import com.kubrobe.orbi.data.recurring.RecurringRepository
import com.kubrobe.orbi.data.recurring.RecurringScheduler
import com.kubrobe.orbi.security.AppLock
import com.kubrobe.orbi.widget.WidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.kubrobe.orbi.data.planning.ReminderNotifier
import com.kubrobe.orbi.data.backup.BackupRepository
import com.kubrobe.orbi.data.backup.CloudBackupClient
import com.kubrobe.orbi.data.ai.AiClient
import com.kubrobe.orbi.data.planning.ReminderScheduler

/** Simple manual dependency container (no Hilt): fewer moving parts for a 1-week build. */
class AppContainer(app: Application) {
    val database: OrbiDatabase by lazy { OrbiDatabase.build(app) }
    val repository: OrbiRepository by lazy { OrbiRepository(database) }
    val settings: SettingsStore by lazy { SettingsStore(app) }
    val rates: RatesRepository by lazy { RatesRepository(app) }
    val captureSettings: CaptureSettings by lazy { CaptureSettings(app) }
    val captureRepository: CaptureRepository by lazy { CaptureRepository(database, repository) }
    val recurringRepository: RecurringRepository by lazy { RecurringRepository(database, repository) }
    val goalRepository: GoalRepository by lazy { GoalRepository(database) }
    val receiptStore: ReceiptStore by lazy { ReceiptStore(app) }
    val receiptScanner: ReceiptScanner by lazy { ReceiptScanner() }
    val categoryBudgetRepository: CategoryBudgetRepository by lazy { CategoryBudgetRepository(database) }
    val transferRepository: TransferRepository by lazy { TransferRepository(database) }
    val debtRepository: DebtRepository by lazy { DebtRepository(database) }
    val backupRepository: BackupRepository by lazy { BackupRepository(database, settings, receiptStore) }
    val aiClient: AiClient by lazy { AiClient(settings) }
    val cloudBackup: CloudBackupClient by lazy { CloudBackupClient(settings) }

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
        // Keep the home-screen widget in step with the data while Orbi's process runs.
        WidgetUpdater.start(this, container.appScope, container.repository, container.settings, container.rates)
        // An AI token saved in plain text by an older version is sealed with the Keystore.
        container.appScope.launch { runCatching { container.settings.sealLegacyToken() } }
        // Receipt photos of deleted expenses are removed after a day (so Undo still works).
        container.appScope.launch { runCatching { container.receiptStore.cleanOrphans(container.repository.receiptNames()) } }
        // Daily reminder and weekly summary follow their Settings switches.
        ReminderNotifier.createChannel(this)
        container.appScope.launch {
            container.settings.settings
                .map { Triple(it.reminderEnabled, it.reminderMinuteOfDay, it.weeklySummaryEnabled) }
                .distinctUntilChanged()
                .collect { ReminderScheduler.apply(this@OrbiApp, container.settings.settings.first()) }
        }
        // Category budgets (80% warning) and debt reminders.
        PlanningNotifier.createChannels(this)
        DebtReminderScheduler.schedule(this)
        BudgetWatcher.start(this, container.appScope, container.repository, container.categoryBudgetRepository, container.settings, container.rates)
        // Recurring payments: background schedule, plus an immediate catch-up when Orbi opens.
        RecurringNotifier.createChannel(this)
        RecurringScheduler.schedule(this)
        container.appScope.launch {
            try {
                RecurringNotifier.notify(this@OrbiApp, container.recurringRepository.processDue())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Never crash at launch because of a bad row; the background job retries later.
                Log.w("Orbi", "recurring catch-up failed", e)
            }
        }
    }
}
