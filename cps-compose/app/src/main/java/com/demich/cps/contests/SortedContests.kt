package com.demich.cps.contests

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.demich.cps.contests.database.Contest
import com.demich.cps.utils.flowOfTruncatedCurrentTime
import com.demich.cps.utils.truncateBySeconds
import com.demich.kotlin_stdlib_boost.minOfNotNull
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Instant


data class SortedContests(
    val source: List<Contest>,
    private val sorted: Map<Contest.Phase, ImmutableList<Contest>>
) {
    private fun getList(phase: Contest.Phase) =
        sorted.getOrElse(phase) { persistentListOf() }

    val finished: List<Contest> =
        getList(FINISHED)

    val runningOrUpcoming: List<Contest> =
        concat(getList(RUNNING), getList(UPCOMING))
}

private fun <T> concat(a: ImmutableList<T>, b: ImmutableList<T>): ImmutableList<T> =
    when {
        a.isEmpty() -> b
        b.isEmpty() -> a
        else -> object : AbstractList<T>(), ImmutableList<T> {
            override fun get(index: Int): T =
                when {
                    index < a.size -> a[index]
                    else -> b[index - a.size]
                }

            override val size: Int
                get() = a.size + b.size

            override fun subList(fromIndex: Int, toIndex: Int) =
                super<ImmutableList>.subList(fromIndex, toIndex)
        }
    }

private fun List<Contest>.nextReorderTime(after: Instant): Instant =
    minOfNotNull {
        when {
            after < it.startTime -> it.startTime
            after < it.endTime -> it.endTime
            else -> null
        }
    } ?: Instant.DISTANT_FUTURE

private fun basicComparator(phase: Contest.Phase): Comparator<Contest> =
    when (phase) {
        UPCOMING -> compareBy { it.startTime }
        RUNNING -> compareBy { it.endTime }
        FINISHED -> compareByDescending { it.endTime }
    }

private fun ImmutableList<Contest>.sortedAt(at: Instant): Map<Contest.Phase, ImmutableList<Contest>> {
    val map = groupBy { it.phaseAt(at) }
    return map.mapValues { [phase, list] ->
        val comparator = basicComparator(phase)
            .thenBy { it.platform }.thenBy { it.id }.thenBy { it.duration }

        list.sortedWith(comparator).toImmutableList()
    }
}

private abstract class ContestsSorter {
    protected class SortedData private constructor(
        val source: ImmutableList<Contest>,
        val sortedAt: Instant,
        val sorted: Map<Contest.Phase, ImmutableList<Contest>>
    ) {
        constructor(
            source: ImmutableList<Contest>,
            sortedAt: Instant
        ): this(
            source = source,
            sortedAt = sortedAt,
            sorted = source.sortedAt(sortedAt)
        )

        private val nextReorderTime: Instant = source.nextReorderTime(sortedAt)

        val result = SortedContests(
            source = source,
            sorted = sorted
        )

        fun sort(time: Instant): SortedData =
            if (time >= sortedAt && time < nextReorderTime) {
                this
            } else {
                SortedData(
                    source = source,
                    sortedAt = time,
                    sorted = source.sortedAt(time)
                )
            }
    }
    protected abstract var last: SortedData?

    fun update(source: ImmutableList<Contest>, time: Instant) {
        last.let {
            if (it == null || it.source != source) {
                last = SortedData(source = source, sortedAt = time)
            } else {
                last = it.sort(time = time)
            }
        }
    }
}

private class SortedContestsState: ContestsSorter(), State<SortedContests?> {

    override var last: SortedData? by mutableStateOf(null)

    override val value: SortedContests?
        get() = last?.result

}


@Composable
fun produceSortedContestsWithTime(
    flow: Flow<List<Contest>>,
    clock: Clock
): Pair<State<SortedContests?>, State<Instant>> {
    val states = remember {
        val initTime = clock.now().truncateBySeconds()
        val currentTimeState = mutableStateOf(initTime)
        val sorter = SortedContestsState()
        Pair(sorter, currentTimeState)
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner, flow, clock) {
        lifecycleOwner.repeatOnLifecycle(state = STARTED) {
            (val sorter = first, val currentTimeState = second) = states
            combine(
                flow = flow.distinctUntilChanged().map { it.toImmutableList() },
                flow2 = clock.flowOfTruncatedCurrentTime(1)
            ) { contests, currentTime ->
                sorter.update(contests, currentTime)
                currentTimeState.value = currentTime
            }.collect()
        }
    }

    return states
}
