package com.xc3fff0e.xmanager.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.domain.model.ReleaseChannel
import kotlin.math.roundToInt

private val SwitchInset = 4.dp
private val SwitchOuterShape = RoundedCornerShape(14.dp)
private val SwitchInnerShape = RoundedCornerShape(11.dp)

@Composable
fun ChannelSwitchBar(
    channels: List<ReleaseChannel>,
    selected: ReleaseChannel,
    onSelect: (ReleaseChannel) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 46.dp,
    locked: Set<ReleaseChannel> = emptySet(),
) {
    val density = LocalDensity.current
    val insetPx = with(density) { SwitchInset.toPx() }
    var barWidth by remember { mutableIntStateOf(0) }
    val count = channels.size.coerceAtLeast(1)
    val selectedIndex = channels.indexOf(selected).coerceIn(0, count - 1)
    val segmentPx = ((barWidth - insetPx * 2f) / count).coerceAtLeast(0f)

    val offset by animateFloatAsState(
        targetValue = segmentPx * selectedIndex,
        animationSpec = tween(durationMillis = XMotion.DURATION, easing = XMotion.EaseOut),
        label = "channelOffset",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(SwitchOuterShape)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .onSizeChanged { barWidth = it.width },
    ) {
        if (segmentPx > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(SwitchInset)
                    .offset { IntOffset(offset.roundToInt(), 0) }
                    .width(with(density) { segmentPx.toDp() })
                    .fillMaxHeight()
                    .clip(SwitchInnerShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Row(modifier = Modifier.fillMaxSize()) {
            channels.forEachIndexed { index, channel ->
                val active = index == selectedIndex
                val isLocked = channel in locked
                val labelColor by animateColorAsState(
                    targetValue = if (active) {
                        MaterialTheme.colorScheme.onPrimary
                    } else if (isLocked) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(durationMillis = XMotion.DURATION_FAST),
                    label = "channelLabelColor",
                )
                val labelScale by animateFloatAsState(
                    targetValue = if (active) 1.04f else 1f,
                    animationSpec = tween(durationMillis = XMotion.DURATION_FAST),
                    label = "channelLabelScale",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(SwitchInnerShape)
                        .clickable(enabled = !active && !isLocked) { onSelect(channel) },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        if (isLocked) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = labelColor,
                                modifier = Modifier
                                    .width(13.dp)
                                    .height(13.dp),
                            )
                        }
                        Text(
                            text = stringResource(
                                when (channel) {
                                    ReleaseChannel.STABLE -> R.string.channel_stable
                                    ReleaseChannel.BETA -> R.string.channel_beta
                                },
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = labelColor,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.graphicsLayer {
                                scaleX = labelScale
                                scaleY = labelScale
                            },
                        )
                    }
                }
            }
        }
    }
}
