package com.kubrobe.orbi.security

import android.os.SystemClock
import com.kubrobe.orbi.data.prefs.AppSettings
import com.kubrobe.orbi.domain.LockPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class LockState {
    /** Settings not read yet: show nothing, so balances never flash before the lock. */
    CHECKING,
    LOCKED,
    UNLOCKED,
}

/**
 * App-wide lock state. MainActivity reports when Orbi leaves and returns to the screen;
 * [LockPolicy] decides whether to ask again. Lives in [com.kubrobe.orbi.AppContainer].
 */
class AppLock(settings: Flow<AppSettings>, scope: CoroutineScope) {
    private val _state = MutableStateFlow(LockState.CHECKING)
    val state: StateFlow<LockState> = _state.asStateFlow()

    @Volatile private var enabled = false
    @Volatile private var timeoutSec = AppSettings.LOCK_TIMEOUT_DEFAULT
    @Volatile private var loaded = false
    @Volatile private var unlockedThisProcess = false
    @Volatile private var backgroundSince: Long? = null

    /**
     * True while the system fingerprint / PIN screen is showing. On older Android versions the
     * PIN screen is a separate activity, which would otherwise look like "Orbi left the screen".
     */
    @Volatile var authenticating = false

    init {
        scope.launch {
            settings.collect { s ->
                enabled = s.lockEnabled
                timeoutSec = s.lockTimeoutSec
                if (!loaded) {
                    loaded = true
                    _state.value = if (s.lockEnabled) LockState.LOCKED else LockState.UNLOCKED
                } else if (!s.lockEnabled) {
                    _state.value = LockState.UNLOCKED
                }
            }
        }
    }

    fun onLeftScreen() {
        if (authenticating) return
        if (_state.value == LockState.UNLOCKED) backgroundSince = SystemClock.elapsedRealtime()
    }

    fun onReturnedToScreen() {
        if (!loaded || authenticating) return
        val lock = LockPolicy.shouldLock(
            enabled = enabled,
            unlockedThisProcess = unlockedThisProcess,
            backgroundSinceElapsed = backgroundSince,
            nowElapsed = SystemClock.elapsedRealtime(),
            timeoutSec = timeoutSec,
        )
        backgroundSince = null
        if (lock) _state.value = LockState.LOCKED
    }

    /** Called after a successful fingerprint / PIN check, or right after the user turns the lock on. */
    fun markUnlocked() {
        unlockedThisProcess = true
        backgroundSince = null
        _state.value = LockState.UNLOCKED
    }
}
