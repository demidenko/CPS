package com.demich.cps.contests.database

import androidx.room3.Entity
import kotlin.time.Duration
import kotlin.time.Instant

@Entity(
    tableName = contestsTableName,
    primaryKeys = ["platform", "id"]
)
data class Contest (
    val platform: ContestPlatform,
    val id: String,
    val title: String,
    val startTime: Instant,
    val endTime: Instant,
    val duration: Duration,
    val link: String? = null,
    val host: String? = null
) {
    val eventDuration: Duration get() = endTime - startTime

    fun phaseAt(time: Instant): Phase = when {
        time >= endTime -> FINISHED
        time < startTime -> UPCOMING
        else -> RUNNING
    }

    constructor(
        platform: ContestPlatform,
        id: String,
        title: String,
        startTime: Instant,
        endTime: Instant,
        link: String? = null,
        host: String? = null
    ): this(
        platform = platform,
        id = id,
        title = title,
        startTime = startTime,
        endTime = endTime,
        duration = endTime - startTime,
        link = link,
        host = host
    )

    constructor(
        platform: ContestPlatform,
        id: String,
        title: String,
        startTime: Instant,
        duration: Duration,
        link: String? = null,
        host: String? = null
    ): this(
        platform = platform,
        id = id,
        title = title,
        startTime = startTime,
        endTime = startTime + duration,
        duration = duration,
        link = link,
        host = host
    )

    enum class Phase {
        UPCOMING,
        RUNNING,
        FINISHED
    }
}
