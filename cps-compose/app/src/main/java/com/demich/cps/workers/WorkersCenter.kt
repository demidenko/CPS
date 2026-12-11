package com.demich.cps.workers

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.demich.cps.notifications.NotificationBuilder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlin.time.toJavaDuration


private val Context.workManager: WorkManager
    get() = WorkManager.getInstance(this)

private val CPSWork.workManager: WorkManager
    get() = context.workManager

abstract class CPSWork(
    val name: String,
    val context: Context
) {
    fun stop() {
        workManager.cancelUniqueWork(name)
    }

    fun flowOfWorkInfo(): Flow<WorkInfo?> =
        workManager.getWorkInfosForUniqueWorkFlow(name)
            .map { it.firstOrNull() }

    open fun flowOfDevInfo(): Flow<Map<String, Any?>> = flowOf(emptyMap())
}

abstract class CPSOneTimeWork(
    name: String,
    context: Context
): CPSWork(name, context) {
    abstract val requestBuilder: OneTimeWorkRequest.Builder

    private fun enqueueWork(
        requestBuilder: OneTimeWorkRequest.Builder,
        policy: ExistingWorkPolicy
    ) {
        workManager.enqueueUniqueWork(
            uniqueWorkName = name,
            existingWorkPolicy = policy,
            request = requestBuilder.build()
        )
    }

    fun startImmediate() {
        enqueueWork(
            requestBuilder = requestBuilder,
            policy = REPLACE
        )
    }
}

abstract class CPSPeriodicWork(
    name: String,
    context: Context
): CPSWork(name, context) {
    // null iff work is disabled
    protected abstract suspend fun requestBuilder(): PeriodicWorkRequest.Builder?

    suspend fun isEnabled(): Boolean = requestBuilder() != null

    private fun enqueueWork(
        requestBuilder: PeriodicWorkRequest.Builder?,
        policy: ExistingPeriodicWorkPolicy
    ) {
        if (requestBuilder == null) return ;
        workManager.enqueueUniquePeriodicWork(
            uniqueWorkName = name,
            existingPeriodicWorkPolicy = policy,
            request = requestBuilder.build()
        )
    }

    suspend fun startImmediate() {
        enqueueWork(
            requestBuilder = requestBuilder(),
            policy = CANCEL_AND_REENQUEUE
        )
    }

    suspend fun enqueueIfEnabled() {
        enqueueWork(
            requestBuilder = requestBuilder(),
            policy = UPDATE //TODO: KEEP sometimes?
        )
    }

    private suspend fun enqueueAt(time: Instant) {
        enqueueWork(
            requestBuilder = requestBuilder()?.apply {
                //note: ignores default even if default closer
                setNextScheduleTimeOverride(time)
            },
            policy = UPDATE
        )
    }

    private fun systemTime(): Instant = Clock.System.now()

    suspend fun enqueueAtIfEarlier(time: Instant) {
        workInfo()?.repeatInterval?.let {
            if (systemTime() + it < time) return
        }
        enqueueAt(time)
    }

    suspend fun enqueueInIfEarlier(duration: Duration) {
        enqueueAtIfEarlier(time = systemTime() + duration)
    }

    suspend fun enqueueInRepeatInterval() {
        workInfo()?.repeatInterval?.let {
            enqueueAt(time = systemTime() + it)
        }
    }

    suspend fun enqueueAsap() {
        val time = systemTime() + PeriodicWorkRequest.minPeriodicInterval
        workInfo()?.nextScheduleTime?.let {
            if (it < time) return
        }
        enqueueAt(time = time)
    }
}

suspend fun CPSWork.workInfo(): WorkInfo? = flowOfWorkInfo().firstOrNull()

suspend fun CPSWork.state(): WorkInfo.State = workInfo().stateOrCancelled

internal inline fun <reified W: CPSWorker> CPSPeriodicWorkRequestBuilder(
    repeatInterval: Duration,
    flex: Duration = repeatInterval,
    batteryNotLow: Boolean = false,
    requiresCharging: Boolean = false,
    requireNetwork: Boolean = true
) =
    PeriodicWorkRequestBuilder<W>(
        repeatInterval = repeatInterval.toJavaDuration(),
        flexTimeInterval = flex.toJavaDuration()
    ).setConstraints(
        Constraints(
            requiredNetworkType = if (requireNetwork) CONNECTED else NOT_REQUIRED,
            requiresBatteryNotLow = batteryNotLow,
            requiresCharging = requiresCharging
        )
    ).apply {
        setBackoffCriteria(
            backoffPolicy = LINEAR,
            duration = PeriodicWorkRequest.minPeriodicInterval.toJavaDuration()
        )
    }

interface CPSPeriodicWorkProvider {
    val workName: String

    fun getWork(context: Context): CPSPeriodicWork
}

fun Context.getCPSWorks(): List<CPSPeriodicWork> =
    listOf<CPSPeriodicWorkProvider>(
        ProfilesWorker,
        NewsWorker,
        ContestsWorker,
        CodeforcesMonitorLauncherWorker,
        CodeforcesLostRecentWorker,
        CodeforcesFollowWorker,
        CodeforcesUpsolvingSuggestionsWorker,
        ProjectEulerRecentProblemsWorker,
        UtilityWorker,
        CodeforcesApiDocsWorker
    ).map { it.getWork(this) }

suspend fun Context.enqueueEnabledWorkers() {
    val works = getCPSWorks()

    //TODO: get all enqueued (somehow) and cancel not from list
    CPSWorkersDataStore(this).apply {
        val validNames = works.map { it.name }
        val invalidNames = executions().keys.filter { it !in validNames }
        if (invalidNames.isNotEmpty()) {
            workManager.apply { invalidNames.forEach(::cancelUniqueWork) }
            executions.update { it.filterKeys { it in validNames } }
        }
    }

    works.forEach { it.enqueueIfEnabled() }
}

internal suspend fun CoroutineWorker.setForeground(builder: NotificationBuilder) {
    setForeground(ForegroundInfo(
        builder.notificationId,
        builder.build(),
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
    ))
}


private companion val PeriodicWorkRequest.minPeriodicInterval: Duration
    get() = PeriodicWorkRequest.MIN_PERIODIC_INTERVAL_MILLIS.milliseconds

@IgnorableReturnValue
private fun PeriodicWorkRequest.Builder.setNextScheduleTimeOverride(instant: Instant) =
    setNextScheduleTimeOverride(instant.toEpochMilliseconds())

val WorkInfo?.stateOrCancelled: WorkInfo.State
    get() = this?.state ?: CANCELLED

val WorkInfo?.isRunning: Boolean
    get() = this?.state == RUNNING

val WorkInfo.repeatInterval: Duration?
    get() = periodicityInfo?.repeatIntervalMillis?.milliseconds

val WorkInfo.nextScheduleTime: Instant?
    get() = when (state) {
        ENQUEUED -> Instant.fromEpochMilliseconds(nextScheduleTimeMillis)
        else -> null
    }