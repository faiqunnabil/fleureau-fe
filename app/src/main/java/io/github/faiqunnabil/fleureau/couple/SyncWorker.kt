package io.github.faiqunnabil.fleureau.couple

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.faiqunnabil.fleureau.container
import java.time.Duration

class SyncWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result =
        if (applicationContext.container.couple?.sync() == CoupleResult.OFFLINE) Result.retry() else Result.success()

    companion object {
        private const val NOW = "sync"
        private const val REGULARLY = "sync-regularly"
        private val online = Constraints(requiredNetworkType = NetworkType.CONNECTED)

        /** Sends what changed once there is internet. Changes in quick succession go out together. */
        fun soon(context: Context) {
            val work = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(online)
                .setInitialDelay(Duration.ofSeconds(3))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, work)
        }

        /** 15 minutes is the shortest rhythm Android allows. */
        fun regularly(context: Context, wanted: Boolean) {
            val manager = WorkManager.getInstance(context)
            if (!wanted) {
                manager.cancelUniqueWork(REGULARLY)
                return
            }
            val work = PeriodicWorkRequestBuilder<SyncWorker>(Duration.ofMinutes(15)).setConstraints(online).build()
            manager.enqueueUniquePeriodicWork(REGULARLY, ExistingPeriodicWorkPolicy.KEEP, work)
        }
    }
}
