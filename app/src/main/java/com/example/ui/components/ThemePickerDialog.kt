package com.example.ui.components

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.data.repository.ThemePreset
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.ForestEmerald
import com.example.ui.theme.InkDark
import com.example.ui.theme.PureCard
import com.example.ui.theme.appCardBorder
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.extractSeedFromUri
import com.example.ui.theme.readSystemWallpaperSeedArgb
import com.example.ui.theme.standardTonalSurfaceColor
import kotlinx.coroutines.launch

private data class PaletteOptionItem(
    val source: ColorSource,
    val label: String,
    val swatchColor: Color,
    val tag: String
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemePickerDialog(
    currentPreference: AppThemePreference,
    strings: UiStrings,
    onSelectPreference: (AppThemePreference) -> Unit,
    onDismiss: () -> Unit,
    wallpaperSeedProvider: (Context) -> Int? = ::readSystemWallpaperSeedArgb
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val providedWallpaperSeed = wallpaperSeedProvider(context)
    var wallpaperSeed by remember(providedWallpaperSeed) {
        mutableStateOf(providedWallpaperSeed)
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        DisposableEffect(context, wallpaperSeedProvider) {
            val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
            val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    wallpaperSeed = colors?.primaryColor?.toArgb()
                        ?: wallpaperSeedProvider(context)
                }
            }
            if (wm != null) {
                runCatching {
                    wm.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
                }
            }
            onDispose {
                if (wm != null) {
                    runCatching { wm.removeOnColorsChangedListener(listener) }
                }
            }
        }
    }

    var isExtractingImage by remember { mutableStateOf(false) }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isExtractingImage = true
            scope.launch {
                val seed = extractSeedFromUri(context, uri)
                isExtractingImage = false
                if (seed != null) {
                    onSelectPreference(
                        currentPreference.copy(colorSource = ColorSource.Photo(seed))
                    )
                }
            }
        }
    }

    val paletteOptions = remember(strings) {
        listOf(
            PaletteOptionItem(
                source = ColorSource.Botanical,
                label = strings.themePresetBotanical,
                swatchColor = ForestEmerald,
                tag = "theme_swatch_botanical"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.OCEAN),
                label = strings.themePresetOcean,
                swatchColor = Color(ThemePreset.OCEAN.seedArgb),
                tag = "theme_swatch_ocean"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.AMBER),
                label = strings.themePresetAmber,
                swatchColor = Color(ThemePreset.AMBER.seedArgb),
                tag = "theme_swatch_amber"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.BERRY),
                label = strings.themePresetBerry,
                swatchColor = Color(ThemePreset.BERRY.seedArgb),
                tag = "theme_swatch_berry"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.VIOLET),
                label = strings.themePresetViolet,
                swatchColor = Color(ThemePreset.VIOLET.seedArgb),
                tag = "theme_swatch_violet"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.SLATE),
                label = strings.themePresetSlate,
                swatchColor = Color(ThemePreset.SLATE.seedArgb),
                tag = "theme_swatch_slate"
            )
        )
    }

    val photoSeed = (currentPreference.colorSource as? ColorSource.Photo)?.seedArgb

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        titleContentColor = MaterialTheme.colorScheme.onSurface,
        textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        color = MaterialTheme.colorScheme.onSurface,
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
                verticalArrangement = Arrangement.spacedBy(14.dp)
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
                        color = standardTonalSurfaceColor(),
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

                // In-app Text Size Selector: Normal / Large / Extra large
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = strings.themeTextSizeLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = standardTonalSurfaceColor(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            BrightnessOptionChip(
                                label = strings.themeTextSizeNormal,
                                selected = currentPreference.textScale == AppTextScale.NORMAL,
                                onClick = {
                                    onSelectPreference(
                                        currentPreference.copy(textScale = AppTextScale.NORMAL)
                                    )
                                },
                                tag = "text_scale_normal",
                                modifier = Modifier.weight(1f)
                            )
                            BrightnessOptionChip(
                                label = strings.themeTextSizeLarge,
                                selected = currentPreference.textScale == AppTextScale.LARGE,
                                onClick = {
                                    onSelectPreference(
                                        currentPreference.copy(textScale = AppTextScale.LARGE)
                                    )
                                },
                                tag = "text_scale_large",
                                modifier = Modifier.weight(1f)
                            )
                            BrightnessOptionChip(
                                label = strings.themeTextSizeExtraLarge,
                                selected = currentPreference.textScale == AppTextScale.EXTRA_LARGE,
                                onClick = {
                                    onSelectPreference(
                                        currentPreference.copy(textScale = AppTextScale.EXTRA_LARGE)
                                    )
                                },
                                tag = "text_scale_extra_large",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 6-Swatch Botanical + Preset Color Palette
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.themeColorPaletteLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        paletteOptions.forEach { option ->
                            val isSelected = currentPreference.colorSource == option.source
                            PaletteSwatchOption(
                                label = option.label,
                                swatchColor = option.swatchColor,
                                selected = isSelected,
                                onClick = {
                                    onSelectPreference(currentPreference.copy(colorSource = option.source))
                                },
                                tag = option.tag
                            )
                        }
                    }
                }

                // Wallpaper colors (auto)
                val wallpaperAvailable = wallpaperSeed != null
                val wallpaperSelected = currentPreference.colorSource == ColorSource.SystemWallpaper
                ThemeOptionRowCard(
                    title = strings.themeModeSystemWallpaperTitle,
                    subtitle = if (wallpaperAvailable) {
                        strings.themeModeSystemWallpaperDesc
                    } else {
                        strings.themeModeSystemWallpaperEmpty
                    },
                    icon = AppIcons.Palette,
                    selected = wallpaperSelected && wallpaperAvailable,
                    enabled = wallpaperAvailable,
                    colorDotArgb = wallpaperSeed,
                    colorDotTag = "theme_mode_system_wallpaper_color_dot",
                    onClick = {
                        if (wallpaperAvailable) {
                            onSelectPreference(
                                currentPreference.copy(colorSource = ColorSource.SystemWallpaper)
                            )
                        }
                    },
                    tag = "theme_mode_system_wallpaper"
                )

                // Take colors from a photo
                val photoSelected = photoSeed != null
                ThemeOptionRowCard(
                    title = strings.themePickPhotoTitle,
                    subtitle = strings.themePickPhotoDesc,
                    icon = AppIcons.Gallery,
                    selected = photoSelected,
                    enabled = !isExtractingImage,
                    isLoading = isExtractingImage,
                    colorDotArgb = photoSeed,
                    colorDotTag = "theme_photo_color_dot",
                    onClick = {
                        pickPhotoLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    tag = "theme_pick_wallpaper_image"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(14.dp),
                colors = appPrimaryButtonColors(),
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
private fun PaletteSwatchOption(
    label: String,
    swatchColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .width(74.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerLow
            )
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp)
            )
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(swatchColor)
                .border(
                    width = if (selected) 2.5.dp else 1.2.dp,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                )
        ) {
            if (selected) {
                val checkTint = if (swatchColor.luminance() > 0.45f) InkDark else PureCard
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = label,
                    tint = checkTint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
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
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        },
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.RadioButton
            )
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = AppIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ThemeOptionRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    selected: Boolean,
    enabled: Boolean = true,
    isLoading: Boolean = false,
    colorDotArgb: Int? = null,
    colorDotTag: String = "",
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (selected) {
            BorderStroke(1.4.dp, MaterialTheme.colorScheme.primary)
        } else {
            appCardBorder()
        },
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.56f)
            .clip(RoundedCornerShape(18.dp))
            .selectable(
                selected = selected,
                enabled = enabled,
                onClick = onClick,
                role = Role.RadioButton
            )
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surface
                    )
                    .border(
                        width = 1.1.dp,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        shape = RoundedCornerShape(12.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (colorDotArgb != null) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color(colorDotArgb))
                        .border(1.2.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .then(if (colorDotTag.isNotEmpty()) Modifier.testTag(colorDotTag) else Modifier)
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = AppIcons.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}
