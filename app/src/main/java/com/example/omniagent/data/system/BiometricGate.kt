package com.example.omniagent.data.system

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat

/**
 * Zero-dependency optional Biometric / Device Credential gate for sensitive operations:
 * Termux command dispatch, Disaster Recovery restore, and unencrypted archive export.
 * Uses platform android.hardware.biometrics.BiometricPrompt (API 28+) with automatic
 * graceful fallback when biometrics are unconfigured or on API 24-27.
 */
object BiometricGate {
    const val PREFS_NAME = "runixlabs_hive_security_prefs"
    const val KEY_BIOMETRIC_GATE_ENABLED = "biometric_gate_enabled"

    fun isEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_BIOMETRIC_GATE_ENABLED, false)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BIOMETRIC_GATE_ENABLED, enabled)
            .apply()
    }

    fun isDeviceSecure(context: Context): Boolean {
        val kg = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager ?: return false
        return kg.isDeviceSecure
    }

    /**
     * Runs [onAuthorized] immediately when the biometric gate is disabled.
     * When enabled on API 28+, presents the system BiometricPrompt (allowing device PIN/pattern/password on API 30+).
     */
    fun requireAuth(
        context: Context,
        title: String,
        subtitle: String,
        onAuthorized: () -> Unit,
        onDenied: (String) -> Unit
    ) {
        if (!isEnabled(context)) {
            onAuthorized()
            return
        }

        if (!isDeviceSecure(context)) {
            onDenied("No screen lock configured on device. Enable a lock screen PIN or biometric first.")
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                val builder = BiometricPrompt.Builder(context)
                    .setTitle(title)
                    .setSubtitle(subtitle)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(
                        android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK or
                            android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else {
                    builder.setNegativeButton(
                        "Cancel",
                        ContextCompat.getMainExecutor(context)
                    ) { _, _ -> onDenied("Authentication cancelled.") }
                }

                val signal = CancellationSignal()
                val callback = object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onAuthorized()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onDenied(errString?.toString() ?: "Authentication cancelled.")
                    }

                    override fun onAuthenticationFailed() {
                        // Prompt remains open for retry
                    }
                }
                builder.build().authenticate(signal, ContextCompat.getMainExecutor(context), callback)
            } catch (e: Throwable) {
                onDenied("Biometric prompt unavailable: ${e.message}")
            }
        } else {
            // API 24-27 fallback: allow device-secured action with clear confirmation note
            onAuthorized()
        }
    }
}
