package com.xc3fff0e.xmanager.feature.settings

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.palette
import com.xc3fff0e.xmanager.data.settings.Accent
import com.xc3fff0e.xmanager.data.settings.SortOrder
import com.xc3fff0e.xmanager.data.settings.ThemeMode


internal fun LazyListScope.generalSection(
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    accent: Accent,
    onAccent: (Accent) -> Unit,
    customColor: Int,
    onCustomColor: (Int) -> Unit,
    dynamicColor: Boolean,
    onDynamicColor: (Boolean) -> Unit,
    wifiOnly: Boolean,
    onWifiOnly: (Boolean) -> Unit,
    language: String,
    onLanguage: (String) -> Unit,
    homeSort: SortOrder,
    onHomeSort: (SortOrder) -> Unit,
    downloadSort: SortOrder,
    onDownloadSort: (SortOrder) -> Unit,
    versionSort: SortOrder,
    onVersionSort: (SortOrder) -> Unit,
) {
    item { SectionLabel(Icons.Filled.Settings, stringResource(R.string.settings_section_appearance)) }
    item {
        ThemeTilesCard(selected = themeMode, onSelect = onThemeMode)
    }
    item {
        ToggleCard(
            title = stringResource(R.string.dynamic_color_title),
            body = stringResource(R.string.dynamic_color_summary),
            checked = dynamicColor,
            onCheckedChange = onDynamicColor,
        )
    }
    item {
        AccentCard(
            selected = accent,
            onSelect = onAccent,
            customColor = customColor,
            onCustomColor = onCustomColor,
            enabled = !dynamicColor,
        )
    }
    item {
        val languageOptions = listOf(
            stringResource(R.string.language_system) to "system",
            "العربية" to "ar",
            "বাংলা" to "bn",
            "Български" to "bg",
            "Català" to "ca",
            "Čeština" to "cs",
            "Deutsch" to "de",
            "Ελληνικά" to "el",
            "ગુજરાતી" to "gu",
            "English" to "en",
            "Español" to "es",
            "Filipino" to "fil",
            "Français" to "fr",
            "فارسی" to "fa",
            "हिन्दी" to "hi",
            "Hrvatski" to "hr",
            "Magyar" to "hu",
            "Հայերեն" to "hy",
            "Bahasa Indonesia" to "id",
            "Italiano" to "it",
            "עברית" to "iw",
            "日本語" to "ja",
            "한국어" to "ko",
            "Lëtzebuergesch" to "lb",
            "Latviešu" to "lv",
            "മലയാളം" to "ml",
            "Монгол" to "mn",
            "मराठी" to "mr",
            "नेपाली" to "ne",
            "Nederlands" to "nl",
            "Polski" to "pl",
            "Português" to "pt",
            "Română" to "ro",
            "Русский" to "ru",
            "සිංහල" to "si",
            "Slovenčina" to "sk",
            "Slovenščina" to "sl",
            "Српски" to "sr",
            "Svenska" to "sv",
            "தமிழ்" to "ta",
            "ไทย" to "th",
            "Türkçe" to "tr",
            "Українська" to "uk",
            "Tiếng Việt" to "vi",
            "中文 (简体)" to "zh",
            "中文 (繁體)" to "zh-TW",
        )
        ValueCard(
            title = stringResource(R.string.language_title),
            body = stringResource(R.string.language_summary),
            value = languageOptions.firstOrNull { it.second == language }?.first
                ?: stringResource(R.string.language_system),
            options = languageOptions,
            onSelect = onLanguage,
        )
    }
    item {
        ValueCard(
            title = stringResource(R.string.download_via_title),
            body = stringResource(R.string.download_via_summary),
            value = stringResource(
                if (wifiOnly) R.string.download_via_wifi else R.string.download_via_any,
            ),
            options = listOf(
                stringResource(R.string.download_via_wifi) to true,
                stringResource(R.string.download_via_any) to false,
            ),
            onSelect = onWifiOnly,
        )
    }

    item { SectionLabel(Icons.Filled.Download, stringResource(R.string.settings_section_lists)) }
    item {
        ValueCard(
            title = stringResource(R.string.home_sort_title),
            body = stringResource(R.string.home_sort_summary),
            value = stringResource(sortLabel(homeSort)),
            options = SortOrder.entries.map { stringResource(sortLabel(it)) to it },
            onSelect = onHomeSort,
        )
    }
    item {
        ValueCard(
            title = stringResource(R.string.download_sort_title),
            body = stringResource(R.string.download_sort_summary),
            value = stringResource(sortLabel(downloadSort)),
            options = SortOrder.entries.map { stringResource(sortLabel(it)) to it },
            onSelect = onDownloadSort,
        )
    }
    item {
        ValueCard(
            title = stringResource(R.string.version_sort_title),
            body = stringResource(R.string.version_sort_summary),
            value = stringResource(sortLabel(versionSort)),
            options = SortOrder.entries.map { stringResource(sortLabel(it)) to it },
            onSelect = onVersionSort,
        )
    }
}

