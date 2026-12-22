package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.legal.LegalDocType
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.openExternalWebUrl
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.LegalDocumentDialog
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appPrimaryButtonColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConsentGateScreen(
    language: AppLanguage,
    strings: UiStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onAccept: (analyticsOptIn: Boolean) -> Unit,
    onExitApp: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showDeclineDialog by rememberSaveable { mutableStateOf(false) }
    var activeLegalDoc by remember { mutableStateOf<LegalDocType?>(null) }
    val scrollState = rememberScrollState()

    // System Back must never bypass the consent gate; open the exit confirmation dialog instead.
    BackHandler(enabled = !showDeclineDialog && activeLegalDoc == null) {
        showDeclineDialog = true
    }

    val privacyPolicyUrl = BuildConfig.PRIVACY_POLICY_URL
    val termsOfUseUrl = BuildConfig.TERMS_OF_USE_URL
    val washColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
    val surfaceBg = MaterialTheme.colorScheme.background

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceBg)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(washColor, Color.Transparent),
                        center = Offset(size.width * 0.18f, size.height * 0.14f),
                        radius = size.maxDimension * 0.58f
                    ),
                    center = Offset(size.width * 0.18f, size.height * 0.14f),
                    radius = size.maxDimension * 0.58f
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("consent_gate_screen")
    ) {
        val isCompactHeight = maxHeight < 700.dp
        val contentMaxWidth = 480.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = contentMaxWidth),
                    horizontalAlignment = Alignment.Start
                ) {
                    Spacer(modifier = Modifier.height(if (isCompactHeight) 12.dp else 20.dp))

                    LanguageTogglePill(
                        currentLanguage = language,
                        strings = strings,
                        onSelectLanguage = onLanguageChange
                    )

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 28.dp else 48.dp))

                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        ConsentLogoBadge(contentDescription = strings.appTitle)
                    }

                    Spacer(modifier = Modifier.height(if (isCompactHeight) 20.dp else 28.dp))

                    Text(
                        text = strings.consentTitle,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 24.sp,
                            lineHeight = 38.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() }
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = strings.consentSubtitle,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            lineHeight = 23.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(
                            onClick = { activeLegalDoc = LegalDocType.TERMS_OF_USE },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = strings.consentTermsLinkLabel }
                                .testTag("consent_terms_link_btn")
                        ) {
                            Text(
                                text = strings.consentTermsLinkLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        TextButton(
                            onClick = { activeLegalDoc = LegalDocType.PRIVACY_POLICY },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .semantics { contentDescription = strings.consentPrivacyLinkLabel }
                                .testTag("consent_privacy_link_btn")
                        ) {
                            Text(
                                text = strings.consentPrivacyLinkLabel,
                                style = MaterialTheme.typography.labelLarge.copy(
                                    textDecoration = TextDecoration.Underline,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (scrollState.canScrollForward) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = contentMaxWidth),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = { onAccept(false) },
                        shape = RoundedCornerShape(18.dp),
                        colors = appPrimaryButtonColors(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                        modifier = Modifier
                            .heightIn(min = 52.dp)
                            .testTag("consent_accept_button")
                    ) {
                        Text(
                            text = strings.consentAcceptContinueBtn,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }

    if (showDeclineDialog) {
        AlertDialog(
            onDismissRequest = { showDeclineDialog = false },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("consent_decline_dialog"),
            icon = {
                Icon(
                    imageVector = AppIcons.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = {
                Text(
                    text = strings.consentDeclineDialogTitle,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            },
            text = {
                Text(
                    text = strings.consentDeclineDialogBody,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = { showDeclineDialog = false },
                    colors = appPrimaryButtonColors(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("consent_decline_review_btn")
                ) {
                    Text(strings.consentReviewAgainBtn)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeclineDialog = false
                        onExitApp()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("consent_decline_exit_btn")
                ) {
                    Text(
                        text = strings.consentExitAppBtn,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
    }

    activeLegalDoc?.let { docType ->
        LegalDocumentDialog(
            docType = docType,
            initialLanguage = language,
            strings = strings,
            webUrl = if (docType == LegalDocType.PRIVACY_POLICY) privacyPolicyUrl else termsOfUseUrl,
            onOpenWebUrl = { url -> openExternalWebUrl(context, url) },
            onDismiss = { activeLegalDoc = null }
        )
    }
}

@Composable
private fun ConsentLogoBadge(
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        modifier = modifier
            .size(72.dp)
            .testTag("consent_app_logo")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.Sprout,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
    }
}
