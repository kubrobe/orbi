package com.kubrobe.orbi.security

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Fingerprint (or face) with the phone's own PIN / pattern / password as the fallback.
 * Orbi never sees or stores the PIN: the system checks it.
 *
 * BIOMETRIC_WEAK | DEVICE_CREDENTIAL is the one combination supported on every Android version
 * Orbi runs on (STRONG | DEVICE_CREDENTIAL is not supported on Android 9–10).
 */
object Biometrics {
    private const val AUTHENTICATORS = BIOMETRIC_WEAK or DEVICE_CREDENTIAL

    sealed interface Result {
        data object Success : Result
        /** The user closed the prompt. Nothing to show. */
        data object Cancelled : Result
        data class Error(val message: CharSequence) : Result
    }

    /** False when the phone has no screen lock at all (then the lock can't be used). */
    fun isAvailable(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS

    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        lock: AppLock?,
        onResult: (Result) -> Unit,
    ) {
        lock?.authenticating = true
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    lock?.authenticating = false
                    onResult(Result.Success)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    lock?.authenticating = false
                    val cancelled = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                        errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                        errorCode == BiometricPrompt.ERROR_CANCELED
                    onResult(if (cancelled) Result.Cancelled else Result.Error(errString))
                }
                // onAuthenticationFailed (a finger that didn't match) is handled by the system prompt itself.
            },
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            // No negative button: DEVICE_CREDENTIAL provides "Use PIN" instead.
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build()
        prompt.authenticate(info)
    }
}

/** Compose's LocalContext can be a wrapper; walk down to the activity. */
fun Context.findFragmentActivity(): FragmentActivity? {
    var c: Context? = this
    while (c != null) {
        if (c is FragmentActivity) return c
        c = (c as? ContextWrapper)?.baseContext
    }
    return null
}
