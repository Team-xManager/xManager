package com.xc3fff0e.xmanager.feature.settings

import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessAuto
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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

// ---------------------------------------------------------------- General

internal fun LazyListScope.generalSection(
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    accent: Accent,
    onAccent: (Accent) -> Unit,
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
            body = stringResource(
                if (accent == Accent.EMERALD) R.string.dynamic_color_summary
                else R.string.dynamic_color_needs_default,
            ),
            checked = dynamicColor && accent == Accent.EMERALD,
            enabled = accent == Accent.EMERALD,
            onCheckedChange = onDynamicColor,
        )
    }
    item {
        AccentCard(selected = accent, onSelect = onAccent)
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

/** Three 72 dp tiles: System / Light / Dark — xManager's theme_options_card. */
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

/** Accent colour swatches. Emerald is the default; the rest disable dynamic colour. */
@Composable
internal fun AccentCard(selected: Accent, onSelect: (Accent) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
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
                    .padding(top = 12.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Accent.entries.forEach { accent ->
                    AccentSwatch(
                        accent = accent,
                        active = accent == selected,
                        onClick = { onSelect(accent) },
                    )
                }
            }
        }
    }
}

@Composable
internal fun AccentSwatch(accent: Accent, active: Boolean, onClick: () -> Unit) {
    val swatch = accent.palette
    Column(
        modifier = Modifier.padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(swatch.primary)
                .clickable(onClick = onClick)
                .then(
                    if (active) {
                        Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                    } else {
                        Modifier
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (active) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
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
            // One word per tile: a second line would push the tile row uneven.
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 10.dp),
        )
    }
}
