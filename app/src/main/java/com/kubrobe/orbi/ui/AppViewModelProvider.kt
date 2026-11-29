package com.kubrobe.orbi.ui

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.kubrobe.orbi.OrbiApp
import com.kubrobe.orbi.ui.add.AddTransactionViewModel
import com.kubrobe.orbi.ui.history.HistoryViewModel
import com.kubrobe.orbi.ui.home.HomeViewModel
import com.kubrobe.orbi.ui.settings.SettingsViewModel
import com.kubrobe.orbi.ui.stats.StatsViewModel
import com.kubrobe.orbi.ui.wallets.WalletsViewModel

object AppViewModelProvider {
    val Factory: ViewModelProvider.Factory = viewModelFactory {
        initializer { HomeViewModel(orbi().container.repository, orbi().container.settings, orbi().container.rates) }
        initializer { AddTransactionViewModel(createSavedStateHandle(), orbi().container.repository) }
        initializer { HistoryViewModel(orbi().container.repository) }
        initializer { WalletsViewModel(orbi().container.repository) }
        initializer { SettingsViewModel(orbi().container.settings, orbi().container.rates) }
        initializer { StatsViewModel(orbi().container.repository, orbi().container.settings, orbi().container.rates) }
    }
}

private fun CreationExtras.orbi(): OrbiApp =
    this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as OrbiApp
