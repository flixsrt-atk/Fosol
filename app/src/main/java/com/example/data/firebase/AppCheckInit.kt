package com.example.data.firebase

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.util.Log
import androidx.core.content.edit
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckTokenResult
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.interop.InteropAppCheckTokenProvider
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
private const val TOKEN_TIMEOUT_MS = 15_000L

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

@Volatile
private var recaptchaProviderInstalled: Boolean = false

private val tokenMutex = Mutex()

// Synchronous SharedPreferences.commit() is required before DebugAppCheckProviderFactory reads the debug secret.
@SuppressLint("ApplySharedPref")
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
            debugPrefs.edit(commit = true) {
                putString(DEBUG_SECRET_KEY, debugToken)
            }
            metaPrefs.edit(commit = true) {
                putBoolean(KEY_HAS_INTENT_DEBUG_TOKEN, true)
            }
            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheck.setTokenAutoRefreshEnabled(true)
            recaptchaProviderInstalled = false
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
            recaptchaProviderInstalled = false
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
            currentAppCheckMode = AppCheckProviderMode.RECAPTCHA
            if (hasValidatedInternet(context)) {
                appCheck.installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                )
                appCheck.setTokenAutoRefreshEnabled(true)
                recaptchaProviderInstalled = true
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                // Defer Recaptcha.fetchTaskClient until online so an offline cold start cannot poison the task.
                recaptchaProviderInstalled = false
                Log.d(TAG, "Offline at startup; deferring RecaptchaAppCheckProviderFactory until network returns.")
            }
            return
        }

        if (BuildConfig.DEBUG) {
            Log.w(TAG, "Falling back to DebugAppCheckProviderFactory because recaptcha_site_key is unavailable.")
            appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            appCheck.setTokenAutoRefreshEnabled(true)
            recaptchaProviderInstalled = false
            currentAppCheckMode = AppCheckProviderMode.DEBUG_EMULATOR
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}

private fun hasValidatedInternet(context: Context): Boolean {
    return runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(true)
}

// Dynamic lookup avoids compile-time failure when Secrets Gradle Plugin omits recaptcha_site_key.
@SuppressLint("DiscouragedApi")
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
            .edit {
                clear()
            }
    }
}

private fun extractErrorDetails(result: AppCheckTokenResult?): String? {
    val err = result?.error ?: return null
    val chain = generateSequence<Throwable>(err) { it.cause }
        .mapNotNull { it.message?.trim()?.takeIf { msg -> msg.isNotEmpty() } }
        .distinct()
        .toList()
    return if (chain.isEmpty()) err.javaClass.simpleName else chain.joinToString(" | ")
}

private fun installDeferredRecaptchaIfNeeded(context: Context?, appCheck: FirebaseAppCheck) {
    if (context != null &&
        currentAppCheckMode == AppCheckProviderMode.RECAPTCHA &&
        !recaptchaProviderInstalled &&
        hasValidatedInternet(context)
    ) {
        val siteKey = cachedSiteKey ?: resolveRecaptchaSiteKey(context)
        if (!siteKey.isNullOrBlank()) {
            cachedSiteKey = siteKey
            appCheck.installAppCheckProviderFactory(
                RecaptchaAppCheckProviderFactory.getInstance(siteKey)
            )
            appCheck.setTokenAutoRefreshEnabled(true)
            recaptchaProviderInstalled = true
            Log.d(TAG, "Installed deferred RecaptchaAppCheckProviderFactory now that network is available.")
        }
    }
}

