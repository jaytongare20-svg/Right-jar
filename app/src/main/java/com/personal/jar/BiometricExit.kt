package com.personal.jar

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.example.R

/**
 * BiometricPrompt gate protecting exits from the JAR Shell container back to the
 * main Xiaomi / HyperOS home screen. Falls back gracefully to device credentials
 * or reports readiness so the user is never permanently locked inside the shell.
 */
object BiometricExit {

    sealed class Readiness {
        data object Ready : Readiness()
        data object NotEnrolled : Readiness()
        data object Unavailable : Readiness()
    }

    fun checkReadiness(context: Context): Readiness {
        val manager = BiometricManager.from(context)
        val authenticators = allowedAuthenticators()
        return when (manager.canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> Readiness.Ready
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> Readiness.NotEnrolled
            else -> Readiness.Unavailable
        }
    }

    private fun allowedAuthenticators(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        }

    /**
     * Prompts biometric authentication before exiting the container.
     * If `require_biometric_exit` is disabled or no authenticator is available,
     * invokes [onSuccess] directly with an informational message via [onBypass].
     */
    fun promptAndExit(
        activity: FragmentActivity,
        title: String = activity.getString(R.string.biometric_exit_title),
        subtitle: String = activity.getString(R.string.biometric_exit_subtitle),
        description: String = activity.getString(R.string.biometric_exit_desc),
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
        onBypass: ((String) -> Unit)? = null
    ) {
        if (!ProfileEngine.isBiometricExitRequired(activity)) {
            onBypass?.invoke("Biometric exit gate disabled — exiting container.")
            onSuccess()
            return
        }

        when (checkReadiness(activity)) {
            Readiness.NotEnrolled -> {
                onBypass?.invoke("No biometric or device PIN enrolled — allowing safe exit.")
                onSuccess()
                return
            }
            Readiness.Unavailable -> {
                onBypass?.invoke("Biometric hardware unavailable — allowing safe exit.")
                onSuccess()
                return
            }
            Readiness.Ready -> Unit
        }

        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errString.toString())
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onError("Authentication not recognized. Try again.")
                }
            }
        )

        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)
            .setDescription(description)
            .setAllowedAuthenticators(allowedAuthenticators())

        // Negative button is forbidden when DEVICE_CREDENTIAL is included on API 30+
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            infoBuilder.setNegativeButtonText(activity.getString(R.string.biometric_exit_cancel))
        }

        prompt.authenticate(infoBuilder.build())
    }

    /**
     * Exits to the main system launcher (Xiaomi/HyperOS Home) rather than looping back
     * into JAR Shell if JAR Shell is also registered as a HOME candidate.
     */
    fun openMainSystemHome(context: Context): Boolean {
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val candidates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(homeIntent, 0)
        }

        val externalHome = candidates.firstOrNull {
            it.activityInfo.packageName != context.packageName
        }

        return runCatching {
            val target = if (externalHome != null) {
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    setClassName(externalHome.activityInfo.packageName, externalHome.activityInfo.name)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
                }
            } else {
                Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
            }
            context.startActivity(target)
            true
        }.getOrDefault(false)
    }
}
