package com.demich.cps.community.codeforces

import android.content.Context
import com.demich.cps.utils.NewEntriesDataStoreItem
import com.demich.cps.utils.jsonCPS
import com.demich.datastore_itemized.ItemizedDataStore
import com.demich.datastore_itemized.dataStoreWrapper

class CodeforcesNewEntriesDataStore(context: Context): ItemizedDataStore(context.datastore) {
    val commonNewEntries = itemNewEntriesTypes(name = "common")
    //val mainNewEntries = itemNewEntriesTypes(name = "main")
    //val lostNewEntries = itemNewEntriesTypes(name = "lost")

    private fun itemNewEntriesTypes(name: String) = NewEntriesDataStoreItem(jsonCPS.itemMap(name = name))
}

private val Context.datastore by dataStoreWrapper("cf_new_entries")