@Composable
internal fun ThemeTilesCard(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CardPadH, vertical = CardPadV),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemeTile(
                label = stringResource(R.string.settings_theme_system),
                icon = Icons.Filled.Contrast,
                active = selected == ThemeMode.SYSTEM,
                onClick = { onSelect(ThemeMode.SYSTEM) },
                modifier = Modifier.weight(1f),
            )
            ThemeTile(
                label = stringResource(R.string.settings_theme_light),
                icon = Icons.Filled.LightMode,
                active = selected == ThemeMode.LIGHT,
                onClick = { onSelect(ThemeMode.LIGHT) },
                modifier = Modifier.weight(1f),
            )
            ThemeTile(
                label = stringResource(R.string.settings_theme_dark),
                icon = Icons.Filled.DarkMode,
                active = selected == ThemeMode.DARK,
                onClick = { onSelect(ThemeMode.DARK) },
                modifier = Modifier.weight(1f),
            )
            ThemeTile(
                label = stringResource(R.string.settings_theme_amoled),
                icon = Icons.Filled.BrightnessAuto,
                active = selected == ThemeMode.AMOLED,
                onClick = { onSelect(ThemeMode.AMOLED) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
internal fun AccentCard(
    selected: Accent,
    onSelect: (Accent) -> Unit,
    customColor: Int,
    onCustomColor: (Int) -> Unit,
    enabled: Boolean,
) {
    var showPicker by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .alpha(if (enabled) 1f else DimmedAlpha),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CardPadH, vertical = CardPadV),
        ) {
            Text(
                text = stringResource(R.string.accent_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.accent_summary),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp),
                horizontalArrangement = Arrangement.Center,
            ) {
                Accent.entries.filter { it != Accent.CUSTOM }.forEach { accent ->
                    AccentSwatch(
                        color = accent.palette.primary,
                        active = accent == selected,
                        onClick = { onSelect(accent) },
                        enabled = enabled,
                        modifier = Modifier.weight(1f),
                    )
                }
                AccentSwatch(
                    color = Color(customColor),
                    active = selected == Accent.CUSTOM,
                    onClick = { showPicker = true },
                    icon = Icons.Filled.Palette,
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
    if (showPicker && enabled) {
        ColorAccentDialog(
            initial = customColor,
            onDismiss = { showPicker = false },
            onConfirm = { picked ->
                showPicker = false
                onCustomColor(picked)
            },
        )
    }
}

@Composable
internal fun AccentSwatch(
    color: Color,
    active: Boolean,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val ring = MaterialTheme.colorScheme.onSurface
    Column(
        modifier = modifier.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(SwatchSize)
                .clip(CircleShape)
                .background(color)
                .clickable(enabled = enabled, onClick = onClick)
                .then(
                    if (active) {
                        Modifier.border(3.dp, ring, CircleShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            when {
                active -> Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(SectionIconSize),
                )
                icon != null -> Icon(
                    imageVector = icon,
                    contentDescription = stringResource(R.string.settings_value_custom),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(SectionIconSize),
                )
            }
        }
    }
}

@Composable
internal fun ThemeTile(
    label: String,
    icon: ImageVector,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(TileShape)
                .background(
                    if (active) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(SectionIconSize),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}
