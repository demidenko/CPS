package com.demich.cps.develop

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.Divider
import androidx.compose.material.ProvideTextStyle
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.WorkInfo
import com.demich.cps.contests.monitors.CodeforcesMonitorDataStore
import com.demich.cps.profiles.managers.CodeforcesProfileManager
import com.demich.cps.profiles.rating_graph.RatingGraphBounds
import com.demich.cps.profiles.rating_graph.projectorToCanvas
import com.demich.cps.profiles.rating_graph.rememberViewPortState
import com.demich.cps.profiles.rating_graph.toCanvasX
import com.demich.cps.profiles.rating_graph.toGraphRect
import com.demich.cps.profiles.userinfo.handle
import com.demich.cps.ui.AnimatedVisibleByNotNull
import com.demich.cps.ui.AttentionIcon
import com.demich.cps.ui.CPSDefaults
import com.demich.cps.ui.CPSIcons
import com.demich.cps.ui.IconSp
import com.demich.cps.ui.bottomprogressbar.CPSProgressIndicator
import com.demich.cps.ui.bottomprogressbar.ProgressBarInfo
import com.demich.cps.ui.bottomprogressbar.ProgressBarsViewModel
import com.demich.cps.ui.bottomprogressbar.progressBarsViewModel
import com.demich.cps.ui.dialogs.CPSDialog
import com.demich.cps.ui.dialogs.CPSYesNoDialog
import com.demich.cps.ui.theme.CPSColors
import com.demich.cps.ui.theme.cpsColors
import com.demich.cps.utils.ProvideSystemTimeEachMinute
import com.demich.cps.utils.backgroundCoroutineScope
import com.demich.cps.utils.collectAsState
import com.demich.cps.utils.collectAsStateWithLifecycle
import com.demich.cps.utils.collectUntilFirst
import com.demich.cps.utils.context
import com.demich.cps.utils.drawRoundRectWithBorderInside
import com.demich.cps.utils.enterInColumn
import com.demich.cps.utils.exitInColumn
import com.demich.cps.utils.formatDropSeconds
import com.demich.cps.utils.formatExecTime
import com.demich.cps.utils.localCurrentTime
import com.demich.cps.utils.onNotNull
import com.demich.cps.workers.CPSOneTimeWork
import com.demich.cps.workers.CPSPeriodicWork
import com.demich.cps.workers.CPSWork
import com.demich.cps.workers.CPSWorker
import com.demich.cps.workers.CPSWorkersDataStore
import com.demich.cps.workers.CodeforcesMonitorWorker
import com.demich.cps.workers.getCPSWorks
import com.demich.cps.workers.getProgressInfo
import com.demich.cps.workers.isRunning
import com.demich.cps.workers.nextScheduleTime
import com.demich.cps.workers.repeatInterval
import com.demich.cps.workers.stateOrCancelled
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

@Composable
fun WorkersList(modifier: Modifier = Modifier) {
    val scope = backgroundCoroutineScope

    var showMonitorDialog by remember { mutableStateOf(false) }
    var showRestartDialogFor: CPSPeriodicWork? by remember { mutableStateOf(null) }
    ProvideSystemTimeEachMinute {
        WorkersList(
            modifier = modifier,
            onClick = { showRestartDialogFor = it },
            onCodeforcesMonitorClick = { showMonitorDialog = true }
        )

        showRestartDialogFor?.let { work ->
            WorkerDialog(
                work = work,
                onRestartWork = { scope.launch { work.startImmediate() } },
                onDismissRequest = { showRestartDialogFor = null }
            )
        }
    }

    val context = context
    val progressBarsViewModel = progressBarsViewModel()
    if (showMonitorDialog) {
        CodeforcesMonitorDialog(
            onDismissRequest = { showMonitorDialog = false },
            onStart = { contestId ->
                progressBarsViewModel.startCodeforcesMonitor(contestId, context)
            }
        )
    }
}

private fun ProgressBarsViewModel.startCodeforcesMonitor(contestId: Int, context: Context) {
    doJob(id = "run_cf_monitor $contestId") {
        val handle = CodeforcesProfileManager()
            .profileStorage(context)
            .profile()?.handle ?: return@doJob
        var progressInfo = ProgressBarInfo(total = 5, title = "cf monitor")
        send(progressInfo)
        repeat(progressInfo.total) {
            delay(1.seconds)
            progressInfo++
            send(progressInfo)
        }
        CodeforcesMonitorWorker.start(
            contestId = contestId,
            handle = handle,
            context = context
        )
    }
}

