package com.xc3fff0e.xmanager

import android.app.Application
import com.xc3fff0e.xmanager.data.ads.AdsManager
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.Executors
import javax.inject.Inject

@HiltAndroidApp
class XManagerApp : Application() {

    @Inject
    lateinit var ads: AdsManager

    override fun onCreate() {
        super.onCreate()
        // Warm up the ads SDK off the main thread. Doing this inline in
        // Application.onCreate delayed the first frame: the SDK reads its own
        // config files and spins up a webview-backed thread pool, which is a
        // few hundred milliseconds of launch time. The rewarded video is only
        // needed when the user taps Download, long after the first frame.
        warmUpExecutor.execute {
            runCatching { ads.prepare() }
        }
    }

    private companion object {
        val warmUpExecutor = Executors.newSingleThreadExecutor()
    }
}
