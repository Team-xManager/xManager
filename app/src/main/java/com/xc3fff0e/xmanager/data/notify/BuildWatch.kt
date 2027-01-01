package com.xc3fff0e.xmanager.data.notify

import android.content.Context
import androidx.core.content.edit
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import com.xc3fff0e.xmanager.domain.model.Catalogue
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BuildWatch @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Volatile
    private var busy = false

    fun record(catalogue: Catalogue) {
        prefs.edit { putStringSet(KEY_SEEN, keys(catalogue)) }
    }

    suspend fun compare(catalogue: Catalogue) {
        if (busy) return
        if (!settings.updateNotifications.value) return
        if (!BuildNotifier.canNotify(context)) return
        busy = true
        try {
            val previous = prefs.getStringSet(KEY_SEEN, null)
            if (previous == null) {
                record(catalogue)
                return
            }
            val current = keys(catalogue)
            val fresh = current - previous
            if (fresh.isEmpty()) {
                if (previous != current) record(catalogue)
                return
            }
            val byApp = fresh.mapNotNull { key ->
                val parts = key.split(SEP)
                if (parts.size < 2) null else parts[0] to parts[1]
            }.groupBy({ it.first }, { it.second })
            val names = catalogue.apps.associate { app ->
                (app.packageName.ifBlank { app.name }.lowercase()) to app.name
            }
            byApp.forEach { (appKey, versions) ->
                val label = names[appKey] ?: appKey
                val joined = versions.sorted().joinToString(", ")
                BuildNotifier.notifyNewBuild(context, appKey, label, joined)
            }
            record(catalogue)
        } finally {
            busy = false
        }
    }

    private fun keys(catalogue: Catalogue): Set<String> {
        val out = HashSet<String>()
        catalogue.apps.forEach { app ->
            val appKey = app.packageName.ifBlank { app.name }.lowercase()
            app.versions.forEach { version ->
                val tag = version.versionName.ifBlank { version.id }
                out.add("$appKey$SEP$tag$SEP${version.channel.name.lowercase()}")
            }
        }
        return out
    }

    private companion object {
        const val PREFS = "xmanager_build_watch"
        const val KEY_SEEN = "seen_builds"
        const val SEP = "|"
    }
}
