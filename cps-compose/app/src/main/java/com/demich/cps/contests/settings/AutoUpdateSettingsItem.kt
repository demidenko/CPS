package com.demich.cps.contests.settings

import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import com.demich.cps.ui.settings.SelectSubtitled
import com.demich.cps.ui.settings.SettingsContainerScope
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@Composable
context(scope: SettingsContainerScope)
fun AutoUpdateSettingsItem(
    selected: Duration?,
    onChange: (Duration?) -> Unit
) {
    SelectSubtitled(
        title = "Background auto update",
        options = [null, 15.minutes, 30.minutes, 1.hours, 2.hours, 6.hours],
        selected = selected,
        optionTitle = {
            Text(text = title(it))
        },
        onChange = onChange
    )
}

//TODO: to human string (1 hour instead of 1h)
private fun title(duration: Duration?): String =
    if (duration == null) "disabled"
    else "every $duration"
