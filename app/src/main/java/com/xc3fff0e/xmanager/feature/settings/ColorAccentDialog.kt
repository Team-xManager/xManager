package com.xc3fff0e.xmanager.feature.settings

import android.view.LayoutInflater
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.skydoves.colorpickerview.ColorEnvelope
import com.skydoves.colorpickerview.ColorPickerView
import com.skydoves.colorpickerview.listeners.ColorEnvelopeListener
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.XDialog
import java.util.Locale

private const val Opaque = -0x1000000

@Composable
internal fun ColorAccentDialog(
    initial: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var picked by remember { mutableStateOf(initial or Opaque) }
    val surface = MaterialTheme.colorScheme.surfaceVariant
    XDialog(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.settings_value_custom),
        confirmText = stringResource(R.string.settings_save),
        onConfirm = { onConfirm(picked) },
        dismissText = stringResource(R.string.action_cancel),
        onDismiss = onDismiss,
        bodyFraction = 0.5f,
        scrollable = false,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(picked)),
                )
                Text(
                    text = String.format(Locale.US, "#%06X", picked and 0xFFFFFF),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(surface),
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxWidth(),
                    factory = { ctx ->
                        val view = LayoutInflater.from(ctx)
                            .inflate(R.layout.view_accent_picker, null, false)
                        view.setBackgroundColor(surface.toArgb())
                        val root = view as android.view.ViewGroup
                        root.clipChildren = false
                        root.clipToPadding = false
                        val picker = view.findViewById<ColorPickerView>(R.id.accentPickerWheel)
                        val bar =
                            view.findViewById<RoundedBrightnessBar>(R.id.accentPickerBrightness)
                        picker.clipChildren = false
                        picker.clipToPadding = false
                        bar.clipChildren = false
                        bar.clipToPadding = false
                        bar.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        picker.setColorListener(object : ColorEnvelopeListener {
                            override fun onColorSelected(
                                envelope: ColorEnvelope?,
                                fromUser: Boolean,
                            ) {
                                val color = envelope?.color ?: return
                                picked = color or Opaque
                            }
                        })
                        picker.attachBrightnessSlider(bar)
                        view.post { picker.selectByHsv(initial) }
                        view
                    },
                )
            }
        }
    }
}
