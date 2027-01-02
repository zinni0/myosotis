package io.github.zinni0.myosotis.app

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
import io.github.zinni0.myosotis.core.SyncFailure
import java.util.concurrent.TimeUnit

private const val SOON = "sync-soon"
private const val HOURLY = "sync-hourly"
private const val DELAY_SECONDS = 5L
private const val RETRIES = 3

/** Was von selbst vorbeigehen kann. */
private val PASSING = setOf(SyncFailure.OFFLINE, SyncFailure.SERVER, SyncFailure.CONFLICT)

class SyncWorker(
    context: Context,
    parameters: WorkerParameters,
) : CoroutineWorker(context, parameters) {
    override suspend fun doWork(): Result {
        // Wird die Arbeit ersetzt, läuft der Abgleich trotzdem zu Ende.
        val failure = applicationContext.syncing().start().await()
        return if (failure in PASSING && runAttemptCount < RETRIES) Result.retry() else Result.success()
    }
}

fun Context.syncScheduler(): SyncScheduler {
    val manager = WorkManager.getInstance(applicationContext)
    val connected = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
    return object : SyncScheduler {
        override fun soon() {
            val request =
                OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(connected)
                    .setInitialDelay(DELAY_SECONDS, TimeUnit.SECONDS)
                    .build()
            manager.enqueueUniqueWork(SOON, ExistingWorkPolicy.REPLACE, request)
        }

        override fun hourly() {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(1, TimeUnit.HOURS).setConstraints(connected).build()
            manager.enqueueUniquePeriodicWork(HOURLY, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
