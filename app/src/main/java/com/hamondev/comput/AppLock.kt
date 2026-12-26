package com.hamondev.comput

import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Optional biometric / device-credential gate. The session unlocks once and
 * re-locks whenever the app leaves the foreground.
 */
class AppLock(private val context: Context) {

    var unlocked: Boolean by mutableStateOf(true)
        private set

    /** Local terminal activity is on top: do not re-lock the main activity. */
    var terminalVisible: Int = 0

    fun onAppForeground() {
        if (!ComputApp.prefs.appLock) {
            unlocked = true
        }
    }

    fun onAppBackground() {
        if (ComputApp.prefs.appLock && terminalVisible == 0) {
            unlocked = false
        }
    }

    fun unlock(activity: FragmentActivity, onResult: (Boolean) -> Unit) {
        if (!ComputApp.prefs.appLock) {
            unlocked = true
            onResult(true)
            return
        }
        val manager = BiometricManager.from(activity)
        val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val can = manager.canAuthenticate(allowed)
        if (can != BiometricManager.BIOMETRIC_SUCCESS) {
            // The setting is on but no credential exists; never brick the app.
            Toast.makeText(activity, R.string.settings_app_lock_unavailable, Toast.LENGTH_LONG).show()
            unlocked = true
            onResult(true)
            return
        }
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    unlocked = true
                    onResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onResult(false)
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.lock_title))
            .setSubtitle(activity.getString(R.string.lock_subtitle))
            .setAllowedAuthenticators(allowed)
            .build()
        prompt.authenticate(info)
    }
}
