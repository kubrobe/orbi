package com.kubrobe.orbi.ui.capture

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kubrobe.orbi.capture.CaptureAccess
import com.kubrobe.orbi.capture.InstalledApp
import com.kubrobe.orbi.data.capture.CaptureSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CaptureSetupViewModel(
    app: Application,
    private val settings: CaptureSettings,
) : AndroidViewModel(app) {

    private val _apps = MutableStateFlow<List<InstalledApp>?>(null)
    /** Null while loading. */
    val apps: StateFlow<List<InstalledApp>?> = _apps.asStateFlow()

    val enabled: StateFlow<Set<String>> =
        settings.enabledPackages.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val smsEnabled: StateFlow<Boolean> =
        settings.smsEnabled.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    val smsSenders: StateFlow<Set<String>> =
        settings.smsSenders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    fun setSmsEnabled(enabled: Boolean) {
        viewModelScope.launch { settings.setSmsEnabled(enabled) }
    }

    fun addSender(raw: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch { onResult(settings.addSmsSender(raw)) }
    }

    fun removeSender(sender: String) {
        viewModelScope.launch { settings.removeSmsSender(sender) }
    }

    init {
        viewModelScope.launch {
            _apps.value = withContext(Dispatchers.Default) { CaptureAccess.installedApps(getApplication()) }
        }
    }

    fun setEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch { settings.setEnabled(packageName, enabled) }
    }
}
