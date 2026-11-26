package com.example.data.firebase

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "AppCheckInit"
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val TOKEN_STORE_PREFIX = "com.google.firebase.appcheck.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val APPCHECK_META_PREFS = "healthy_cropping_appcheck_meta"
private const val KEY_HAS_INTENT_DEBUG_TOKEN = "has_intent_debug_token"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

enum class AppCheckProviderMode(val label: String) {
    DEBUG_INTENT("Debug-Intent"),
    DEBUG_EMULATOR("Debug-Emulator"),
    RECAPTCHA("reCAPTCHA"),
    UNCONFIGURED("Unconfigured")
}

data class AppCheckTokenStatus(
    val validJwt: Boolean,
    val mode: AppCheckProviderMode,
    val recoveredProvider: Boolean = false,
    val failureReason: String? = null
)

@Volatile
var currentAppCheckMode: AppCheckProviderMode = AppCheckProviderMode.UNCONFIGURED
    private set

@Volatile
private var cachedSiteKey: String? = null

fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        val appCheck = FirebaseAppCheck.getInstance()
        val persistenceKey = FirebaseApp.getInstance().persistenceKey
        val metaPrefs = context.getSharedPreferences(APPCHECK_META_PREFS, Context.MODE_PRIVATE)
        val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)?.trim()

        if (BuildConfig.DEBUG && !debugToken.isNullOrEmpty()) {
            val debugPrefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE
            )
            val previousSecret = debugPrefs.getString(DEBUG_SECRET_KEY, null)
            if (previousSecret != debugToken) {
                // Clear any previously cached App Check token so the new debug secret takes effect immediately.
                clearTokenCacheSync(context, persistenceKey)
            }
            // Synchronous commit() ensures the debug token is persisted before factory init.
            debugPrefs.edit()
                .putString(DEBUG_SECRET_KEY, debugToken)
                .commit()
            metaPrefs.edit()
                .putBoolean(KEY_HAS_INTENT_DEBUG_TOKEN, true)
                .commit()
            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheck.setTokenAutoRefreshEnabled(true)
            currentAppCheckMode = AppCheckProviderMode.DEBUG_INTENT
            Log.d(TAG, "DebugAppCheckProviderFactory installed with Intent debug token.")
            return
        }

        val hasIntentDebugToken = metaPrefs.getBoolean(KEY_HAS_INTENT_DEBUG_TOKEN, false)
        if (BuildConfig.DEBUG && (hasIntentDebugToken || isProbablyEmulator())) {
            Log.d(TAG, "Installing DebugAppCheckProviderFactory for emulator/preview environment.")
            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheck.setTokenAutoRefreshEnabled(true)
            currentAppCheckMode = if (hasIntentDebugToken) {
                AppCheckProviderMode.DEBUG_INTENT
            } else {
                AppCheckProviderMode.DEBUG_EMULATOR
            }
            return
        }

        val siteKey = resolveRecaptchaSiteKey(context)
        if (!siteKey.isNullOrBlank()) {
            cachedSiteKey = siteKey
            appCheck.installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            appCheck.setTokenAutoRefreshEnabled(true)
            currentAppCheckMode = AppCheckProviderMode.RECAPTCHA
            Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            return
        }

        if (BuildConfig.DEBUG) {
            Log.w(TAG, "Falling back to DebugAppCheckProviderFactory because recaptcha_site_key is unavailable.")
            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheck.setTokenAutoRefreshEnabled(true)
            currentAppCheckMode = AppCheckProviderMode.DEBUG_EMULATOR
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(
        RECAPTCHA_SITE_KEY_RES,
        "string",
        context.packageName
    )
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return null
    }
    val key = context.getString(resId).trim()
    if (key.isEmpty()) {
        Log.e(TAG, "recaptcha_site_key resource string is blank.")
        return null
    }
    return key
}

