package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.legal.ConsentState
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.DangerButtonOnRed
import com.example.ui.theme.DangerButtonRed
import com.example.ui.theme.DangerCardDarkBg
import com.example.ui.theme.DangerCardDarkBody
import com.example.ui.theme.DangerCardDarkBorder
import com.example.ui.theme.DangerCardDarkIcon
import com.example.ui.theme.DangerCardDarkIconBg
import com.example.ui.theme.DangerCardDarkTitle
import com.example.ui.theme.DangerCardLightBg
import com.example.ui.theme.DangerCardLightBody
import com.example.ui.theme.DangerCardLightBorder
import com.example.ui.theme.DangerCardLightIcon
import com.example.ui.theme.DangerCardLightIconBg
import com.example.ui.theme.DangerCardLightTitle
import com.example.ui.theme.LocalUseDarkTheme
import com.example.ui.theme.standardTonalSurfaceColor
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TermsAndPrivacyDialog(
    consentState: ConsentState,
    language: AppLanguage,
    strings: UiStrings,
    onToggleAnalytics: (Boolean) -> Unit,
    onOpenTermsOfUse: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onWithdrawConsent: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isDark = LocalUseDarkTheme.current
    val cardBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
    val withdrawBg = if (isDark) DangerCardDarkBg else DangerCardLightBg
    val withdrawBorder = if (isDark) DangerCardDarkBorder else DangerCardLightBorder
    val withdrawIconBg = if (isDark) DangerCardDarkIconBg else DangerCardLightIconBg
    val withdrawIconTint = if (isDark) DangerCardDarkIcon else DangerCardLightIcon
    val withdrawTitleInk = if (isDark) DangerCardDarkTitle else DangerCardLightTitle
    val withdrawBodyInk = if (isDark) DangerCardDarkBody else DangerCardLightBody
    var showFontLicenses by remember { mutableStateOf(false) }
    val formattedAcceptedDate = remember(consentState.acceptedAtEpochMs, language) {
        if (consentState.acceptedAtEpochMs <= 0L) {
            " - "
        } else {
            val locale = if (language == AppLanguage.BANGLA) {
                Locale.Builder().setLanguage("bn").setRegion("BD").build()
            } else {
                Locale.ENGLISH
            }
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
                .format(Date(consentState.acceptedAtEpochMs))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("terms_and_privacy_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.ArrowBack,
                            contentDescription = strings.legalCloseBtn,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = strings.termsPrivacyTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = standardTonalSurfaceColor(),
                    border = cardBorder,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("terms_privacy_status_card")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = strings.termsPrivacyAcceptedVersionFmt.format(consentState.termsVersion),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = strings.termsPrivacyAcceptedDateFmt.format(formattedAcceptedDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Settings-style grouped rows: icon, title, one-line muted subtitle
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = standardTonalSurfaceColor(),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        SettingsStyleDialogRow(
                            icon = AppIcons.BookOpen,
                            title = strings.menuTermsOfUse,
                            subtitle = strings.legalOfflineBadge,
                            onClick = onOpenTermsOfUse,
                            testTag = "terms_privacy_open_terms_btn"
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        SettingsStyleDialogRow(
                            icon = AppIcons.ShieldCheck,
                            title = strings.menuPrivacyPolicy,
                            subtitle = strings.legalOfflineBadge,
                            onClick = onOpenPrivacyPolicy,
                            testTag = "terms_privacy_open_privacy_btn"
                        )
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        SettingsStyleDialogRow(
                            icon = AppIcons.Info,
                            title = strings.fontLicensesBtn,
                            subtitle = "SIL Open Font License 1.1",
                            onClick = { showFontLicenses = true },
                            testTag = "terms_privacy_font_licenses_btn"
                        )
                    }
                }

                Text(
                    text = strings.termsPrivacyAnalyticsTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 4.dp, top = 2.dp)
                )

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = standardTonalSurfaceColor(),
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.consentAnalyticsToggleLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = strings.consentAnalyticsToggleSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = consentState.analyticsEnabled,
                            onCheckedChange = onToggleAnalytics,
                            modifier = Modifier.testTag("terms_privacy_analytics_toggle")
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = withdrawBg,
                    border = BorderStroke(1.2.dp, withdrawBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("terms_privacy_withdraw_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(withdrawIconBg),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.AlertTriangle,
                                    contentDescription = null,
                                    tint = withdrawIconTint,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = strings.termsPrivacyWithdrawTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = withdrawTitleInk,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                                Text(
                                    text = strings.termsPrivacyWithdrawDesc,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = withdrawBodyInk
                                )
                            }
                        }
                        Button(
                            onClick = onWithdrawConsent,
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = DangerButtonRed,
                                contentColor = DangerButtonOnRed
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("terms_privacy_withdraw_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.Trash,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.termsPrivacyWithdrawBtn,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("terms_privacy_close_button")
            ) {
                Text(
                    text = strings.legalCloseBtn,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    )

    if (showFontLicenses) {
        FontLicensesDialog(
            strings = strings,
            context = context,
            onDismiss = { showFontLicenses = false }
        )
    }
}

@Composable
private fun SettingsStyleDialogRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = AppIcons.ArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
internal fun FontLicensesDialog(
    strings: UiStrings,
    context: android.content.Context,
    onDismiss: () -> Unit
) {
    val kalpurushLicense = remember(context) {
        runCatching {
            context.assets.open("licenses/kalpurush_ofl.txt").bufferedReader().use { it.readText() }
        }.getOrDefault("SIL Open Font License 1.1 (Kalpurush)")
    }
    val googleSansFlexLicense = remember(context) {
        runCatching {
            context.assets.open("licenses/google_sans_flex_ofl.txt").bufferedReader().use { it.readText() }
        }.getOrDefault("SIL Open Font License 1.1 (Google Sans Flex)")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("font_licenses_dialog"),
        title = {
            Text(
                text = strings.fontLicensesDialogTitle,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LicenseTextCard(
                    title = strings.fontLicensesGoogleSansFlexTitle,
                    body = googleSansFlexLicense,
                    testTag = "font_license_google_sans_flex"
                )
                LicenseTextCard(
                    title = strings.fontLicensesKalpurushTitle,
                    body = kalpurushLicense,
                    testTag = "font_license_kalpurush"
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("font_licenses_close_button")
            ) {
                Text(strings.legalCloseBtn)
            }
        }
    )
}

@Composable
private fun LicenseTextCard(
    title: String,
    body: String,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = standardTonalSurfaceColor(),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = body.trim(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
