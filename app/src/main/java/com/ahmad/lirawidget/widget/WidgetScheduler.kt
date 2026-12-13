package com.ahmad.lirawidget.widget

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.os.PersistableBundle
import com.ahmad.lirawidget.data.RateRepository
import com.ahmad.lirawidget.data.WidgetConfigStore

object WidgetScheduler {
    private const val JOB_PERIODIC = 7101
    private const val JOB_NOW = 7102

    private fun scheduler(context: Context): JobScheduler =
        context.applicationContext.getSystemService(JobScheduler::class.java)

    private fun service(context: Context): ComponentName =
        ComponentName(context.applicationContext, RefreshJobService::class.java)

    fun sync(context: Context) {
        val appContext = context.applicationContext
        val ids = WidgetProviders.ids(appContext)
        val intervals = ids
            .map { WidgetConfigStore.load(appContext, it).refreshMinutes }
            .filter { it > 0 }

        val scheduler = scheduler(appContext)
        if (intervals.isEmpty()) {
            scheduler.cancel(JOB_PERIODIC)
            scheduler.cancel(JOB_NOW)
            return
        }

        val minutes = intervals.minOrNull() ?: 30
        val info = JobInfo.Builder(JOB_PERIODIC, service(appContext))
            .setPeriodic(minutes * 60_000L, minOf(5L * 60L * 1000L, minutes * 60_000L))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .build()
        scheduler.schedule(info)
    }

    fun refreshNow(context: Context, manual: Boolean = true) {
        val appContext = context.applicationContext
        RateRepository.markRequest(appContext)
        val extras = PersistableBundle().apply {
            putBoolean(RefreshJobService.KEY_MANUAL, manual)
        }
        val info = JobInfo.Builder(JOB_NOW, service(appContext))
            .setOverrideDeadline(0)
            .setRequiredNetworkType(
                if (manual) JobInfo.NETWORK_TYPE_NONE else JobInfo.NETWORK_TYPE_ANY,
            )
            .setExtras(extras)
            .setBackoffCriteria(30_000L, JobInfo.BACKOFF_POLICY_LINEAR)
            .build()
        scheduler(appContext).schedule(info)
    }

    fun refreshIfStale(context: Context) {
        val appContext = context.applicationContext
        val ids = WidgetProviders.ids(appContext)
        val intervals = ids
            .map { WidgetConfigStore.load(appContext, it).refreshMinutes }
            .filter { it > 0 }
        if (intervals.isEmpty()) return
        if (!RateRepository.canAutoRequest(appContext)) return

        val age = RateRepository.cacheAgeMillis(appContext)
        val threshold = (intervals.minOrNull() ?: 30) * 60_000L
        if (age == null || age >= threshold) {
            refreshNow(appContext, manual = false)
        }
    }

    fun cancelAll(context: Context) {
        val scheduler = scheduler(context.applicationContext)
        scheduler.cancel(JOB_PERIODIC)
        scheduler.cancel(JOB_NOW)
    }
}
