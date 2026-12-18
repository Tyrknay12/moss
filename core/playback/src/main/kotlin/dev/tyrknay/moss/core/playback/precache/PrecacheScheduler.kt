package dev.tyrknay.moss.core.playback.precache

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PrecacheScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val workManager get() = WorkManager.getInstance(context)

    fun schedule(wifiOnly: Boolean) {
        val request = PeriodicWorkRequestBuilder<PrecacheWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints(wifiOnly, charging = true))
            .build()
        workManager.enqueueUniquePeriodicWork(
            PrecacheWorker.UNIQUE_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancel() {
        workManager.cancelUniqueWork(PrecacheWorker.UNIQUE_NAME)
    }

    fun runNow(wifiOnly: Boolean) {
        val request = OneTimeWorkRequestBuilder<PrecacheWorker>()
            .setConstraints(constraints(wifiOnly))
            .build()
        workManager.enqueueUniqueWork(PrecacheWorker.ONCE_NAME, ExistingWorkPolicy.KEEP, request)
    }

    private fun constraints(wifiOnly: Boolean, charging: Boolean = false): Constraints =
        Constraints.Builder()
            .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
            .setRequiresBatteryNotLow(true)
            .setRequiresCharging(charging)
            .build()
}
