package com.xc3fff0e.xmanager

import android.app.Application
import com.xc3fff0e.xmanager.data.ads.AdsManager
import com.xc3fff0e.xmanager.data.notify.BuildWatchScheduler
import com.xc3fff0e.xmanager.data.settings.SettingsRepository
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.Executors
import javax.inject.Inject

@HiltAndroidApp
class xManagerApp : Application() {

    @Inject
    lateinit var ads: AdsManager

    @Inject
    lateinit var settings: SettingsRepository

    override fun onCreate() {
        super.onCreate()
        warmUpExecutor.execute {
            runCatching { ads.prepare() }
            runCatching {
                if (settings.updateNotifications.value) {
                    BuildWatchScheduler.enable(this)
                }
            }
        }
    }

    private companion object {
        val warmUpExecutor = Executors.newSingleThreadExecutor()
    }
}
