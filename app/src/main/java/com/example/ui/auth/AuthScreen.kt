package com.example.ui.auth

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.legal.LegalDocType
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.openExternalWebUrl
import com.example.ui.components.LanguageTogglePill
import com.example.ui.components.LegalDocumentDialog
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.standardTonalSurfaceColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(
    language: AppLanguage,
    strings: UiStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPrivacyPolicy: (() -> Unit)? = null,
    onOpenTermsOfUse: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { androidx.credentials.CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activeLegalDoc by remember { mutableStateOf<LegalDocType?>(null) }
    var isDisposed by remember { mutableStateOf(false) }
    val scrollState = rememberScrollState()

    DisposableEffect(Unit) {
        onDispose { isDisposed = true }
    }

    val startSignIn = {
        isLoading = true
        errorMessage = null
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                if (!isDisposed) {
                    isLoading = false
                }
                onAuthSuccess()
            },
            onAuthError = { msg ->
                if (!isDisposed) {
                    isLoading = false
                    errorMessage = msg
                }
            },
            scope = scope,
            onAuthCancelled = {
                if (!isDisposed) {
                    isLoading = false
                }
            }
        )
    }

    val washColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(washColor, Color.Transparent),
                        center = Offset(size.width * 0.82f, size.height * 0.14f),
                        radius = size.maxDimension * 0.56f
                    ),
                    center = Offset(size.width * 0.82f, size.height * 0.14f),
                    radius = size.maxDimension * 0.56f
                )
            }
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("auth_screen")
    ) {
        val isExpanded = maxWidth >= 840.dp
        val maxContentWidth = if (isExpanded) 1040.dp else 540.dp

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
                        .widthIn(max = maxContentWidth),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    Spacer(modifier = Modifier.height(4.dp))

                    AuthTopBrandBar(
                        language = language,
                        strings = strings,
                        onLanguageChange = onLanguageChange
                    )

                    if (isExpanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("auth_tablet_two_pane"),
                            horizontalArrangement = Arrangement.spacedBy(32.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(20.dp)
                            ) {
                                AuthTitleSection(strings = strings)
                                AuthIllustration(modifier = Modifier.fillMaxWidth())
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                AuthFeaturesCard(strings = strings)
                                AuthErrorBanner(errorMessage = errorMessage)
                                AuthLegalLinksRow(
                                    strings = strings,
                                    onPrivacyClick = {
                                        if (onOpenPrivacyPolicy != null) onOpenPrivacyPolicy() else activeLegalDoc = LegalDocType.PRIVACY_POLICY
                                    },
                                    onTermsClick = {
                                        if (onOpenTermsOfUse != null) onOpenTermsOfUse() else activeLegalDoc = LegalDocType.TERMS_OF_USE
                                    }
                                )
                            }
                        }
                    } else {
                        AuthTitleSection(strings = strings)
                        AuthIllustration(modifier = Modifier.fillMaxWidth())
                        AuthFeaturesCard(strings = strings)
                        AuthErrorBanner(errorMessage = errorMessage)
                        AuthLegalLinksRow(
                            strings = strings,
                            onPrivacyClick = {
                                if (onOpenPrivacyPolicy != null) onOpenPrivacyPolicy() else activeLegalDoc = LegalDocType.PRIVACY_POLICY
                            },
                            onTermsClick = {
                                if (onOpenTermsOfUse != null) onOpenTermsOfUse() else activeLegalDoc = LegalDocType.TERMS_OF_USE
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }

            if (scrollState.canScrollForward) {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)
                )
            }

            // Pinned bottom-right primary rounded action button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = maxContentWidth),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    GoogleSignInCtaButton(
                        isLoading = isLoading,
                        strings = strings,
                        onClick = startSignIn
                    )
                }
            }
        }
    }

    activeLegalDoc?.let { docType ->
        val webUrl = when (docType) {
            LegalDocType.PRIVACY_POLICY -> BuildConfig.PRIVACY_POLICY_URL
            LegalDocType.TERMS_OF_USE -> BuildConfig.TERMS_OF_USE_URL
        }
        LegalDocumentDialog(
            docType = docType,
            initialLanguage = language,
            strings = strings,
            webUrl = webUrl,
            onOpenWebUrl = { url -> openExternalWebUrl(context, url) },
            onDismiss = { activeLegalDoc = null }
        )
    }
}

@Composable
private fun AuthTitleSection(strings: UiStrings) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = strings.authHeadline,
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }
        )
        Text(
            text = strings.authSubhead,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AuthIllustration(modifier: Modifier = Modifier) {
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Box(
        modifier = modifier
            .padding(vertical = 8.dp)
            .testTag("auth_hero_card"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.size(164.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = center
                drawCircle(
                    color = primaryContainer.copy(alpha = 0.55f),
                    radius = size.minDimension * 0.48f,
                    center = c
                )
                drawCircle(
                    color = tertiaryContainer.copy(alpha = 0.55f),
                    radius = size.minDimension * 0.22f,
                    center = Offset(size.width * 0.78f, size.height * 0.24f)
                )
                drawCircle(
                    color = primaryContainer.copy(alpha = 0.90f),
                    radius = size.minDimension * 0.34f,
                    center = c
                )
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.Sprout,
                    contentDescription = null,
                    tint = onPrimary,
                    modifier = Modifier.size(38.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AuthLegalLinksRow(
    strings: UiStrings,
    onPrivacyClick: () -> Unit,
    onTermsClick: () -> Unit
) {
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_legal_links_row"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        TextButton(
            onClick = onPrivacyClick,
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("auth_privacy_link_button")
        ) {
            Text(
                text = strings.menuPrivacyPolicy,
                style = MaterialTheme.typography.labelLarge.copy(
                    textDecoration = TextDecoration.Underline,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
        TextButton(
            onClick = onTermsClick,
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("auth_terms_link_button")
        ) {
            Text(
                text = strings.menuTermsOfUse,
                style = MaterialTheme.typography.labelLarge.copy(
                    textDecoration = TextDecoration.Underline,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
private fun AuthTopBrandBar(
    language: AppLanguage,
    strings: UiStrings,
    onLanguageChange: (AppLanguage) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.Sprout,
                    contentDescription = strings.appTitle,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(22.dp)
                )
            }
            Text(
                text = strings.appTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        LanguageTogglePill(
            currentLanguage = language,
            strings = strings,
            onSelectLanguage = onLanguageChange
        )
    }
}

@Composable
private fun AuthFeaturesCard(strings: UiStrings) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = standardTonalSurfaceColor(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_features_card")
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AuthFeatureRow(
                icon = AppIcons.Camera,
                text = strings.authFeature1
            )
            AuthFeatureRow(
                icon = AppIcons.Languages,
                text = strings.authFeature2
            )
            AuthFeatureRow(
                icon = AppIcons.CloudCheck,
                text = strings.authFeature3
            )
        }
    }
}

@Composable
private fun AuthErrorBanner(errorMessage: String?) {
    if (errorMessage == null) return
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_error_banner")
    ) {
        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(16.dp)
        )
    }
}

@Composable
private fun GoogleSignInCtaButton(
    isLoading: Boolean,
    strings: UiStrings,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = !isLoading,
        shape = RoundedCornerShape(18.dp),
        colors = appPrimaryButtonColors(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        modifier = Modifier
            .heightIn(min = 54.dp)
            .testTag("google_sign_in_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.5.dp
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = strings.signingIn,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        } else {
            Icon(
                imageVector = AppIcons.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = strings.signInWithGoogle,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    text: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
