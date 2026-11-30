package com.kubrobe.orbi

import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.kubrobe.orbi.data.prefs.AppSettings
import com.kubrobe.orbi.data.prefs.ThemeMode
import com.kubrobe.orbi.security.LockState
import com.kubrobe.orbi.ui.OrbiAppUi
import com.kubrobe.orbi.ui.lock.LockScreen
import com.kubrobe.orbi.ui.theme.OrbiBackground
import com.kubrobe.orbi.ui.theme.OrbiTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Screens other parts of Android (widget, notifications) can ask Orbi to open. */
enum class LaunchAction { ADD_EXPENSE, RECURRING, BUDGETS, DEBTS, HOME, STATS }

// AppCompatActivity (not ComponentActivity) so the per-app language API works on all Android versions.
// It is also a FragmentActivity, which BiometricPrompt needs.
class MainActivity : AppCompatActivity() {

    /** Set from the launching intent; OrbiAppUi navigates once and clears it. */
    private val launchAction = MutableStateFlow<LaunchAction?>(null)

    /** Category the widget's quick button asked for (Add screen opens with it chosen). */
    private val launchCategory = MutableStateFlow<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as OrbiApp).container
        val settingsStore = container.settings
        val lock = container.appLock
        if (savedInstanceState == null) {
            launchAction.value = parseAction(intent)
            launchCategory.value = parseCategory(intent)
        }

        // While the lock is on: no screenshots or screen recording of Orbi.
        lifecycleScope.launch {
            settingsStore.settings.map { it.lockEnabled }.distinctUntilChanged().collect { secure ->
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                // Money screens never show in the Recent apps preview (Android 13+), lock or not.
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) setRecentsScreenshotEnabled(false)
            }
        }

        setContent {
            val settings by settingsStore.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            val lockState by lock.state.collectAsStateWithLifecycle()
            val action by launchAction.collectAsStateWithLifecycle()
            val category by launchCategory.collectAsStateWithLifecycle()
            val dark = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            OrbiTheme(darkTheme = dark, accent = settings.accent, haptics = settings.hapticsEnabled) {
                when (lockState) {
                    // Settings not read yet: plain background, never a flash of balances.
                    LockState.CHECKING -> OrbiBackground {}
                    else -> Box {
                        val locked = lockState == LockState.LOCKED
                        // The app stays composed under the lock so navigation isn't lost,
                        // but TalkBack can't read it while locked.
                        Box(if (locked) Modifier.clearAndSetSemantics {} else Modifier) {
                            OrbiAppUi(
                                launchAction = if (locked) null else action,
                                launchCategoryId = category,
                                onLaunchActionHandled = {
                                    launchAction.value = null
                                    launchCategory.value = null
                                },
                            )
                        }
                        if (locked) {
                            LockScreen(lock, onNoScreenLock = {
                                lifecycleScope.launch { settingsStore.setLockEnabled(false) }
                            })
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        parseAction(intent)?.let {
            launchAction.value = it
            launchCategory.value = parseCategory(intent)
        }
    }

    override fun onStart() {
        super.onStart()
        (application as OrbiApp).container.appLock.onReturnedToScreen()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) (application as OrbiApp).container.appLock.onLeftScreen()
    }

    private fun parseCategory(intent: Intent?): Long? =
        intent?.getLongExtra(EXTRA_CATEGORY, -1L)?.takeIf { it > 0 }

    /** Only known values are accepted; anything else opens Orbi normally. */
    private fun parseAction(intent: Intent?): LaunchAction? {
        val raw = intent?.getStringExtra(EXTRA_ACTION) ?: return null
        return LaunchAction.entries.firstOrNull { it.name == raw }
    }

    companion object {
        const val EXTRA_ACTION = "com.kubrobe.orbi.action"
        const val EXTRA_CATEGORY = "com.kubrobe.orbi.category"

        fun intentFor(context: android.content.Context, action: LaunchAction, categoryId: Long? = null): Intent =
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_ACTION, action.name)
                .apply { if (categoryId != null) putExtra(EXTRA_CATEGORY, categoryId) }
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
