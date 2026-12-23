package com.example.ui.components

import android.app.WallpaperManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.data.repository.ThemePreset
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import com.example.ui.theme.appPrimaryButtonColors
import com.example.ui.theme.extractSeedFromUri
import com.example.ui.theme.readSystemWallpaperSeedArgb
import kotlinx.coroutines.launch

/**
 * Full-screen Material You "Theme & colour" screen.
 * Keeps Botanical green as the default theme while preserving full colour customization options.
 */
@Composable
fun ThemeAndColourScreen(
    currentPreference: AppThemePreference,
    strings: UiStrings,
    onSelectPreference: (AppThemePreference) -> Unit,
    onDismiss: () -> Unit,
    wallpaperSeedProvider: (Context) -> Int? = ::readSystemWallpaperSeedArgb
) {
    BackHandler(onBack = onDismiss)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val supportsSystemWallpaper = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1
    val providedWallpaperSeed = if (supportsSystemWallpaper) wallpaperSeedProvider(context) else null
    var wallpaperSeed by remember(providedWallpaperSeed) {
        mutableStateOf(providedWallpaperSeed)
    }

    if (supportsSystemWallpaper) {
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

    val corePaletteOptions = remember(strings) {
        listOf(
            PaletteOptionItem(
                source = ColorSource.Botanical,
                label = strings.themePresetBotanical,
                swatchColors = TriSwatchColors(
                    topHalf = Color(0xFF63D987),
                    bottomLeft = Color(0xFF1A3A24),
                    bottomRight = Color(0xFFFFC069)
                ),
                tag = "theme_swatch_botanical"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.OCEAN),
                label = strings.themePresetOcean,
                swatchColors = TriSwatchColors(
                    topHalf = Color(0xFF6ECFFF),
                    bottomLeft = Color(0xFF193545),
                    bottomRight = Color(0xFFFF9FB0)
                ),
                tag = "theme_swatch_ocean"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.AMBER),
                label = strings.themePresetAmber,
                swatchColors = TriSwatchColors(
                    topHalf = Color(0xFFFFB28A),
                    bottomLeft = Color(0xFF4B2B18),
                    bottomRight = Color(0xFFD0B4FF)
                ),
                tag = "theme_swatch_amber"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.BERRY),
                label = strings.themePresetBerry,
                swatchColors = TriSwatchColors(
                    topHalf = Color(0xFFFFA6CE),
                    bottomLeft = Color(0xFF43232D),
                    bottomRight = Color(0xFFD6FFF6)
                ),
                tag = "theme_swatch_berry"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.VIOLET),
                label = strings.themePresetViolet,
                swatchColors = TriSwatchColors(
                    topHalf = Color(0xFFC5C7FF),
                    bottomLeft = Color(0xFF2B2D47),
                    bottomRight = Color(0xFFECFFC8)
                ),
                tag = "theme_swatch_violet"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.SLATE),
                label = strings.themePresetSlate,
                swatchColors = TriSwatchColors(
                    topHalf = Color(0xFFAEC5D6),
                    bottomLeft = Color(0xFF22303B),
                    bottomRight = Color(0xFFF3E2C7)
                ),
                tag = "theme_swatch_slate"
            )
        )
    }

    val extraPaletteOptions = remember(strings) {
        listOf(
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.RED),
                label = strings.themePresetRed,
                swatchColors = deriveTriSwatchColors(ThemePreset.RED.seedArgb),
                tag = "theme_swatch_red"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.GREEN),
                label = strings.themePresetGreen,
                swatchColors = deriveTriSwatchColors(ThemePreset.GREEN.seedArgb),
                tag = "theme_swatch_green"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.TEAL),
                label = strings.themePresetTeal,
                swatchColors = deriveTriSwatchColors(ThemePreset.TEAL.seedArgb),
                tag = "theme_swatch_teal"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.INDIGO),
                label = strings.themePresetIndigo,
                swatchColors = deriveTriSwatchColors(ThemePreset.INDIGO.seedArgb),
                tag = "theme_swatch_indigo"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.PINK),
                label = strings.themePresetPink,
                swatchColors = deriveTriSwatchColors(ThemePreset.PINK.seedArgb),
                tag = "theme_swatch_pink"
            ),
            PaletteOptionItem(
                source = ColorSource.Preset(ThemePreset.YELLOW),
                label = strings.themePresetYellow,
                swatchColors = deriveTriSwatchColors(ThemePreset.YELLOW.seedArgb),
                tag = "theme_swatch_yellow"
            )
        )
    }

    val photoSeed = (currentPreference.colorSource as? ColorSource.Photo)?.seedArgb
    val followSystemOn = currentPreference.followSystem
    val moreColorsOn = currentPreference.moreColorOptionsExpanded

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        modifier = Modifier
            .fillMaxSize()
            .testTag("theme_and_colour_screen"),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("theme_back_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.ArrowBack,
                            contentDescription = strings.themeBackDesc,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = strings.themeDialogTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(start = 4.dp, end = 12.dp)
                    )
                }
                Text(
                    text = strings.themeDialogSubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 52.dp, end = 16.dp, bottom = 4.dp)
                )
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(50),
                        colors = appPrimaryButtonColors(),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("theme_dialog_done_button")
                    ) {
                        Text(
                            text = strings.themeDoneBtn,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // A) Appearance card: "Follow system" switch + conditional Light / Dark / Auto
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        ThemeSettingsSwitchRow(
                            icon = AppIcons.Contrast,
                            title = strings.themeFollowSystemTitle,
                            subtitle = strings.themeFollowSystemDesc,
                            checked = followSystemOn,
                            onCheckedChange = { checked ->
                                val nextBrightness = if (!checked &&
                                    currentPreference.brightnessMode == ThemeBrightnessMode.FOLLOW_SYSTEM
                                ) {
                                    ThemeBrightnessMode.AUTO
                                } else {
                                    currentPreference.brightnessMode
                                }
                                onSelectPreference(
                                    currentPreference.copy(
                                        followSystem = checked,
                                        brightnessMode = nextBrightness
                                    )
                                )
                            },
                            switchTag = "theme_follow_system_switch"
                        )

                        AnimatedVisibility(
                            visible = !followSystemOn,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                )
                                Text(
                                    text = strings.themeBrightnessModeSubtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        SegmentedOptionChip(
                                            label = strings.themeBrightnessLight,
                                            selected = currentPreference.brightnessMode == ThemeBrightnessMode.LIGHT,
                                            onClick = {
                                                onSelectPreference(
                                                    currentPreference.copy(
                                                        followSystem = false,
                                                        brightnessMode = ThemeBrightnessMode.LIGHT
                                                    )
                                                )
                                            },
                                            tag = "theme_brightness_light",
                                            modifier = Modifier.weight(1f)
                                        )
                                        SegmentedOptionChip(
                                            label = strings.themeBrightnessDark,
                                            selected = currentPreference.brightnessMode == ThemeBrightnessMode.DARK,
                                            onClick = {
                                                onSelectPreference(
                                                    currentPreference.copy(
                                                        followSystem = false,
                                                        brightnessMode = ThemeBrightnessMode.DARK
                                                    )
                                                )
                                            },
                                            tag = "theme_brightness_dark",
                                            modifier = Modifier.weight(1f)
                                        )
                                        SegmentedOptionChip(
                                            label = strings.themeBrightnessAuto,
                                            selected = currentPreference.brightnessMode == ThemeBrightnessMode.AUTO,
                                            onClick = {
                                                onSelectPreference(
                                                    currentPreference.copy(
                                                        followSystem = false,
                                                        brightnessMode = ThemeBrightnessMode.AUTO
                                                    )
                                                )
                                            },
                                            tag = "theme_brightness_auto",
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                                if (currentPreference.brightnessMode == ThemeBrightnessMode.AUTO) {
                                    Text(
                                        text = strings.themeBrightnessAutoHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("theme_brightness_auto_hint")
                                    )
                                }
                            }
                        }
                    }
                }

                // Text Size Selector (1.0x / 1.2x / 1.4x)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = strings.themeTextSizeLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SegmentedOptionChip(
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
                                SegmentedOptionChip(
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
                                SegmentedOptionChip(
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
                }

                // B) Core 6 colour swatches (Botanical green default + 5 optional accents)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = strings.themeColorPaletteLabel,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            corePaletteOptions.forEach { option ->
                                PaletteSwatchOption(
                                    label = option.label,
                                    swatchColors = option.swatchColors,
                                    selected = currentPreference.colorSource == option.source,
                                    onClick = {
                                        onSelectPreference(
                                            currentPreference.copy(colorSource = option.source)
                                        )
                                    },
                                    tag = option.tag
                                )
                            }
                        }
                    }
                }

                // C) "More colour options" switch (OFF by default)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        ThemeSettingsSwitchRow(
                            icon = AppIcons.Palette,
                            title = strings.themeMoreColorsTitle,
                            subtitle = strings.themeMoreColorsDesc,
                            checked = moreColorsOn,
                            onCheckedChange = { checked ->
                                onSelectPreference(
                                    currentPreference.copy(moreColorOptionsExpanded = checked)
                                )
                            },
                            switchTag = "theme_more_colors_switch"
                        )

                        AnimatedVisibility(
                            visible = moreColorsOn,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = strings.themeAdditionalColorsLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        extraPaletteOptions.chunked(3).forEach { rowOptions ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceEvenly,
                                                verticalAlignment = Alignment.Top
                                            ) {
                                                rowOptions.forEach { option ->
                                                    PaletteSwatchOption(
                                                        label = option.label,
                                                        swatchColors = option.swatchColors,
                                                        selected = currentPreference.colorSource == option.source,
                                                        onClick = {
                                                            onSelectPreference(
                                                                currentPreference.copy(colorSource = option.source)
                                                            )
                                                        },
                                                        tag = option.tag
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                )

                                CustomColourPickerSection(
                                    currentColorSource = currentPreference.colorSource,
                                    strings = strings,
                                    onApplyCustomSeed = { seedArgb ->
                                        onSelectPreference(
                                            currentPreference.copy(
                                                colorSource = ColorSource.Custom(seedArgb)
                                            )
                                        )
                                    }
                                )

                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                )

                                val wallpaperAvailable = supportsSystemWallpaper && wallpaperSeed != null
                                val wallpaperSelected = currentPreference.colorSource == ColorSource.SystemWallpaper
                                ThemeOptionRowCard(
                                    title = strings.themeModeSystemWallpaperTitle,
                                    subtitle = when {
                                        !supportsSystemWallpaper -> strings.themeWallpaperApiUnavailable
                                        wallpaperAvailable -> strings.themeModeSystemWallpaperDesc
                                        else -> strings.themeModeSystemWallpaperEmpty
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
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

/**
 * Compatibility entry point kept so existing callers/tests render the full-screen Theme & colour UI.
 */
@Composable
fun ThemePickerDialog(
    currentPreference: AppThemePreference,
    strings: UiStrings,
    onSelectPreference: (AppThemePreference) -> Unit,
    onDismiss: () -> Unit,
    wallpaperSeedProvider: (Context) -> Int? = ::readSystemWallpaperSeedArgb
) {
    ThemeAndColourScreen(
        currentPreference = currentPreference,
        strings = strings,
        onSelectPreference = onSelectPreference,
        onDismiss = onDismiss,
        wallpaperSeedProvider = wallpaperSeedProvider
    )
}
