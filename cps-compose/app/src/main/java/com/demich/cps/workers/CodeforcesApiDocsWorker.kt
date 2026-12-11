package com.demich.cps.workers

import android.content.Context
import androidx.work.WorkerParameters
import com.demich.cps.platforms.clients.codeforces.CodeforcesClient
import com.demich.cps.platforms.utils.codeforces.CodeforcesApiHelpMethod
import com.demich.cps.platforms.utils.codeforces.getApiHelpMethods
import com.demich.cps.ui.settingsUI
import com.demich.cps.utils.jsonCPS
import com.demich.datastore_itemized.ItemizedDataStore
import com.demich.datastore_itemized.edit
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
        }
    }

    override suspend fun runWork() {
        val current = CodeforcesClient().getApiHelpMethods().sortedBy { it.name }

        current.forEach {
            println(it.name)
            it.parameters.forEach {
                println(it.name)
                println(it.description)
            }
        }

        val docs = CodeforcesApiDocsStorage(applicationContext).docs
        val last = docs().maxByOrNull { it.key }?.value

        if (last != null && last == current) return

        docs.edit { put(Clock.System.now(), current) }

        if (last != null) {
            // TODO: notify diff
        }
    }
}

class CodeforcesApiDocsStorage(context: Context): ItemizedDataStore(context.datastore) {
    val docs = jsonCPS.itemMap<Instant, List<CodeforcesApiHelpMethod>>(name = "docs")
}

private val Context.datastore by workerDataStoreDelegate(CodeforcesApiDocsWorker)