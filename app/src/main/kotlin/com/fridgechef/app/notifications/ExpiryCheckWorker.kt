package com.fridgechef.app.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.fridgechef.app.data.FridgeRepositoryInstance
import java.util.concurrent.TimeUnit

/**
 * Background [CoroutineWorker] that periodically inspects the fridge inventory for expiring
 * perishables and dispatches local alerts.
 *
 * ### What
 * Queries [FridgeRepositoryInstance.getExpiringItems] every 12 hours and, if any items are
 * within the user's threshold, triggers [FridgeNotificationHelper.sendPerishableAlertNotification]
 * with the top recommended recipe title.
 *
 * ### Why
 * Using WorkManager's `CoroutineWorker` guarantees OS-friendly, Doze-aware execution that
 * survives app termination and device reboots without draining battery or holding wake locks.
 *
 * ### How
 * - Enqueued from [com.fridgechef.app.MainActivity.onCreate] as unique periodic work
 *   (`ExistingPeriodicWorkPolicy.KEEP`) under [WORK_NAME] so duplicate schedules are avoided.
 * - Executes [doWork] on WorkManager's background coroutine dispatcher and returns
 *   `Result.retry()` if an unexpected exception occurs.
 *
 * ### Available Alternatives (APIs used)
 * - **Jetpack WorkManager (`CoroutineWorker` + `PeriodicWorkRequestBuilder`)**: Alternatives
 *   include `AlarmManager` (`setInexactRepeating` / `setExactAndAllowWhileIdle` for exact
 *   daily meal-prep reminders), `JobScheduler` directly (API 21+, lower-level), or **Firebase
 *   Cloud Messaging (FCM)** for server-driven push notifications.
 *
 * @param appContext Application context injected by WorkManager.
 * @param workerParams Runtime worker parameters supplied by WorkManager.
 */
class ExpiryCheckWorker(
    private val appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    /**
     * Checks [FridgeRepositoryInstance] for expiring ingredients and dispatches a local
     * notification when one or more items are found.
     *
     * @return `Result.success()` on completion, or `Result.retry()` if an exception is thrown.
     */
    override suspend fun doWork(): Result {
        return try {
            val expiring = FridgeRepositoryInstance.getExpiringItems()
            if (expiring.isNotEmpty()) {
                val topRecipe = FridgeRepositoryInstance.recipes.value.firstOrNull()?.title
                    ?: "Zero-Waste Frittata"
                FridgeNotificationHelper.sendPerishableAlertNotification(
                    context = appContext,
                    expiringItems = expiring,
                    recipeSuggestion = topRecipe
                )
            }
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }

    /**
     * Scheduling utilities for registering [ExpiryCheckWorker] with WorkManager.
     */
    companion object {
        private const val WORK_NAME = "fridge_expiry_checker_work"

        /**
         * Enqueues a unique 12-hour periodic [ExpiryCheckWorker] request using
         * `ExistingPeriodicWorkPolicy.KEEP`.
         *
         * @param context Context used to obtain the `WorkManager` singleton.
         */
        fun schedule(context: Context) {
            val workRequest = PeriodicWorkRequestBuilder<ExpiryCheckWorker>(
                12, TimeUnit.HOURS
            ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                workRequest
            )
        }
    }
}