@Composable
private fun WorkersList(
    modifier: Modifier,
    onClick: (CPSPeriodicWork) -> Unit,
    onCodeforcesMonitorClick: (CPSOneTimeWork) -> Unit
) {
    val context = context
    val periodicWorks = remember { context.getCPSWorks() }
    val monitorWork = remember { CodeforcesMonitorWorker.getWork(context) }

    val eventsState = remember { CPSWorkersDataStore(context).executions }
        .collectAsStateWithLifecycle(initial = null)

    eventsState.onNotNull { executionEvents ->
        LazyColumn(modifier = modifier) {
            items(items = periodicWorks, key = { it.name }) { work ->
                WorkerItem(
                    work = work,
                    executionEvents = executionEvents[work.name],
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onClick(work) }
                        .padding(all = 4.dp)
                )
                Divider()
            }
            item {
                CodeforcesMonitorWorkItem(
                    work = monitorWork,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCodeforcesMonitorClick(monitorWork) }
                        .padding(all = 4.dp)
                )
                Divider()
            }
        }
    }
}

@Composable
private fun CPSWork.workInfoAsState(): State<WorkInfo?> =
    remember(key1 = this, calculation = ::flowOfWorkInfo)
        .collectAsStateWithLifecycle(initialValue = null)

@Composable
private fun CPSWork.eventsState(): State<List<CPSWorker.ExecutionEvent>?> =
    remember(name) {
        CPSWorkersDataStore(context).executions.asFlow().map { it[name] ?: [] }
    }.collectAsStateWithLifecycle(initialValue = null)

@Composable
private fun WorkerItem(
    work: CPSPeriodicWork,
    executionEvents: List<CPSWorker.ExecutionEvent>?,
    modifier: Modifier = Modifier
) {
    val workInfo by work.workInfoAsState()
    val lastExecutionEvent = executionEvents?.maxByOrNull { it.start }

    WorkerItem(
        name = work.name,
        workState = workInfo?.state,
        progressInfo = { workInfo?.takeIf { it.isRunning }?.getProgressInfo() },
        lastExecutedAgo = lastExecutionEvent?.let { localCurrentTime - it.start },
        lastResult = lastExecutionEvent?.resultType,
        lastDuration = lastExecutionEvent?.duration,
        modifier = modifier
    )
}

@Composable
private fun CodeforcesMonitorWorkItem(
    work: CPSOneTimeWork,
    modifier: Modifier = Modifier
) {
    val context = context
    val workInfo by work.workInfoAsState()
    val monitorArgs by remember { CodeforcesMonitorDataStore(context).args }.collectAsState(initial = null)

    WorkerItem(
        modifier = modifier,
        name = work.name,
        workState = workInfo?.state,
        progressInfo = { null }
    ) {
        Text(text = "contestId = ${monitorArgs?.contestId}")
    }
}

@Composable
private fun WorkerItem(
    modifier: Modifier = Modifier,
    name: String,
    workState: WorkInfo.State?,
    progressInfo: () -> ProgressBarInfo?,
    lastExecutedAgo: Duration?,
    lastResult: CPSWorker.ResultType?,
    lastDuration: Duration?
) {
    WorkerItem(
        modifier = modifier,
        name = name,
        workState = workState,
        progressInfo = progressInfo
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (lastResult != null) {
                ResultIcon(result = lastResult)
            }

            Text(
                text = lastExecutedAgo?.let { it.formatDropSeconds() + " ago" } ?: "never"
            )

            if (lastDuration != null) {
                Text(text = "(${lastDuration.formatExecTime()})")
            }
        }
    }
}

