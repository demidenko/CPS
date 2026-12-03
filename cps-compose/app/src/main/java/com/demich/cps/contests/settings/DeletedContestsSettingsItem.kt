package com.demich.cps.contests.settings

import androidx.compose.foundation.clickable
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.demich.cps.contests.ContestCompositeId
import com.demich.cps.ui.dialogs.CPSYesNoDialog
import com.demich.cps.ui.settings.SettingsContainerScope
import com.demich.cps.ui.settings.Subtitled
import com.demich.cps.utils.TimedCollection
import com.demich.cps.utils.backgroundCoroutineScope
import com.demich.cps.utils.collectAsStateWithNull
import com.demich.cps.utils.emptyTimedCollection
import com.demich.datastore_itemized.DataStoreItem
import com.demich.datastore_itemized.saveIn

@Composable
context(scope: SettingsContainerScope)
internal fun DeletedContestsSettingsItem(
    item: DataStoreItem<TimedCollection<ContestCompositeId>>
) {
    val state = item.collectAsStateWithNull()
    val list = state.value

    var showDialog by remember { mutableStateOf(false) }

    if (!list.isNullOrEmpty()) {
        Subtitled(
            modifier = Modifier.clickable { showDialog = true },
            title = "Ignored contests"
        ) {
            Text(text = list.size.toString())
        }
    }

    if (showDialog) {
        val scope = backgroundCoroutineScope
        CPSYesNoDialog(
            title = { Text("Reset ignored?") },
            onDismissRequest = { showDialog = false },
            onConfirmRequest = {
                item.saveIn(scope, emptyTimedCollection())
            }
        )
    }
}