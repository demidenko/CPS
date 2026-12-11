package com.demich.cps.workers

import android.content.Context
import androidx.work.WorkerParameters
import com.demich.cps.platforms.clients.codeforces.CodeforcesClient
import com.demich.cps.platforms.utils.codeforces.CodeforcesApiHelpMethod
import com.demich.cps.platforms.utils.codeforces.CodeforcesApiHelpMethodParameter
import com.demich.cps.platforms.utils.codeforces.getApiHelpMethods
import com.demich.cps.ui.settingsUI
import com.demich.cps.utils.jsonCPS
import com.demich.datastore_itemized.ItemizedDataStore
import com.demich.datastore_itemized.edit
import com.demich.datastore_itemized.flowOf
import com.demich.datastore_itemized.value
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class CodeforcesApiDocsWorker(
    context: Context,
    parameters: WorkerParameters
): CPSWorker(
    work = getWork(context),
    parameters = parameters
) {
    companion object : CPSPeriodicWorkProvider {
        override val workName get() = "cf_api_docs"

        override fun getWork(context: Context) = object : CPSPeriodicWork(name = workName, context = context) {
            override suspend fun requestBuilder() =
                if (context.settingsUI.devModeEnabled()) {
                    CPSPeriodicWorkRequestBuilder<CodeforcesApiDocsWorker>(
                        repeatInterval = 24.hours,
                        batteryNotLow = true
                    )
                } else null

            override fun flowOfDevInfo() = CodeforcesApiDocsStorage(context).flowOf {
                mapOf("size" to docs.value.size)
            }
        }
    }

    override suspend fun runWork() {
        val current = CodeforcesClient().getApiHelpMethods().toDocsMap()

        val item = CodeforcesApiDocsStorage(applicationContext).docs
        val last = item().maxByOrNull { it.key }?.value

        if (last != null && last == current) return

        item.edit { put(Clock.System.now(), current) }

        if (last != null) {
            diff(
                cur = current,
                prev = last,
                onNew = {
                    // TODO: notify
                },
                onRemoved = {
                    // TODO: notify
                },
                onChanged = {
                    // TODO: notify
                }
            )
        }
    }
}

private inline fun diff(
    cur: CodeforcesApiHelpMethods,
    prev: CodeforcesApiHelpMethods,
    onNew: (List<CodeforcesApiHelpMethod>) -> Unit,
    onRemoved: (List<CodeforcesApiHelpMethod>) -> Unit,
    onChanged: (List<CodeforcesApiHelpMethod>) -> Unit
) {
    if (cur == prev) return

    // new entries
    cur.filter { it.key !in prev }
        .map { CodeforcesApiHelpMethod(name = it.key, parameters = it.value) }
        .let(onNew)

    // removed
    prev.filter { it.key !in cur }
        .map { CodeforcesApiHelpMethod(name = it.key, parameters = it.value) }
        .let(onRemoved)

    // changed
    cur.mapNotNull {
        val cur = it.value
        prev[it.key]?.let { prev ->
            if (prev.sortedBy { it.name } == cur.sortedBy { it.name }) null
            else CodeforcesApiHelpMethod(name = it.key, parameters = cur)
        }
    }.let(onChanged)
}

private typealias CodeforcesApiHelpMethods = Map<String, List<CodeforcesApiHelpMethodParameter>>

@OptIn(ExperimentalStdlibApi::class)
private fun List<CodeforcesApiHelpMethod>.toDocsMap() = run {
    check(allDistinctBy { it.name }) { "names are not distinct" }
    associate { it.name to it.parameters }
}

class CodeforcesApiDocsStorage(context: Context): ItemizedDataStore(context.datastore) {
    val docs = jsonCPS.itemMap<Instant, CodeforcesApiHelpMethods>(name = "docs")
}

private val Context.datastore by workerDataStoreDelegate(CodeforcesApiDocsWorker)