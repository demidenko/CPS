package com.demich.cps.contests.settings

import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.demich.cps.ui.settings.SelectSubtitled
import com.demich.cps.ui.settings.SettingsContainerScope
import com.demich.cps.utils.backgroundCoroutineScope
import com.demich.cps.utils.collectItemAsState
import com.demich.cps.utils.context
import com.demich.cps.workers.ContestsWorker
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@Composable
context(scope: SettingsContainerScope, storage: ContestsSettingsDataStore)
internal fun AutoUpdateSettingsItem() {
    val context = context
    val scope = backgroundCoroutineScope

    val selected by collectItemAsState { storage.autoUpdateInterval }

    SelectSubtitled(
        title = "Background auto update",
        options = [null, 15.minutes, 30.minutes, 1.hours, 2.hours, 6.hours],
        selected = selected,
        optionTitle = {
            Text(text = title(it))
        },
        onChange = {
            scope.launch {
                with(ContestsWorker.getWork(context)) {
                    if (it == null) stop()
                    storage.autoUpdateInterval.save(it)
                    if (it != null) enqueueIfEnabled()
                }
            }
        }
    )
}

//TODO: to human string (1 hour instead of 1h)
private fun title(duration: Duration?): String =
    if (duration == null) "disabled"
    else "every $duration"
