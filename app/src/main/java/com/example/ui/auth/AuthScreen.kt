package com.example.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.components.LanguageTogglePill
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.elevatedTonalSurfaceColor
import com.example.ui.theme.heroGradientColors
import com.example.ui.theme.standardTonalSurfaceColor

@Composable
fun AuthScreen(
    language: AppLanguage,
    strings: UiStrings,
    onLanguageChange: (AppLanguage) -> Unit,
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var isDisposed by remember { mutableStateOf(false) }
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

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("auth_screen")
    ) {
        val isExpanded = maxWidth >= 840.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = if (isExpanded) 1040.dp else 560.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Top brand + Bangla/EN pill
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
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        AuthHeroBannerCard(
                            strings = strings,
                            modifier = Modifier.weight(1.1f)
                        )
                        Column(
                            modifier = Modifier.weight(0.95f),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            AuthFeaturesCard(strings = strings)
                            AuthErrorBanner(errorMessage = errorMessage)
                            GoogleSignInCtaButton(
                                isLoading = isLoading,
                                strings = strings,
                                onClick = startSignIn
                            )
                        }
                    }
                } else {
                    AuthHeroBannerCard(strings = strings)
                    AuthFeaturesCard(strings = strings)
                    AuthErrorBanner(errorMessage = errorMessage)
                    Spacer(modifier = Modifier.height(2.dp))
                    GoogleSignInCtaButton(
                        isLoading = isLoading,
                        strings = strings,
                        onClick = startSignIn
                    )
                }
            }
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
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.Sprout,
                    contentDescription = strings.appTitle,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = strings.appTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = strings.appSubtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LanguageTogglePill(
            currentLanguage = language,
            strings = strings,
            onSelectLanguage = onLanguageChange
        )
    }
}

@Composable
private fun AuthHeroBannerCard(
    strings: UiStrings,
    modifier: Modifier = Modifier
) {
    val heroColors = heroGradientColors(MaterialTheme.colorScheme.primary)
    val heroOverlayInk = MaterialTheme.colorScheme.onPrimary

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = elevatedTonalSurfaceColor(),
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .testTag("auth_hero_card")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors = heroColors))
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    color = heroOverlayInk.copy(alpha = 0.16f),
                    radius = h * 0.42f,
                    center = Offset(w * 0.88f, h * 0.14f)
                )
                drawCircle(
                    color = heroOverlayInk.copy(alpha = 0.12f),
                    radius = h * 0.28f,
                    center = Offset(w * 0.88f, h * 0.14f),
                    style = Stroke(width = 2.5f)
                )
                val sweep = Path().apply {
                    moveTo(0f, h * 0.34f)
                    cubicTo(w * 0.32f, h * 0.20f, w * 0.68f, h * 0.42f, w, h * 0.24f)
                }
                drawPath(
                    path = sweep,
                    color = heroOverlayInk.copy(alpha = 0.18f),
                    style = Stroke(width = 3f, cap = StrokeCap.Round)
                )
            }
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = heroOverlayInk.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, heroOverlayInk.copy(alpha = 0.42f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Sparkles,
                                contentDescription = null,
                                tint = heroOverlayInk,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = strings.scanModeAutoLens,
                                style = MaterialTheme.typography.labelMedium,
                                color = heroOverlayInk,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Surface(
                        color = heroOverlayInk.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, heroOverlayInk.copy(alpha = 0.35f)),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = AppIcons.Leaf,
                                contentDescription = null,
                                tint = heroOverlayInk,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(topStart = 26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = strings.authHeadline,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = strings.authSubhead,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthFeaturesCard(strings: UiStrings) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = standardTonalSurfaceColor(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("auth_features_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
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
        shape = RoundedCornerShape(18.dp),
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
        shape = RoundedCornerShape(20.dp),
        colors = appPrimaryButtonColors(),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .testTag("google_sign_in_button")
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                color = MaterialTheme.colorScheme.onPrimary,
                strokeWidth = 2.5.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = strings.signingIn,
                style = MaterialTheme.typography.titleMedium
            )
        } else {
            Icon(
                imageVector = AppIcons.CheckCircle,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = strings.signInWithGoogle,
                style = MaterialTheme.typography.titleMedium,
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
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(22.dp)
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
