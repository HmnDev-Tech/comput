package com.hamondev.comput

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
class AppLock {

    var unlocked: Boolean by mutableStateOf(!ComputApp.prefs.appLock)
        private set

    private var visibleActivities = 0
    private val allowed = BiometricManager.Authenticators.BIOMETRIC_WEAK or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL

    fun onActivityStarted() {
        visibleActivities++
        if (!ComputApp.prefs.appLock) unlocked = true
    }

    fun onActivityStopped(changingConfigurations: Boolean) {
        visibleActivities--
        if (visibleActivities == 0 && !changingConfigurations && ComputApp.prefs.appLock) {
            unlocked = false
        }
    }

    fun available(activity: FragmentActivity): Boolean {
        if (BiometricManager.from(activity).canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS) {
            return true
        }
        Toast.makeText(activity, R.string.settings_app_lock_unavailable, Toast.LENGTH_LONG).show()
        return false
    }

    fun unlock(activity: FragmentActivity, onResult: (Boolean) -> Unit) {
        if (!ComputApp.prefs.appLock) {
            unlocked = true
            onResult(true)
            return
        }
        if (!available(activity)) {
            onResult(false)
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
