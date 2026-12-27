package com.xc3fff0e.xmanager.feature.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.xc3fff0e.xmanager.R
import com.xc3fff0e.xmanager.core.designsystem.XManagerColors
import kotlinx.coroutines.delay

/** Matches the 1.5 s glitch intro clip (30 frames at 50 ms). */
private const val SPLASH_DURATION_MS = 1_500L

/**
 * Brand intro: the keyed-out logo animation plays once on the graphite
 * background, then hands over to the app shell.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val gifUri = remember(context) {
        "android.resource://${context.packageName}/${R.raw.splash_intro}"
    }
    // One tagline is drawn per launch and held for the whole splash. Saveable,
    // so a rotation mid-intro does not swap the line the user is reading.
    val tagline = rememberSaveable {
        context.resources.getStringArray(R.array.splash_taglines).random()
    }

    LaunchedEffect(Unit) {
        delay(SPLASH_DURATION_MS)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(XManagerColors.Graphite950),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(gifUri)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(200.dp),
            )

            Spacer(Modifier.height(28.dp))

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = XManagerColors.Graphite200,
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = tagline,
                style = MaterialTheme.typography.bodyMedium,
                color = XManagerColors.Graphite500,
                textAlign = TextAlign.Center,
            )
        }
    }
}
