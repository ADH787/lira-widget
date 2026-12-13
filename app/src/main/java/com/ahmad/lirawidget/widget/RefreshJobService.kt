package com.ahmad.lirawidget.widget

import android.app.job.JobParameters
import android.app.job.JobService
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.ahmad.lirawidget.data.ApiClient
import com.ahmad.lirawidget.data.RateRepository
import java.util.concurrent.Executors

class RefreshJobService : JobService() {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onStartJob(params: JobParameters): Boolean {
        val manual = params.extras?.getBoolean(KEY_MANUAL, false) ?: false
        executor.execute {
            val context = applicationContext
            RateRepository.markRequest(context)
            var success = false

            if (RateRepository.hasApiKey()) {
                success = try {
                    val raw = ApiClient.fetchLatest()
                    RateRepository.save(context, raw)
                    true
                } catch (exception: Exception) {
                    Log.w(TAG, "Rate refresh failed: ${exception.javaClass.simpleName}")
                    RateRepository.markRefreshFailure(context)
                    false
                }
            } else {
                RateRepository.markRefreshFailure(context)
            }

            WidgetRenderer.updateAll(context)
            mainHandler.post {
                jobFinished(params, !success && !manual)
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }

    companion object {
        const val KEY_MANUAL = "manual"
        private const val TAG = "LiraRefresh"
    }
}
