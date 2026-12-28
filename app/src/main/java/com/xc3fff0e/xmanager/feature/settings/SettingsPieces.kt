package com.xc3fff0e.xmanager.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.DropdownOption
import com.xc3fff0e.xmanager.core.designsystem.XDropdown
import com.xc3fff0e.xmanager.core.designsystem.XSwitch
import com.xc3fff0e.xmanager.data.settings.SortOrder
import com.xc3fff0e.xmanager.core.util.Links
import com.xc3fff0e.xmanager.core.util.LocalLinkOpener

/** The cards on the Settings landing screen. Tapping one opens its items. */
internal enum class SettingsSection(
    val titleRes: Int,
    val subtitleRes: Int,
    val icon: ImageVector,
) {
    General(R.string.settings_general_title, R.string.settings_general_subtitle, Icons.Filled.Settings),
    Advanced(R.string.settings_advance_title, R.string.settings_advance_subtitle, Icons.Filled.Tune),
    Updates(R.string.settings_updates_title, R.string.settings_updates_subtitle, Icons.Filled.Refresh),
    About(R.string.settings_about_title, R.string.settings_about_subtitle, Icons.Filled.Info),
}

// Shared by every section file: same radii, icon sizes and card padding so a
// card never drifts between General, Updates, Advanced and About.
internal val CardShape = RoundedCornerShape(16.dp)
internal val TileShape = RoundedCornerShape(18.dp)

// Icon sizes pinned once so the same role never drifts between cards.
internal val SectionIconSize = 22.dp // glyph inside a 52 / 64 dp tile
internal val InlineIconSize = 20.dp // glyph sitting beside a line of text
internal val LabelIconSize = 18.dp // leading glyph of a section label

// Card inner padding: the dominant 16 x 18 every full-width card uses.
internal val CardPadH = 16.dp
internal val CardPadV = 18.dp

// ---------------------------------------------------------------- pieces

/** xManager's section label: 18 dp icon, 14 sp bold text, 8 dp gap. */
@Composable
internal fun SectionLabel(icon: ImageVector, text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, top = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(LabelIconSize),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
            // Label is one line; the card below carries the detail.
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

@Composable
internal fun CardDivider() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

/** Toggle row in its own card, 18 dp vertical padding like xManager. */
@Composable
internal fun ToggleCard(
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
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
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            XSwitch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
        }
    }
}

/**
 * The three per-format ad switches. Each one gates only its own format, so the
 * user can keep banners and drop the full-screen ads, or the other way round.
 */
@Composable
internal fun AdsCard(
    bannerAds: Boolean,
    onBannerAds: (Boolean) -> Unit,
    interstitialAds: Boolean,
    onInterstitialAds: (Boolean) -> Unit,
    rewardedAds: Boolean,
    onRewardedAds: (Boolean) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
            ) {
                Text(
                    text = stringResource(R.string.ads_support_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.ads_support_summary),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            AdsFormatRow(
                title = stringResource(R.string.ads_banner_title),
                body = stringResource(R.string.ads_banner_summary),
                checked = bannerAds,
                onCheckedChange = onBannerAds,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            AdsFormatRow(
                title = stringResource(R.string.ads_interstitial_title),
                body = stringResource(R.string.ads_interstitial_summary),
                checked = interstitialAds,
                onCheckedChange = onInterstitialAds,
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
            )
            AdsFormatRow(
                title = stringResource(R.string.ads_rewarded_title),
                body = stringResource(R.string.ads_rewarded_summary),
                checked = rewardedAds,
                onCheckedChange = onRewardedAds,
            )
        }
    }
}

/** One format row inside [AdsCard]: title, one-line description, switch. */
@Composable
internal fun AdsFormatRow(
    title: String,
    body: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.9f),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        XSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** Row whose value is shown at the right; tapping opens a dropdown. */
@Composable
internal fun <T> ValueCard(
    title: String,
    body: String,
    value: String,
    options: List<Pair<String, T>>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    XDropdown(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        options = options.map { (label, option) ->
            DropdownOption(
                label = label,
                selected = label == value,
                onClick = {
                    expanded = false
                    onSelect(option)
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = CardShape,
        headerPadding = PaddingValues(horizontal = CardPadH, vertical = CardPadV),
        modifier = Modifier.padding(top = 12.dp),
        header = {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 12.dp),
            )
        },
    )
}

@Composable
internal fun ActionCard(title: String, body: String, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CardPadH, vertical = CardPadV),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

/** xManager's 52 dp emerald pill button. */
@Composable
internal fun PrimaryButton(text: String, onClick: () -> Unit, enabled: Boolean = true) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(
                if (enabled) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (enabled) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** xManager's outlined pill, used for "View changelog". 48 dp: minimum touch target. */
@Composable
internal fun SecondaryButton(text: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
        )
    }
}

internal fun sortLabel(order: SortOrder): Int = when (order) {
    SortOrder.NEWEST -> R.string.sort_newest
    SortOrder.OLDEST -> R.string.sort_oldest
    SortOrder.NAME -> R.string.sort_name
    SortOrder.SIZE -> R.string.sort_size
}

/**
 * The link action for a settings screen: plain web pages open in xManager's
 * own browser, and links that need another app (Discord, Play Store, mail)
 * are handed to the system.
 */
@Composable
internal fun rememberOpenLink(): (String) -> Unit {
    val context = LocalContext.current
    val inApp = LocalLinkOpener.current
    return remember(context, inApp) {
        { url -> Links.open(context, url, inApp) }
    }
}
