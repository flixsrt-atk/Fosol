package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.example.ui.theme.AppIcons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun AppNavigationDrawerSheet(
    userName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
    upcomingReminderCount: Int,
    currentLanguage: AppLanguage,
    strings: UiStrings,
    onSelectLanguage: (AppLanguage) -> Unit,
    onOpenNearby: () -> Unit,
    onOpenReminderHub: () -> Unit,
    onOpenThemeAndColour: () -> Unit,
    onOpenLocalUnits: () -> Unit,
    onOpenTermsAndPrivacy: () -> Unit,
    onOpenPrivacyPolicy: () -> Unit,
    onOpenTermsOfUse: () -> Unit,
    onOpenAccountDeletion: () -> Unit,
    onOpenAbout: () -> Unit,
    onSignOutClick: () -> Unit,
    onOpenDebugLastError: (() -> Unit)? = null,
    onOpenDebugClassifierEval: (() -> Unit)? = null
) {
    ModalDrawerSheet(
        drawerContainerColor = MaterialTheme.colorScheme.surface,
        drawerContentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .widthIn(max = 328.dp)
            .fillMaxHeight()
            .testTag("app_navigation_drawer_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            // 1. Header: user photo, name, and email
            DrawerUserHeader(
                userName = userName,
                userEmail = userEmail,
                userPhotoUrl = userPhotoUrl,
                strings = strings
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Nearby
            DrawerActionItem(
                icon = AppIcons.MapPin,
                label = strings.menuNearbyShops,
                onClick = onOpenNearby,
                tag = "menu_item_nearby"
            )

            // 3. Reminders
            DrawerActionItem(
                icon = AppIcons.Bell,
                label = strings.menuReminders,
                onClick = onOpenReminderHub,
                tag = "menu_item_reminders",
                badge = if (upcomingReminderCount > 0) {
                    {
                        Badge(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("menu_reminders_badge")
                        ) {
                            Text(
                                text = if (upcomingReminderCount > 99) "99+" else "$upcomingReminderCount",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                } else null
            )

            // 4. Theme & colour
            DrawerActionItem(
                icon = AppIcons.Palette,
                label = strings.menuThemeAndColors,
                onClick = onOpenThemeAndColour,
                tag = "menu_item_theme"
            )

            // 5. Language (বাংলা / English toggle)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .testTag("drawer_language_row")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.Languages,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = strings.drawerLanguageTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    LanguageTogglePill(
                        currentLanguage = currentLanguage,
                        strings = strings,
                        onSelectLanguage = onSelectLanguage
                    )
                }
            }

            // Legacy three-dot action preserved: Local units & sprayer
            DrawerActionItem(
                icon = AppIcons.Flask,
                label = strings.menuLocalUnits,
                onClick = onOpenLocalUnits,
                tag = "menu_item_local_units"
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )

            // 6. Terms & Privacy
            DrawerActionItem(
                icon = AppIcons.ShieldCheck,
                label = strings.menuTermsAndPrivacy,
                onClick = onOpenTermsAndPrivacy,
                tag = "menu_item_terms_and_privacy"
            )

            // 7. Privacy Policy
            DrawerActionItem(
                icon = AppIcons.Info,
                label = strings.menuPrivacyPolicy,
                onClick = onOpenPrivacyPolicy,
                tag = "menu_item_privacy_policy"
            )

            // 8. Terms of Use
            DrawerActionItem(
                icon = AppIcons.BookOpen,
                label = strings.menuTermsOfUse,
                onClick = onOpenTermsOfUse,
                tag = "menu_item_terms_of_use"
            )

            // 9. Account & data (delete account)
            DrawerActionItem(
                icon = AppIcons.Trash,
                label = strings.menuAccountAndData,
                onClick = onOpenAccountDeletion,
                tag = "menu_item_account_data",
                tint = MaterialTheme.colorScheme.error,
                labelColor = MaterialTheme.colorScheme.error
            )

            // 10. About (wired for Task 7 About screen)
            DrawerActionItem(
                icon = AppIcons.Info,
                label = strings.menuAbout,
                onClick = onOpenAbout,
                tag = "menu_item_about"
            )

            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )

            // 11. Sign out (opens confirmation dialog)
            DrawerActionItem(
                icon = AppIcons.LogOut,
                label = strings.signOut,
                onClick = onSignOutClick,
                tag = "sign_out_button"
            )

            // 12. Last error (debug builds only) + preserved debug ML eval harness
            if (BuildConfig.DEBUG && (onOpenDebugLastError != null || onOpenDebugClassifierEval != null)) {
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
                if (onOpenDebugLastError != null) {
                    DrawerActionItem(
                        icon = AppIcons.AlertTriangle,
                        label = strings.debugLastErrorMenuTitle,
                        onClick = onOpenDebugLastError,
                        tag = "menu_item_debug_last_error",
                        tint = MaterialTheme.colorScheme.error,
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onOpenDebugClassifierEval != null) {
                    DrawerActionItem(
                        icon = AppIcons.Flask,
                        label = "ML Eval Harness (Debug)",
                        onClick = onOpenDebugClassifierEval,
                        tag = "menu_item_debug_ml_eval",
                        labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun UserProfileAvatar(
    userPhotoUrl: String?,
    displayName: String,
    sizeDp: Int = 52
) {
    val avatarBitmap by produceState<ImageBitmap?>(initialValue = null, userPhotoUrl) {
        val url = userPhotoUrl?.takeIf { it.startsWith("https://") } ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    doInput = true
                }
                conn.inputStream.use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        val loaded = avatarBitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(sizeDp.dp)
            )
        } else {
            Icon(
                imageVector = AppIcons.Person,
                contentDescription = displayName,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size((sizeDp / 2).dp)
            )
        }
    }
}

@Composable
private fun DrawerUserHeader(
    userName: String?,
    userEmail: String?,
    userPhotoUrl: String?,
    strings: UiStrings
) {
    val displayName = userName?.trim().takeUnless { it.isNullOrEmpty() } ?: strings.drawerDefaultUserName
    val displayEmail = userEmail?.trim().orEmpty()

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp)
            .testTag("drawer_user_header")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            UserProfileAvatar(
                userPhotoUrl = userPhotoUrl,
                displayName = displayName,
                sizeDp = 52
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("drawer_user_name")
                )
                if (displayEmail.isNotEmpty()) {
                    Text(
                        text = displayEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("drawer_user_email")
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerActionItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    tag: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    badge: (@Composable () -> Unit)? = null
) {
    NavigationDrawerItem(
        selected = false,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(22.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        badge = badge,
        shape = RoundedCornerShape(16.dp),
        colors = NavigationDrawerItemDefaults.colors(
            unselectedContainerColor = Color.Transparent
        ),
        modifier = Modifier
            .heightIn(min = 50.dp)
            .testTag(tag)
    )
}
