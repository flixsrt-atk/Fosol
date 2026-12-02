package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ThemeBrightnessMode
import com.example.data.repository.ThemeColorMode
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.ForestEmerald
import com.example.ui.theme.LocalUseDarkTheme
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.extractDominantPaletteFromUri
import com.example.ui.theme.readSystemWallpaperPalette
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemePickerDialog(
    currentPreference: AppThemePreference,
    strings: UiStrings,
    onSelectPreference: (AppThemePreference) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val useDark = LocalUseDarkTheme.current
    val systemPalette = remember(context, useDark) { readSystemWallpaperPalette(context, isDark = useDark) }
    var extractedSwatches by remember { mutableStateOf<List<Int>>(emptyList()) }
    var isExtractingImage by remember { mutableStateOf(false) }

    val pickWallpaperLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isExtractingImage = true
            scope.launch {
                val palette = extractDominantPaletteFromUri(context, uri)
                isExtractingImage = false
                if (palette != null) {
                    extractedSwatches = palette.swatchesArgb
                    onSelectPreference(
                        currentPreference.copy(
                            mode = ThemeColorMode.CUSTOM_COLOR,
                            customSeedArgb = palette.primaryArgb
                        )
                    )
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Palette,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = strings.themeDialogTitle,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.themeDialogSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Appearance Brightness Selector: Auto / Light / Dark
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.themeBrightnessLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = appCardBorder(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            BrightnessOptionChip(
                                label = strings.themeBrightnessSystem,
                                selected = currentPreference.brightnessMode == ThemeBrightnessMode.FOLLOW_SYSTEM,
                                onClick = {
                                    onSelectPreference(
                                        currentPreference.copy(brightnessMode = ThemeBrightnessMode.FOLLOW_SYSTEM)
                                    )
                                },
                                tag = "theme_brightness_system",
                                modifier = Modifier.weight(1f)
                            )
                            BrightnessOptionChip(
                                label = strings.themeBrightnessLight,
                                selected = currentPreference.brightnessMode == ThemeBrightnessMode.LIGHT,
                                onClick = {
                                    onSelectPreference(
                                        currentPreference.copy(brightnessMode = ThemeBrightnessMode.LIGHT)
                                    )
                                },
                                tag = "theme_brightness_light",
                                modifier = Modifier.weight(1f)
                            )
                            BrightnessOptionChip(
                                label = strings.themeBrightnessDark,
                                selected = currentPreference.brightnessMode == ThemeBrightnessMode.DARK,
                                onClick = {
                                    onSelectPreference(
                                        currentPreference.copy(brightnessMode = ThemeBrightnessMode.DARK)
                                    )
                                },
                                tag = "theme_brightness_dark",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Option 1: Botanical Sage (Default)
                ThemeOptionRowCard(
                    title = strings.themeModeSageTitle,
                    subtitle = strings.themeModeSageDesc,
                    swatchesArgb = listOf(ForestEmerald.toArgb(), 0xFF4F7B6C.toInt()),
                    selected = currentPreference.mode == ThemeColorMode.SAGE_DEFAULT,
                    onClick = {
                        onSelectPreference(
                            currentPreference.copy(mode = ThemeColorMode.SAGE_DEFAULT, customSeedArgb = null)
                        )
                    },
                    tag = "theme_mode_sage"
                )

                // Option 2: System / Device Wallpaper Auto Color
                ThemeOptionRowCard(
                    title = strings.themeModeSystemWallpaperTitle,
                    subtitle = if (systemPalette != null) {
                        strings.themeModeSystemWallpaperDesc
                    } else {
                        strings.themeModeSystemWallpaperEmpty
                    },
                    swatchesArgb = systemPalette?.swatchesArgb ?: listOf(MaterialTheme.colorScheme.primary.toArgb()),
                    selected = currentPreference.mode == ThemeColorMode.SYSTEM_WALLPAPER,
                    onClick = {
                        onSelectPreference(
                            currentPreference.copy(
                                mode = ThemeColorMode.SYSTEM_WALLPAPER,
                                customSeedArgb = systemPalette?.primaryArgb
                            )
                        )
                    },
                    tag = "theme_mode_system_wallpaper"
                )

                // Option 3: Pick Any Wallpaper or Photo via Zero-Permission Photo Picker
                OutlinedButton(
                    onClick = {
                        pickWallpaperLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isExtractingImage,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("theme_pick_wallpaper_image")
                ) {
                    if (isExtractingImage) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = AppIcons.Gallery,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.themePickWallpaperBtn,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                if (extractedSwatches.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = strings.themeExtractedSwatchesLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            extractedSwatches.forEachIndexed { idx, argb ->
                                SwatchCircleButton(
                                    argb = argb,
                                    selected = currentPreference.mode == ThemeColorMode.CUSTOM_COLOR &&
                                        currentPreference.customSeedArgb == argb,
                                    onClick = {
                                        onSelectPreference(
                                            currentPreference.copy(
                                                mode = ThemeColorMode.CUSTOM_COLOR,
                                                customSeedArgb = argb
                                            )
                                        )
                                    },
                                    tag = "theme_extracted_swatch_$idx"
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("theme_dialog_done_button")
            ) {
                Text(
                    text = strings.themeDoneBtn,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
private fun BrightnessOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = modifier
            .heightIn(min = 42.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemeOptionRowCard(
    title: String,
    subtitle: String,
    swatchesArgb: List<Int>,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = appCardBorder(accent = selected),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                swatchesArgb.take(3).forEach { argb ->
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (selected) {
                Icon(
                    imageVector = AppIcons.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun SwatchCircleButton(
    argb: Int,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Color(argb))
                .border(
                    width = if (selected) 3.dp else 1.5.dp,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
            }
        }
    }
}
