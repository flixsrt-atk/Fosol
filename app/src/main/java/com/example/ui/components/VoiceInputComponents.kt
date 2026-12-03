package com.example.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons

@Composable
fun rememberVoiceDictationTrigger(
    language: AppLanguage,
    isOnline: Boolean,
    strings: UiStrings,
    focusRequester: FocusRequester? = null,
    onTextRecognized: (String) -> Unit
): () -> Unit {
    val context = LocalContext.current
    val keyboardController = LocalSoftwareKeyboardController.current

    fun openKeyboardFallback() {
        focusRequester?.requestFocus()
        keyboardController?.show()
        Toast.makeText(context, strings.voiceOfflineFallbackTip, Toast.LENGTH_LONG).show()
    }

    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                onTextRecognized(spoken)
            }
        } else if (result.resultCode != Activity.RESULT_CANCELED) {
            openKeyboardFallback()
        }
    }

    return remember(language, isOnline, strings) {
        {
            val primaryLocale = if (language == AppLanguage.BANGLA) "bn-BD" else "en-US"
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, primaryLocale)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, primaryLocale)
                putExtra(
                    "android.speech.extra.EXTRA_ADDITIONAL_LANGUAGES",
                    arrayOf("bn-BD", "bn-IN", "en-US")
                )
                putExtra(RecognizerIntent.EXTRA_PROMPT, strings.voiceDialogPrompt)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                if (!isOnline) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
            }
            try {
                launcher.launch(intent)
            } catch (_: ActivityNotFoundException) {
                openKeyboardFallback()
            } catch (_: Exception) {
                openKeyboardFallback()
            }
        }
    }
}

@Composable
fun VoiceOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    language: AppLanguage,
    isOnline: Boolean,
    strings: UiStrings,
    modifier: Modifier = Modifier,
    labelText: String? = null,
    placeholderText: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    maxLines: Int = if (singleLine) 1 else 3,
    maxLength: Int? = null,
    showClearButton: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    shape: RoundedCornerShape = RoundedCornerShape(16.dp),
    testTagPrefix: String = "voice_field"
) {
    val focusRequester = remember { FocusRequester() }
    val triggerVoice = rememberVoiceDictationTrigger(
        language = language,
        isOnline = isOnline,
        strings = strings,
        focusRequester = focusRequester
    ) { spoken ->
        val merged = if (value.isBlank()) spoken else "${value.trimEnd()} $spoken"
        onValueChange(if (maxLength != null) merged.take(maxLength) else merged)
    }

    OutlinedTextField(
        value = value,
        onValueChange = { next ->
            onValueChange(if (maxLength != null) next.take(maxLength) else next)
        },
        textStyle = MaterialTheme.typography.bodyLarge,
        label = labelText?.let { text ->
            { Text(text, style = MaterialTheme.typography.labelLarge) }
        },
        placeholder = placeholderText?.let { text ->
            {
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }
        },
        leadingIcon = leadingIcon,
        trailingIcon = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(end = 6.dp)
            ) {
                if (showClearButton && value.isNotEmpty()) {
                    IconButton(onClick = { onValueChange("") }) {
                        Icon(
                            imageVector = AppIcons.Close,
                            contentDescription = strings.close
                        )
                    }
                }
                IconButton(
                    onClick = triggerVoice,
                    modifier = Modifier.testTag("${testTagPrefix}_mic")
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.Mic,
                            contentDescription = strings.voiceInputContentDesc,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = MaterialTheme.colorScheme.onSurface,
            unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
            unfocusedLabelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            unfocusedPlaceholderColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
            unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline,
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface
        ),
        singleLine = singleLine,
        maxLines = maxLines,
        keyboardOptions = keyboardOptions,
        shape = shape,
        modifier = modifier.focusRequester(focusRequester)
    )
}
