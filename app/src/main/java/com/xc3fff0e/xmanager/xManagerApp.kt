package com.xc3fff0e.xmanager

import android.app.Application
import com.xc3fff0e.xmanager.data.ads.AdsManager
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.Executors
import javax.inject.Inject

@HiltAndroidApp
class xManagerApp : Application() {

    @Inject
    lateinit var ads: AdsManager

    override fun onCreate() {
        super.onCreate()
        warmUpExecutor.execute {
            runCatching { ads.prepare() }
        }
    }

    private companion object {
        val warmUpExecutor = Executors.newSingleThreadExecutor()
    }
}
