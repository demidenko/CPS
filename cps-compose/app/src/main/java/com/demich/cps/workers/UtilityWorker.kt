package com.demich.cps.workers

import android.content.Context
import androidx.work.WorkerParameters
import com.demich.cps.community.codeforces.CodeforcesNewEntriesDataStore
import com.demich.cps.contests.ContestsInfoDataStore
import com.demich.cps.utils.removeOlderThan
import com.demich.datastore_itemized.edit
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

class UtilityWorker(
    context: Context,
    parameters: WorkerParameters
): CPSWorker(
    work = getWork(context),
    parameters = parameters
) {
    companion object : CPSPeriodicWorkProvider {
        override val workName get() = "utility"

        override fun getWork(context: Context) = object : CPSPeriodicWork(name = workName, context = context) {
            override suspend fun requestBuilder() =
                CPSPeriodicWorkRequestBuilder<UtilityWorker>(
                    repeatInterval = 7.days,
                    requiresCharging = true,
                    requireNetwork = false
                )
        }
    }

    override suspend fun runWork() {
        removeOldIgnoredContests()
        removeOldCodeforcesNewEntries()
        CodeforcesFollowWorker.validateHeuristicsStorage(context = applicationContext)
    }

    private suspend fun removeOldIgnoredContests() {
        ContestsInfoDataStore(applicationContext).edit {
            ignoredContests.removeOlderThan(Clock.System.now() - 30.days)
        }
    }

    private suspend fun removeOldCodeforcesNewEntries() {
        with(CodeforcesNewEntriesDataStore(applicationContext)) {
            commonNewEntries.removeOlderThan(days = 30)
        }
    }
}