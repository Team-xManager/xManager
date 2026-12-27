package com.xc3fff0e.xmanager.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** One row inside an [XDropdown]. */
data class DropdownOption(
    val label: String,
    val selected: Boolean,
    val badge: (@Composable () -> Unit)? = null,
    val onClick: () -> Unit,
)

/**
 * The one dropdown used everywhere in xManager: a header pill that grows a
 * connected panel of rows, at most [maxVisibleRows] visible before it scrolls.
 * The panel is the same surface as the pill, so the two read as one piece.
 *
 * When the list fits, the selected highlight runs edge to edge. When it
 * scrolls, rows stop short of the scroll thumb so the two never overlap.
 */
@Composable
fun XDropdown(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    options: List<DropdownOption>,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    shape: Shape = RoundedCornerShape(14.dp),
    maxVisibleRows: Int = 4,
    headerPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    header: @Composable RowScope.() -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "dropdownChevron",
    )
    // Only a list that overflows needs the gutter for the scroll thumb.
    val scrolls = options.size > maxVisibleRows

    Surface(
        shape = shape,
        color = containerColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) {
                accent.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline
            },
        ),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onExpandedChange(!expanded) }
                    .padding(headerPadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                header()
                Spacer(modifier = Modifier.width(10.dp))
                Icon(
                    imageVector = Icons.Outlined.ExpandMore,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.rotate(chevronRotation),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                // Plain tween, no spring: a spring overshoots and reads as a
                // bounce when the host re-measures its own height.
                enter = expandVertically(
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                ),
                exit = shrinkVertically(
                    animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
                ),
            ) {
                val scrollState = rememberScrollState()
                val density = LocalDensity.current
                var viewportPx by remember { mutableStateOf(0) }

                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outline,
                        thickness = 1.dp,
                    )
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = if (scrolls) 12.dp else 0.dp)
                                .heightIn(max = 48.dp * maxVisibleRows)
                                .onSizeChanged { viewportPx = it.height }
                                .then(
                                    if (scrolls) {
                                        Modifier.verticalScroll(scrollState)
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            options.forEach { option ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { option.onClick() }
                                        .background(
                                            if (option.selected) {
                                                accent.copy(alpha = 0.08f)
                                            } else {
                                                Color.Transparent
                                            },
                                        )
                                        .padding(start = 16.dp, end = 14.dp, top = 13.dp, bottom = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (option.selected) {
                                            accent
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    option.badge?.invoke()
                                    if (option.selected) {
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Slim scroll hint: only drawn while there is more to see.
                        val maxScroll = scrollState.maxValue
                        if (scrolls && maxScroll > 0 && viewportPx > 0) {
                            val minThumbPx = with(density) { 28.dp.toPx() }
                            val thumbHeightPx = (viewportPx.toFloat() * viewportPx / (maxScroll + viewportPx))
                                .coerceAtLeast(minThumbPx)
                                .coerceAtMost(viewportPx.toFloat())
                            val progress = scrollState.value.toFloat() / maxScroll
                            val thumbOffsetPx = (viewportPx - thumbHeightPx) * progress

                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(end = 5.dp, top = 6.dp, bottom = 6.dp)
                                    .offset { IntOffset(0, thumbOffsetPx.roundToInt()) }
                                    .width(3.dp)
                                    .height(with(density) { thumbHeightPx.toDp() })
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(accent.copy(alpha = 0.55f)),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The one switch in xManager: accent coloured when on, a visible thumb when off. */
@Composable
fun XSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val accent = MaterialTheme.colorScheme.primary
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
            checkedTrackColor = accent,
            checkedBorderColor = accent,
            uncheckedThumbColor = XManagerColors.Graphite500,
            uncheckedTrackColor = XManagerColors.Graphite800,
            uncheckedBorderColor = XManagerColors.Graphite700,
            disabledCheckedTrackColor = accent.copy(alpha = 0.35f),
            disabledUncheckedTrackColor = XManagerColors.Graphite800.copy(alpha = 0.5f),
        ),
    )
}
