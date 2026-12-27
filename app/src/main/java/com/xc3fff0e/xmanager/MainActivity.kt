package com.xc3fff0e.xmanager

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.xc3fff0e.xmanager.core.designsystem.XManagerTheme
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import com.xc3fff0e.xmanager.feature.splash.SplashScreen
import com.xc3fff0e.xmanager.navigation.XManagerNavHost
import dagger.hilt.android.AndroidEntryPoint
import java.util.Locale
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settings: SettingsRepository

    /**
     * Applies the language picked in Settings before anything inflates, so
     * every string on screen comes from the chosen locale. "system" leaves
     * Android's own choice alone.
     */
    override fun attachBaseContext(newBase: Context) {
        val prefs = newBase.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val tag = prefs.getString(KEY_LANGUAGE, "system") ?: "system"
        if (tag == "system") {
            super.attachBaseContext(newBase)
            return
        }
        // Anything that is not a plain language tag falls back to the system
        // locale instead of being handed to Locale.forLanguageTag.
        if (!LANGUAGE_TAG.matches(tag)) {
            super.attachBaseContext(newBase)
            return
        }
        val locale = Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocale(locale)
        super.attachBaseContext(newBase.createConfigurationContext(config))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        // The system splash only covers the cold start; the animated brand
        // intro takes over inside Compose.
        splashScreen.setKeepOnScreenCondition { false }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by settings.themeMode.collectAsStateWithLifecycle()
            val dynamicColor by settings.dynamicColor.collectAsStateWithLifecycle()
            val accent by settings.accent.collectAsStateWithLifecycle()

            XManagerTheme(
                themeMode = themeMode,
                accent = accent,
                dynamicColor = dynamicColor,
            ) {
                var showIntro by rememberSaveable { mutableStateOf(true) }

                // The intro hands over to the app with a soft cross-fade, so
                // the splash never cuts to the list abruptly.
                AnimatedContent(
                    targetState = showIntro,
                    transitionSpec = {
                        if (targetState) {
                            fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                        } else {
                            fadeIn(tween(280)) togetherWith fadeOut(tween(240))
                        }
                    },
                    label = "introToApp",
                ) { intro ->
                    if (intro) {
                        SplashScreen(onFinished = { showIntro = false })
                    } else {
                        XManagerNavHost()
                    }
                }
            }
        }
    }

    private companion object {
        /** A short BCP-47 tag, same rule the settings store keeps. */
        val LANGUAGE_TAG = Regex("^[A-Za-z]{2,8}([-_][A-Za-z0-9]{2,8})*$")

        const val PREFS = "xmanager_settings"
        const val KEY_LANGUAGE = "language"
    }
}
