package com.kubrobe.orbi.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kubrobe.orbi.OrbiApp
import com.kubrobe.orbi.ui.add.AddTransactionViewModel
import com.kubrobe.orbi.ui.capture.CaptureSetupViewModel
import com.kubrobe.orbi.ui.importer.ImportViewModel
import com.kubrobe.orbi.ui.review.ReviewViewModel
import com.kubrobe.orbi.ui.history.HistoryViewModel
import com.kubrobe.orbi.ui.home.HomeViewModel
import com.kubrobe.orbi.ui.goals.GoalsViewModel
import com.kubrobe.orbi.ui.recurring.RecurringViewModel
import com.kubrobe.orbi.ui.settings.SettingsViewModel
import com.kubrobe.orbi.ui.stats.StatsViewModel
import com.kubrobe.orbi.ui.wallets.WalletsViewModel

object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            val c = orbi().container
            HomeViewModel(c.repository, c.settings, c.rates, c.captureRepository, c.captureSettings, c.recurringRepository, c.goalRepository)
        }
        initializer { ReviewViewModel(orbi().container.captureRepository, orbi().container.repository) }
        initializer { CaptureSetupViewModel(orbi(), orbi().container.captureSettings) }
        initializer { ImportViewModel(orbi(), orbi().container.captureRepository, orbi().container.repository) }
        initializer { AddTransactionViewModel(createSavedStateHandle(), orbi().container.repository) }
        initializer { HistoryViewModel(orbi().container.repository) }
        initializer { WalletsViewModel(orbi().container.repository) }
        initializer { SettingsViewModel(orbi().container.settings, orbi().container.rates, orbi().container.appLock) }
        initializer { GoalsViewModel(orbi().container.goalRepository, orbi().container.repository) }
        initializer { RecurringViewModel(orbi().container.recurringRepository, orbi().container.repository) }
        initializer { StatsViewModel(orbi().container.repository, orbi().container.settings, orbi().container.rates) }
    }
}

private fun CreationExtras.orbi(): OrbiApp =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as OrbiApp
