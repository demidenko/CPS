package com.demich.cps.contests

import android.content.Context
import com.demich.cps.contests.settings.ContestsFetchSettingsSnapshot
import com.demich.cps.utils.emptyTimedCollection
import com.demich.cps.utils.jsonCPS
import com.demich.datastore_itemized.ItemizedDataStore
import com.demich.datastore_itemized.dataStoreWrapper

class ContestsInfoDataStore(context: Context): ItemizedDataStore(context.datastore) {
    val ignoredContests = jsonCPS.item(name = "ignored_contests") {
        emptyTimedCollection<ContestCompositeId>()
    }

    val settingsSnapshot = jsonCPS.itemNullable<ContestsFetchSettingsSnapshot>(name = "settings_snapshot")
}

private val Context.datastore by dataStoreWrapper(name = "contests_list_info")