private fun clearTokenCacheSync(context: Context, persistenceKey: String) {
    runCatching {
        context.getSharedPreferences("$TOKEN_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }
}

/**
 * Firebase App Check returns a dummy Base64 JSON string like `eyJlcnJvciI6...` (`{"error":"..."}`)
 * without dots instead of throwing when attestation fails. A genuine App Check JWT has 3 non-empty
 * dot-separated segments.
 */
fun isValidAppCheckJwt(token: String?): Boolean {
    if (token.isNullOrBlank()) return false
    if (token.startsWith("eyJlcnJvciI")) return false
    val parts = token.split('.')
    return parts.size == 3 && parts.all { it.isNotBlank() }
}

/**
 * Verifies that App Check currently produces a real JWT token. If the provider returns a dummy
 * error token (e.g., because reCAPTCHA initialized while the phone was offline), this resets the
 * provider factory and fetches a fresh token once.
 */
suspend fun ensureValidAppCheckToken(
    context: Context? = null,
    forceRefresh: Boolean = false
): AppCheckTokenStatus {
    return try {
        val appCheck = FirebaseAppCheck.getInstance()
        val firstToken = withTimeoutOrNull(8_000L) {
            appCheck.getAppCheckToken(forceRefresh).await().token
        }
        if (isValidAppCheckJwt(firstToken)) {
            return AppCheckTokenStatus(
                validJwt = true,
                mode = currentAppCheckMode
            )
        }

        // First attempt produced a dummy/empty token or timed out: recover provider if possible.
        var recovered = false
        if (context != null) {
            val persistenceKey = runCatching { FirebaseApp.getInstance().persistenceKey }.getOrNull()
            if (persistenceKey != null) {
                clearTokenCacheSync(context, persistenceKey)
            }
            if (currentAppCheckMode == AppCheckProviderMode.RECAPTCHA) {
                val siteKey = cachedSiteKey ?: resolveRecaptchaSiteKey(context)
                if (!siteKey.isNullOrBlank()) {
                    cachedSiteKey = siteKey
                    appCheck.installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    appCheck.setTokenAutoRefreshEnabled(true)
                    recovered = true
                }
            }
        }

        delay(450L)
        val retryToken = withTimeoutOrNull(8_000L) {
            appCheck.getAppCheckToken(true).await().token
        }
        val valid = isValidAppCheckJwt(retryToken)
        AppCheckTokenStatus(
            validJwt = valid,
            mode = currentAppCheckMode,
            recoveredProvider = recovered,
            failureReason = if (valid) null else "Dummy or empty token (${currentAppCheckMode.label})"
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Log.w(TAG, "App Check token check/refresh failed: ${e.message}")
        AppCheckTokenStatus(
            validJwt = false,
            mode = currentAppCheckMode,
            failureReason = e.message
        )
    }
}

suspend fun warmUpAppCheck(context: Context) {
    ensureValidAppCheckToken(context = context, forceRefresh = false)
}

suspend fun forceRefreshAppCheckToken(context: Context? = null): Boolean {
    return ensureValidAppCheckToken(context = context, forceRefresh = true).validJwt
}

private fun isProbablyEmulator(): Boolean {
    val fingerprint = Build.FINGERPRINT
    val hardware = Build.HARDWARE
    val model = Build.MODEL
    val product = Build.PRODUCT
    val device = Build.DEVICE
    val manufacturer = Build.MANUFACTURER
    val board = Build.BOARD
    return (Build.BRAND.startsWith("generic") && device.startsWith("generic")) ||
        fingerprint.startsWith("generic") ||
        fingerprint.startsWith("unknown") ||
        fingerprint.contains("robolectric", ignoreCase = true) ||
        fingerprint.contains("emulator", ignoreCase = true) ||
        fingerprint.contains("aosp_cf", ignoreCase = true) ||
        fingerprint.contains("vsoc", ignoreCase = true) ||
        hardware.contains("goldfish", ignoreCase = true) ||
        hardware.contains("ranchu", ignoreCase = true) ||
        hardware.contains("cutf", ignoreCase = true) ||
        hardware.contains("vsoc", ignoreCase = true) ||
        hardware.contains("robolectric", ignoreCase = true) ||
        board.contains("cutf", ignoreCase = true) ||
        board.contains("goldfish", ignoreCase = true) ||
        model.contains("google_sdk", ignoreCase = true) ||
        model.contains("Emulator", ignoreCase = true) ||
        model.contains("sdk_gphone", ignoreCase = true) ||
        model.contains("Cuttlefish", ignoreCase = true) ||
        model.contains("Android SDK built for", ignoreCase = true) ||
        manufacturer.contains("Genymotion", ignoreCase = true) ||
        device.contains("emu", ignoreCase = true) ||
        device.contains("vsoc", ignoreCase = true) ||
        device.contains("generic", ignoreCase = true) ||
        product == "sdk" ||
        product == "google_sdk" ||
        product == "sdk_x86" ||
        product.startsWith("sdk_gphone") ||
        product.contains("aosp_cf", ignoreCase = true) ||
        product.contains("cf_x86", ignoreCase = true) ||
        product.contains("emulator", ignoreCase = true) ||
        product.contains("simulator", ignoreCase = true) ||
        Build.HOST.contains("abfarm", ignoreCase = true)
}
