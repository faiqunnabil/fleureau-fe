package io.github.faiqunnabil.fleureau.fasting

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.faiqunnabil.fleureau.container
import java.time.Duration

/** Looks once a day whether the next weeks are still on the phone. Most days that needs no request. */
class TimetableWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result =
        if (applicationContext.container.fastingCalendar.refresh()) Result.success() else Result.retry()

    companion object {
        private const val NAME = "timetable"

        fun daily(context: Context, wanted: Boolean) {
            val manager = WorkManager.getInstance(context)
            if (!wanted) {
                manager.cancelUniqueWork(NAME)
                return
            }
            val work = PeriodicWorkRequestBuilder<TimetableWorker>(Duration.ofDays(1))
                .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
                .build()
            manager.enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, work)
        }
    }
}