@Composable
private fun WorkerItem(
    modifier: Modifier = Modifier,
    name: String,
    workState: WorkInfo.State?,
    progressInfo: () -> ProgressBarInfo?,
    additional: @Composable () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = name,
                style = CPSDefaults.MonospaceTextStyle.copy(fontSize = 18.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            ProvideTextStyle(TextStyle(
                fontSize = 14.sp,
                color = cpsColors.contentAdditional
            )) {
                additional()
            }
        }

        Column(
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .width(IntrinsicSize.Min)
        ) {
            workState?.let {
                Text(
                    text = it.name,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = cpsColors.colorFor(it)
                )
            }
            AnimatedVisibleByNotNull(
                value = progressInfo,
                enter = enterInColumn(),
                exit = exitInColumn()
            ) {
                CPSProgressIndicator(
                    progressBarInfo = it,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun ResultIcon(
    result: CPSWorker.ResultType,
    modifier: Modifier = Modifier
) {
    if (result == SUCCESS) {
        IconSp(
            imageVector = CPSIcons.Done,
            color = cpsColors.success,
            size = 16.sp,
            modifier = modifier
        )
    } else {
        AttentionIcon(
            warningLevel = if (result == RETRY) WARNING else ALERT,
            modifier = modifier
        )
    }
}

@Composable
private fun WorkerDialog(
    work: CPSPeriodicWork,
    onRestartWork: () -> Unit,
    onDismissRequest: () -> Unit
) {
    val workInfo by work.workInfoAsState()
    val eventsState = work.eventsState()

    val devInfoState = remember(work.name) { work.flowOfDevInfo() }
        .collectAsStateWithLifecycle(initialValue = null)

    CPSDialog(
        modifier = Modifier.fillMaxWidth(),
        onDismissRequest = onDismissRequest
    ) {
        ProvideTextStyle(value = CPSDefaults.MonospaceTextStyle) {
            Text(text = work.name, fontWeight = FontWeight.SemiBold)

            Spacer(Modifier.height(5.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                when (val state = workInfo.stateOrCancelled) {
                    ENQUEUED -> {
                        workInfo?.nextScheduleTime?.let { nextTime ->
                            val d = nextTime - localCurrentTime
                            Text(text = "next: in ${d.formatDropSeconds()}")
                        }
                    }
                    else -> {
                        Text(text = state.name.lowercase())
                    }
                }

                workInfo?.repeatInterval?.let {
                    Text(text = "interval: $it")
                }

                eventsState.onNotNull { events ->
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(text = buildString {
                            append("events: ")
                            append(events.count { it.resultType == SUCCESS })
                            append(" / ")
                            append(events.size)
                            append(" (")
                            append(events.sumOfDurations().formatExecTime())
                            append(")")
                        })

                        val cpsColors = cpsColors
                        EventsTimeline(
                            modifier = Modifier.fillMaxWidth(),
                            events = events,
                            period = 24.hours,
                            pointRadius = 3.dp,
                            lineWidth = 1.dp,
                            lineColor = cpsColors.divider,
                            eventColor = { cpsColors.colorFor(result = it.resultType) }
                        )
                    }
                }

                devInfoState.onNotNull { info ->
                    info.forEach { (key, value) ->
                        Text(text = "$key: $value", fontSize = 12.sp)
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            TextButton(
                content = { Text(text = "restart") },
                onClick = {
                    onRestartWork()
                    onDismissRequest()
                }
            )
        }
    }
}

@Composable
private fun EventsTimeline(
    period: Duration,
    events: List<CPSWorker.ExecutionEvent>,
    pointRadius: Dp,
    lineWidth: Dp,
    lineColor: Color,
    eventColor: (CPSWorker.ExecutionEvent) -> Color,
    modifier: Modifier = Modifier
) {
    val endTime = localCurrentTime
    val startTime = endTime - period

    val events = events.sortedBy { it.start }

    val viewPortState = rememberViewPortState(
        inflateHorizontal = pointRadius,
        inflateVertical = pointRadius
    ).also {
        val bounds = RatingGraphBounds(
            minRating = 0,
            maxRating = 0,
            startTime = startTime,
            endTime = endTime
        )
        it.setViewPort(bounds.toGraphRect())
    }

    Canvas(
        modifier = modifier
            .height(pointRadius * 2)
            .clipToBounds()
    ) {
        val radius = pointRadius.toPx()
        val lineWidth = lineWidth.toPx()

        viewPortState.projectorToCanvas {
            drawLine(
                color = lineColor,
                start = Offset(x = startTime.toCanvasX(), y = radius),
                end = Offset(x = endTime.toCanvasX(), y = radius),
                strokeWidth = lineWidth
            )

            val cornerRadius = CornerRadius(radius)
            events.forEach { event ->
                val l = event.start.toCanvasX()
                val r = event.end?.toCanvasX() ?: l
                val mid = (l + r) / 2

                drawRoundRectWithBorderInside(
                    color = eventColor(event),
                    borderColor = lineColor,
                    borderWidth = lineWidth,
                    topLeft = Offset(x = mid - radius, y = 0f),
                    size = Size(width = r - l + radius * 2, height = size.height),
                    cornerRadius = cornerRadius,
                )
            }
        }
    }
}

private fun CPSColors.colorFor(workState: WorkInfo.State): Color =
    when (workState) {
        ENQUEUED, SUCCEEDED -> content
        RUNNING -> success
        BLOCKED, FAILED -> error
        CANCELLED -> contentAdditional
    }

private fun CPSColors.colorFor(result: CPSWorker.ResultType?): Color =
    when (result) {
        SUCCESS -> success
        RETRY -> warning
        FAILURE -> error
        null -> contentAdditional
    }


@Composable
private fun CodeforcesMonitorDialog(onDismissRequest: () -> Unit, onStart: (Int) -> Unit) {
    val context = context

    val initIdState = remember {
        CodeforcesMonitorDataStore(context).args.asFlow().map { it?.contestId?.toString() ?: "" }
    }.collectUntilFirst()

    initIdState.onNotNull { initContestId ->
        val textFieldState = rememberTextFieldState(initialText = initContestId)
        val contestId by remember {
            computedStateOf {
                textFieldState.text.toString().toIntOrNull()
            }
        }

        CPSYesNoDialog(
            onDismissRequest = onDismissRequest,
            onConfirmRequest = { contestId?.let(onStart) },
            title = {
                TextField(
                    state = textFieldState,
                    label = { Text("contestId") },
                    isError = contestId == null
                )
            }
        )
    }
}

private fun List<CPSWorker.ExecutionEvent>.sumOfDurations(): Duration =
    fold(initial = Duration.ZERO) { sum, event ->
        event.duration?.let { sum + it } ?: sum
    }