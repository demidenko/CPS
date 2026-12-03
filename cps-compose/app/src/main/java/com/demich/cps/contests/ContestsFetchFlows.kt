package com.demich.cps.contests

import com.demich.cps.contests.database.ContestPlatform
import com.demich.cps.contests.database.toContestPlatform
import com.demich.cps.contests.loading_engine.contestsFetchFlows
import com.demich.cps.contests.loading_engine.fetchers.AtCoderContestsFetcher
import com.demich.cps.contests.loading_engine.fetchers.ClistContestsFetcher
import com.demich.cps.contests.loading_engine.fetchers.CodeforcesContestsFetcher
import com.demich.cps.contests.loading_engine.fetchers.DmojContestsFetcher
import com.demich.cps.contests.settings.ContestsSettingsDataStore
import com.demich.cps.contests.settings.clistApiAccess
import com.demich.cps.contests.settings.contestsDateConstraints
import com.demich.cps.platforms.clients.AtCoderClient
import com.demich.cps.platforms.clients.ClistClient
import com.demich.cps.platforms.clients.DmojClient
import com.demich.cps.platforms.clients.codeforces.CodeforcesClient
import com.demich.cps.utils.getSystemTime
import com.demich.cps.utils.truncateBySeconds
import com.demich.datastore_itemized.DataStoreSnapshot
import com.demich.datastore_itemized.fromSnapshot
import com.demich.datastore_itemized.value
import com.demich.kotlin_stdlib_boost.toEnumSet
import kotlinx.coroutines.CoroutineScope

context(scope: CoroutineScope)
suspend fun ContestsSettingsDataStore.contestsFetchFlows() =
    fromSnapshot {
        makeContestsFetchFlows(platforms = enabledContestPlatforms())
    }

context(scope: CoroutineScope)
suspend fun ContestsSettingsDataStore.contestsFetchFlows(platforms: Set<ContestPlatform>) =
    fromSnapshot {
        makeContestsFetchFlows(platforms = platforms)
    }

context(_: DataStoreSnapshot, scope: CoroutineScope)
private fun ContestsSettingsDataStore.makeContestsFetchFlows(platforms: Set<ContestPlatform>) =
    contestsFetchFlows(
        cacheScope = scope,
        setup = fetchPriorityLists.value.filterKeys { it in platforms },
        dateConstraints = contestsDateConstraints.value.at(currentTime = getSystemTime().truncateBySeconds()),
    ) { fetchSource ->
        when (fetchSource) {
            clist_api -> ClistContestsFetcher(
                api = ClistClient(apiAccess = clistApiAccess.value),
                resources = clistAdditionalResources.value
            )
            codeforces_api -> CodeforcesContestsFetcher(api = CodeforcesClient())
            atcoder_parse -> AtCoderContestsFetcher(api = AtCoderClient())
            dmoj_api -> DmojContestsFetcher(api = DmojClient())
        }
    }

context(_: DataStoreSnapshot)
private fun ContestsSettingsDataStore.enabledContestPlatforms() =
    enabledPlatforms.value.map { it.toContestPlatform() }.toEnumSet().apply {
        if (clistAdditionalResources.value.isNotEmpty()) add(unknown)
    }