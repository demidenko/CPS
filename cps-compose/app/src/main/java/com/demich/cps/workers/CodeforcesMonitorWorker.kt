package com.demich.cps.workers

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import com.demich.cps.R
import com.demich.cps.contests.monitors.CodeforcesMonitorArgs
import com.demich.cps.contests.monitors.CodeforcesMonitorDataStore
import com.demich.cps.contests.monitors.CodeforcesMonitorNotifier
import com.demich.cps.contests.monitors.flowOfContestData
import com.demich.cps.contests.monitors.launchIn
import com.demich.cps.notifications.notificationChannels
import com.demich.cps.platforms.api.codeforces.CodeforcesUrls
import com.demich.cps.platforms.api.codeforces.models.CodeforcesSubmission
import com.demich.cps.platforms.api.codeforces.models.problemId
import com.demich.cps.platforms.clients.codeforces.CodeforcesClient
import com.demich.cps.profiles.managers.CodeforcesProfileManager
import com.demich.cps.profiles.managers.applyRatingChange
import com.demich.datastore_itemized.DataStoreEditScope
import com.demich.datastore_itemized.edit
import com.demich.datastore_itemized.value
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

class CodeforcesMonitorWorker(
    context: Context,
    params: WorkerParameters
): CoroutineWorker(context, params) {

    companion {
        fun getWork(context: Context): CPSOneTimeWork =
            object : CPSOneTimeWork(name = "cf_monitor", context = context) {
                override val requestBuilder: OneTimeWorkRequest.Builder
                    get() = OneTimeWorkRequestBuilder<CodeforcesMonitorWorker>()
            }

        suspend fun start(contestId: Int, handle: String, context: Context) =
            start(
                startArgs = CodeforcesMonitorArgs(contestId, handle),
                context = context
            )

        suspend fun start(startArgs: CodeforcesMonitorArgs, context: Context) {
            val monitor = CodeforcesMonitorDataStore(context)

            val work = getWork(context)
            if (monitor.args() == startArgs) {
                if (work.workInfo().isRunning) return
            } else {
                monitor.edit {
                    contextOf<DataStoreEditScope>().clear()
                    args.value = startArgs
                }
            }

            work.startImmediate()
        }
    }

    override suspend fun doWork(): Result {
        val monitor = CodeforcesMonitorDataStore(applicationContext)

        val args = monitor.args() ?: return Result.failure()

        val notificationBuilder = createNotificationBuilder(handle = args.handle, context = applicationContext)
            .also { setForeground(it) }

        val notifier = CodeforcesMonitorNotifier(
            context = applicationContext,
            notificationBuilder = notificationBuilder,
            handle = args.handle
        )

        coroutineScope {
            val job = monitor.flowOfContestData()
                .filterNotNull()
                .conflate()
                .onEach { notifier.apply(it) }
                .launchIn(this)

            val profileStorage = CodeforcesProfileManager().profileStorage(applicationContext)
            val client = CodeforcesClient(apiAccess = profileStorage.apiAccess())
            monitor.launchIn(
                scope = this,
                api = client,
                pageContentProvider = client,
                onRatingChange = { ratingChange ->
                    launch { profileStorage.applyRatingChange(ratingChange) }
                },
                onSubmissionFinalResult = { submission ->
                    launch { notify(submission, applicationContext) }
                },
                onCompletion = {
                    job.cancel()
                }
            )
        }

        return Result.success()
    }
}

private fun notify(submission: CodeforcesSubmission, context: Context) =
    notificationChannels.codeforces.submission_result(submission.id).notify(context) {
        if (submission.verdict == OK) {
            smallIcon = R.drawable.ic_problem_ok
            colorResId = R.color.success
        } else {
            smallIcon = R.drawable.ic_problem_fail
            colorResId = R.color.fail
        }
        val problemId = submission.problem.problemId
        val result = submission.verdictString()
        contentTitle = "Problem $problemId: $result"
        subText = "Codeforces system testing result"
        time = null
        autoCancel = true
        url = CodeforcesUrls.submission(submission)
    }

private fun createNotificationBuilder(handle: String, context: Context) =
    notificationChannels.codeforces.contest_monitor.builder(context) {
        smallIcon = R.drawable.ic_monitor
        subText = handle
        time = null
        silent = true
        setStyle(NotificationCompat.DecoratedCustomViewStyle())
        //TODO intent open contest screen
    }

private fun CodeforcesSubmission.verdictString() =
    if (verdict == OK) "OK"
    else "${verdict.name} #${passedTestCount+1}"