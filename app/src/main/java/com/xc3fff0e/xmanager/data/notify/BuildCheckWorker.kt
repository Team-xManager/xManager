package com.xc3fff0e.xmanager.data.notify

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.xc3fff0e.xmanager.core.network.ApiResult
import com.xc3fff0e.xmanager.data.catalogue.CatalogueRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

class BuildCheckWorker(
    context: Context,
    params: WorkerParameters,
) : Worker(context, params) {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun catalogue(): CatalogueRepository
        fun watch(): BuildWatch
    }

    override fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(
            applicationContext,
            Deps::class.java,
        )
        val catalogue = deps.catalogue()
        val watch = deps.watch()
        return when (val result = kotlinx.coroutines.runBlocking { catalogue.fetch(forceRefresh = true) }) {
            is ApiResult.Success -> {
                kotlinx.coroutines.runBlocking { watch.compare(result.data) }
                Result.success()
            }
            is ApiResult.Error -> Result.retry()
        }
    }
}