internal fun isRetryManagerBackoffOrRejection(errorText: String?): Boolean {
    val msg = errorText?.lowercase().orEmpty()
    if (msg.isBlank()) return false
    return msg.contains("too many attempts") ||
        msg.contains("app attestation failed") ||
        msg.contains("package name not allowed") ||
        msg.contains("permission_denied") ||
        msg.contains("error returned from api") ||
        msg.contains(" 400") ||
        msg.contains(" 403") ||
        msg.contains(" 404") ||
        msg.contains("code: 400") ||
        msg.contains("code: 403") ||
        msg.contains("code: 404")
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
 * Always requests a brand-new, uncached single-use App Check token when checking/recovering
 * limited-use AI requests. Never reads or populates the standard cached App Check token store,
 * and never caches or reuses a limited-use token.
 */
suspend fun verifyLimitedUseAppCheckToken(
    context: Context? = null
): AppCheckTokenStatus = tokenMutex.withLock {
    return@withLock try {
        val appCheck = FirebaseAppCheck.getInstance()
        val tokenProvider: InteropAppCheckTokenProvider = appCheck
        installDeferredRecaptchaIfNeeded(context, appCheck)

        val result = withTimeoutOrNull(TOKEN_TIMEOUT_MS) {
            tokenProvider.limitedUseToken.await()
        }
        if (isValidAppCheckJwt(result?.token)) {
            return@withLock AppCheckTokenStatus(
                validJwt = true,
                mode = currentAppCheckMode
            )
        }

        val errDetails = extractErrorDetails(result)
            ?: if (result == null) "Timed out waiting for fresh limited-use ${currentAppCheckMode.label} token" else null
        if (errDetails != null) {
            Log.w(TAG, "Limited-use App Check token invalid (${currentAppCheckMode.label}): $errDetails")
        }

        AppCheckTokenStatus(
            validJwt = false,
            mode = currentAppCheckMode,
            failureReason = errDetails ?: "Invalid or empty limited-use token (${currentAppCheckMode.label})"
        )
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Log.w(TAG, "Limited-use App Check token request failed: ${e.message}")
        AppCheckTokenStatus(
            validJwt = false,
            mode = currentAppCheckMode,
            failureReason = e.message
        )
    }
}

/**
 * Verifies App Check token readiness. When [limitedUse] is true (default for Firebase AI calls),
 * always mints a fresh single-use token via [verifyLimitedUseAppCheckToken] instead of reading
 * cached standard tokens. Never caches or reuses a limited-use token.
 */
suspend fun ensureValidAppCheckToken(
    context: Context? = null,
    forceRefresh: Boolean = false,
    limitedUse: Boolean = true
): AppCheckTokenStatus {
    if (limitedUse) {
        return verifyLimitedUseAppCheckToken(context)
    }
    return tokenMutex.withLock {
        try {
            val appCheck = FirebaseAppCheck.getInstance()
            val tokenProvider: InteropAppCheckTokenProvider = appCheck
            installDeferredRecaptchaIfNeeded(context, appCheck)

            val firstResult = withTimeoutOrNull(TOKEN_TIMEOUT_MS) {
                tokenProvider.getToken(forceRefresh).await()
            }
            if (isValidAppCheckJwt(firstResult?.token)) {
                return@withLock AppCheckTokenStatus(
                    validJwt = true,
                    mode = currentAppCheckMode
                )
            }

            val firstError = extractErrorDetails(firstResult)
                ?: if (firstResult == null) "Timed out waiting for ${currentAppCheckMode.label} token" else null
            if (firstError != null) {
                Log.w(TAG, "Initial App Check token invalid (${currentAppCheckMode.label}): $firstError")
            }

            if (isRetryManagerBackoffOrRejection(firstError)) {
                return@withLock AppCheckTokenStatus(
                    validJwt = false,
                    mode = currentAppCheckMode,
                    failureReason = firstError
                )
            }

            if (context != null) {
                val persistenceKey = runCatching { FirebaseApp.getInstance().persistenceKey }.getOrNull()
                if (persistenceKey != null) {
                    clearTokenCacheSync(context, persistenceKey)
                }
            }

            delay(450L)
            val retryResult = withTimeoutOrNull(TOKEN_TIMEOUT_MS) {
                tokenProvider.getToken(true).await()
            }
            val valid = isValidAppCheckJwt(retryResult?.token)
            val rawRetryError = if (valid) null else extractErrorDetails(retryResult)
            val effectiveError = when {
                valid -> null
                rawRetryError != null && !rawRetryError.contains("too many attempts", ignoreCase = true) -> rawRetryError
                firstError != null -> firstError
                else -> rawRetryError
            }
            if (!valid && effectiveError != null) {
                Log.w(TAG, "Retry App Check token still invalid (${currentAppCheckMode.label}): $effectiveError")
            }
            AppCheckTokenStatus(
                validJwt = valid,
                mode = currentAppCheckMode,
                recoveredProvider = false,
                failureReason = if (valid) null else (effectiveError ?: "Dummy or empty token (${currentAppCheckMode.label})")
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
}

suspend fun warmUpAppCheck(context: Context) {
    // Only install deferred reCAPTCHA provider once network is available.
    // Never pre-fetch or cache limited-use App Check tokens here: Firebase AI fetches a fresh
    // single-use limited-use token per request.
    if (currentAppCheckMode == AppCheckProviderMode.RECAPTCHA && hasValidatedInternet(context)) {
        runCatching {
            installDeferredRecaptchaIfNeeded(context, FirebaseAppCheck.getInstance())
        }
    }
}

suspend fun forceRefreshAppCheckToken(context: Context? = null): Boolean {
    return verifyLimitedUseAppCheckToken(context = context).validJwt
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
