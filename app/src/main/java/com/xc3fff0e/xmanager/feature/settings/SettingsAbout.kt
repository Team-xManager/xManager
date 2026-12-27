package com.xc3fff0e.xmanager.feature.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.XDialog
import com.xc3fff0e.xmanager.core.util.appVersionCode
import com.xc3fff0e.xmanager.core.util.appVersionName

// ---------------------------------------------------------------- About

internal fun LazyListScope.aboutSection(viewModel: SettingsViewModel) {
    item { AboutHeroCard() }
    item { QuickLinksCard() }
    item { AboutRowsCard(viewModel = viewModel) }
}

/** HYDRV's about hero: icon, name, version, tagline, divider, description. */
@Composable
internal fun AboutHeroCard() {
    val context = LocalContext.current
    val versionName = remember { appVersionName(context) }
    val versionCode = remember { appVersionCode(context) }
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
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Transparent gear mark: painted straight onto the card, no plate.
                Image(
                    painter = painterResource(R.drawable.about_logo),
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                )
                Column(modifier = Modifier.padding(start = 14.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(
                            R.string.updates_version_line,
                            versionName,
                            versionCode,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        // 4 dp, matching the other title-to-subtitle gaps.
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            Text(
                text = stringResource(R.string.about_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 16.dp),
            )
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.padding(vertical = 16.dp),
            )
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.about_section_title, stringResource(R.string.app_name)),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.about_section_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/** 2x2 grid of link cards — HYDRV's about_links_card. */
@Composable
internal fun QuickLinksCard() {
    val context = LocalContext.current
    val openLink = rememberOpenLink()
    Column(modifier = Modifier.padding(top = 18.dp)) {
        Text(
            text = stringResource(R.string.about_quick_links),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 4.dp, bottom = 10.dp),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LinkCard(
                title = stringResource(R.string.about_link_website),
                body = stringResource(R.string.about_link_website_summary),
                onClick = { openLink("https://www.xmanagerapp.com/") },
                modifier = Modifier.weight(1f),
            )
            LinkCard(
                title = stringResource(R.string.about_link_discord),
                body = stringResource(R.string.about_link_discord_summary),
                onClick = { openLink("https://github.com/Team-xManager/xManager") },
                modifier = Modifier.weight(1f),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LinkCard(
                title = stringResource(R.string.about_link_donate),
                body = stringResource(R.string.about_link_donate_summary),
                onClick = { openLink("https://ko-fi.com/xc3fff0e") },
                modifier = Modifier.weight(1f),
            )
            LinkCard(
                title = stringResource(R.string.about_link_github),
                body = stringResource(R.string.about_link_github_summary),
                onClick = { openLink("https://github.com/Team-xManager/xManager") },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** One GitHub contributor: avatar, login, commit count. */
@Composable
internal fun ContributorRow(
    login: String,
    avatarUrl: String,
    contributions: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // 48 dp row: the 40 dp avatar alone was an under-sized touch target.
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = avatarUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                text = login,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "$contributions commits",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** One Ko-fi supporter: just the name they tipped with, nothing else. */
@Composable
internal fun SupporterRow(name: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
internal fun LinkCard(
    title: String,
    body: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
    }
}

/** Report a problem / People behind xManager / Libraries and credits. */
@Composable
internal fun AboutRowsCard(viewModel: SettingsViewModel) {
    val context = LocalContext.current
    val openLink = rememberOpenLink()
    var showContributors by remember { mutableStateOf(false) }
    var showLibraries by remember { mutableStateOf(false) }
    val contributors by viewModel.contributors.collectAsStateWithLifecycle()
    var showSupporters by remember { mutableStateOf(false) }
    val supporters by viewModel.supporters.collectAsStateWithLifecycle()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp),
        shape = CardShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            ActionCard(
                title = stringResource(R.string.about_issue_title),
                body = stringResource(R.string.about_issue_summary),
                onClick = { openLink("https://github.com/Team-xManager/xManager/issues") },
            )
            CardDivider()
            ActionCard(
                title = stringResource(R.string.about_contributors_title),
                body = stringResource(R.string.about_contributors_summary),
                onClick = {
                    showContributors = true
                    viewModel.loadContributors()
                },
            )
            CardDivider()
            ActionCard(
                title = stringResource(R.string.about_supporters_title),
                body = stringResource(R.string.about_supporters_summary),
                onClick = {
                    showSupporters = true
                    viewModel.loadSupporters()
                },
            )
            CardDivider()
            ActionCard(
                title = stringResource(R.string.about_licenses_title),
                body = stringResource(R.string.about_licenses_summary),
                onClick = { showLibraries = true },
            )
        }
    }

    if (showContributors) {
        XDialog(
            onDismissRequest = { showContributors = false },
            title = stringResource(R.string.about_contributors_title),
            confirmText = stringResource(R.string.about_contributors_open),
            onConfirm = {
                showContributors = false
                openLink("https://github.com/Team-xManager/xManager")
            },
            dismissText = stringResource(R.string.action_close),
            onDismiss = { showContributors = false },
        ) {
            Column {
                when {
                    contributors.loading -> Text(
                        text = stringResource(R.string.about_contributors_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    contributors.failed -> Text(
                        text = stringResource(R.string.about_contributors_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> {
                        Text(
                            text = stringResource(
                                R.string.about_contributors_loaded,
                                contributors.people.size,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            contributors.people.forEach { person ->
                                ContributorRow(
                                    login = person.login,
                                    avatarUrl = person.avatarUrl,
                                    contributions = person.contributions,
                                    onClick = { openLink(person.htmlUrl.orEmpty()) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSupporters) {
        XDialog(
            onDismissRequest = { showSupporters = false },
            title = stringResource(R.string.about_supporters_title),
            confirmText = stringResource(R.string.about_supporters_open),
            onConfirm = {
                showSupporters = false
                openLink("https://ko-fi.com/xc3fff0e")
            },
            dismissText = stringResource(R.string.action_close),
            onDismiss = { showSupporters = false },
        ) {
            Column {
                when {
                    supporters.loading -> Text(
                        text = stringResource(R.string.about_supporters_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    supporters.failed -> Text(
                        text = stringResource(R.string.about_supporters_failed),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    else -> {
                        Text(
                            text = stringResource(
                                R.string.about_supporters_loaded,
                                supporters.names.size,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 320.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            supporters.names.forEach { name ->
                                SupporterRow(name = name)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLibraries) {
        XDialog(
            onDismissRequest = { showLibraries = false },
            title = stringResource(R.string.about_licenses_title),
            confirmText = stringResource(R.string.action_close),
            onConfirm = { showLibraries = false },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                LICENSES.forEach { (name, rest) ->
                    Text(
                        text = name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = rest,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 12.dp),
                    )
                }
            }
        }
    }
}

/** Same list HYDRV shows, trimmed to what xManager actually ships. */
private val LICENSES = listOf(
    "OkHttp" to "Square · 4.12.0 · Apache License 2.0",
    "Kotlin Serialization" to "JetBrains · 1.9.0 · Apache License 2.0",
    "Coil" to "Coil · 3.3.0 · Apache License 2.0",
    "Jetpack Compose" to "AndroidX · BOM 2025.09.00 · Apache License 2.0",
    "Hilt" to "Google · 2.57.2 · Apache License 2.0",
    "Play Services Ads" to "Google · 24.6.0 · Apache License 2.0",
)
