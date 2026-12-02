package com.demich.cps.contests.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.byValue
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.computedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.demich.cps.ui.CPSRadioButtonTitled
import com.demich.cps.ui.dialogs.CPSDialog
import com.demich.cps.ui.dialogs.CPSDialogCancelAcceptButtons
import com.demich.cps.ui.settings.Expandable
import com.demich.cps.ui.settings.SettingsContainerScope
import com.demich.cps.ui.settings.Subtitle
import com.demich.cps.ui.theme.cpsColors
import com.demich.cps.utils.backgroundCoroutineScope
import com.demich.cps.utils.collectItemAsState
import com.demich.datastore_itemized.saveIn
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

@Composable
context(scope: SettingsContainerScope, storage: ContestsSettingsDataStore)
internal fun DateConstraintsSettingsItem() {
    val scope = backgroundCoroutineScope

    val dateConstraints by collectItemAsState { storage.contestsDateConstraints }

    Expandable(
        title = "Date constraints",
        collapsedContent = {
            Subtitle(text = dateConstraints.makeInfoString())
        },
        expandedContent = {
            Column {
                DurationRow(
                    title = "Max duration = ",
                    duration = dateConstraints.maxDuration,
                    onDurationChange = { storage.contestMaxDuration.saveIn(scope, it) }
                )
                DurationRow(
                    title = "Max start - now = ",
                    duration = dateConstraints.nowToStartTimeMaxDuration,
                    onDurationChange = { storage.contestMaxNowToStart.saveIn(scope, it) }
                )
                DurationRow(
                    title = "Max now - end = ",
                    duration = dateConstraints.endTimeToNowMaxDuration,
                    onDurationChange = { storage.contestMaxEndToNow.saveIn(scope, it) }
                )
            }
        }
    )
}

private fun ContestDateRelativeConstraints.makeInfoString(): String =
    "duration ≤ $maxDuration; start ≤ now + $nowToStartTimeMaxDuration; now - $endTimeToNowMaxDuration ≤ end"

@Composable
private fun DurationRow(
    modifier: Modifier = Modifier,
    title: String,
    duration: Duration,
    onDurationChange: (Duration) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = title)
        TextButton(
            onClick = { showDialog = true },
            content = { Text(text = "$duration", fontWeight = FontWeight.Bold) }
        )
    }

    if (showDialog) {
        DurationPickerDialog(
            title = title,
            initDuration = duration,
            onDismissRequest = { showDialog = false },
            onDurationSelect = onDurationChange
        )
    }
}


private enum class DurationMode {
    HOURS, DAYS
}

@Composable
private fun DurationPickerDialog(
    title: String,
    initDuration: Duration,
    onDismissRequest: () -> Unit,
    onDurationSelect: (Duration) -> Unit,
) {
    var mode: DurationMode by remember {
        initDuration.toComponents { days, hours, _, _, _ ->
            mutableStateOf(if (hours == 0) DAYS else HOURS)
        }
    }

    val state = remember {
        val number = when (mode) {
            HOURS -> initDuration.inWholeHours
            DAYS -> initDuration.inWholeDays
        }
        TextFieldState(initialText = number.toString())
    }

    val duration: Duration? by remember {
        computedStateOf {
            state.text.toString().toIntOrNull()?.let { number ->
                when (mode) {
                    HOURS -> number.hours
                    DAYS -> number.days
                }
            }
        }
    }

    CPSDialog(
        onDismissRequest = onDismissRequest,
        dismissOnClickOutside = false
    ) {
        OutlinedTextField(
            state = state,
            inputTransformation = InputTransformation.byValue { current, proposed ->
                proposed.filter { it.isDigit() }
            },
            lineLimits = SingleLine,
            keyboardOptions = KeyboardOptions.Default.copy(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(
                color = cpsColors.content,
                fontSize = 18.sp,
                textAlign = TextAlign.Center
            ),
            label = {
                Text(title)
            }
        )

        Row {
            CPSRadioButtonTitled(
                title = { Text("hours") },
                selected = mode == HOURS,
                onClick = { mode = HOURS }
            )
            CPSRadioButtonTitled(
                title = { Text("days") },
                selected = mode == DAYS,
                onClick = { mode = DAYS }
            )
        }

        CPSDialogCancelAcceptButtons(
            acceptTitle = "Save",
            acceptEnabled = duration != null,
            onCancelClick = onDismissRequest
        ) {
            onDurationSelect(checkNotNull(duration))
            onDismissRequest()
        }
    }
}
