package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.legal.LegalDocType
import com.example.data.legal.LegalDocumentCatalog
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.i18n.stringsFor
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appFilterChipBorder
import com.example.ui.theme.appFilterChipColors
import com.example.ui.theme.standardTonalSurfaceColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LegalDocumentDialog(
    docType: LegalDocType,
    initialLanguage: AppLanguage,
    strings: UiStrings,
    webUrl: String = docType.defaultWebUrl,
    isDraft: Boolean = BuildConfig.LEGAL_DRAFT,
    showWebLink: Boolean = BuildConfig.LEGAL_WEB_LINK_ENABLED,
    onOpenWebUrl: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var docLanguage by remember(docType, initialLanguage) { mutableStateOf(initialLanguage) }
    val doc = remember(context, docType) { LegalDocumentCatalog.loadDocument(context, docType) }
    val activeStrings = remember(docLanguage) { stringsFor(docLanguage) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("legal_document_dialog"),
        icon = {
            Icon(
                imageVector = if (docType == LegalDocType.PRIVACY_POLICY) AppIcons.ShieldCheck else AppIcons.BookOpen,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = doc?.title(docLanguage)
                        ?: if (docType == LegalDocType.PRIVACY_POLICY) activeStrings.menuPrivacyPolicy else activeStrings.menuTermsOfUse,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = activeStrings.legalOfflineBadge,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (isDraft) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier.testTag("legal_draft_badge")
                        ) {
                            Text(
                                text = activeStrings.legalDraftBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val isBn = docLanguage == AppLanguage.BANGLA
                    FilterChip(
                        selected = isBn,
                        onClick = { docLanguage = AppLanguage.BANGLA },
                        shape = RoundedCornerShape(50),
                        colors = appFilterChipColors(),
                        border = appFilterChipBorder(isBn),
                        label = { Text(strings.languagePillBn) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("legal_lang_bn_chip")
                    )
                    FilterChip(
                        selected = !isBn,
                        onClick = { docLanguage = AppLanguage.ENGLISH },
                        shape = RoundedCornerShape(50),
                        colors = appFilterChipColors(),
                        border = appFilterChipBorder(!isBn),
                        label = { Text("English") },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("legal_lang_en_chip")
                    )
                }

                if (doc != null) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = standardTonalSurfaceColor(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${activeStrings.legalEntityLabel}: ${doc.legalEntity}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${activeStrings.legalEffectiveDateLabel}: ${doc.effectiveDate} • ${activeStrings.legalVersionLabel}: ${doc.version}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    doc.sections.forEach { section ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("legal_section_${section.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = section.heading(docLanguage),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = section.body(docLanguage),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("legal_dialog_close_button")
            ) {
                Text(activeStrings.legalCloseBtn)
            }
        },
        dismissButton = {
            if (showWebLink && webUrl.startsWith("https://")) {
                TextButton(
                    onClick = { onOpenWebUrl(webUrl) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("legal_dialog_open_web_button")
                ) {
                    Icon(
                        imageVector = AppIcons.ExternalLink,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(activeStrings.legalOpenWebBtn)
                }
            }
        }
    )
}
