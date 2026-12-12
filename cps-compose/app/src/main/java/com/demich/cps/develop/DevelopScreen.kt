package com.demich.cps.develop

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.Button
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.demich.cps.community.codeforces.CodeforcesNewEntriesDataStore
import com.demich.cps.navigation.CPSNavigator
import com.demich.cps.navigation.Screen
import com.demich.cps.navigation.ScreenStaticTitleState
import com.demich.cps.platforms.Platform
import com.demich.cps.profiles.managers.ProfileManager
import com.demich.cps.profiles.managers.RatedProfileManager
import com.demich.cps.profiles.ratedEntries
import com.demich.cps.ui.CPSDefaults
import com.demich.cps.ui.CPSIconButton
import com.demich.cps.ui.CPSIcons
import com.demich.cps.ui.CPSRadioButtonTitled
import com.demich.cps.ui.bottombar.AdditionalBottomBarBuilder
import com.demich.cps.ui.bottomprogressbar.ProgressBarInfo
import com.demich.cps.ui.bottomprogressbar.progressBarsViewModel
import com.demich.cps.ui.lazylist.LazyColumnWithScrollBar
import com.demich.cps.ui.theme.cpsColors
import com.demich.cps.utils.context
import com.demich.cps.utils.onNotNull
import com.demich.cps.workers.CPSWorkersDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.random.Random
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid

@Composable
private fun DevelopScreen() {
    //TestHandles(modifier = Modifier.fillMaxWidth())
    Column {
        WorkersList(modifier = Modifier.fillMaxWidth().weight(1f))
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WorkersEventsInfo()
            NewEntriesCfInfo()
        }
    }
}

private fun developAdditionalBottomBarBuilder(): AdditionalBottomBarBuilder = {
    val progressBarsViewModel = progressBarsViewModel()

    CPSIconButton(icon = CPSIcons.Add) {
        progressBarsViewModel.doJob(id = Uuid.random().toString()) {
            val total = Random.nextInt(5, 15)
            send(ProgressBarInfo(total = total, title = total.toString()))
            repeat(total) {
                delay(1.seconds)
                send(ProgressBarInfo(total = total, title = total.toString(), current = it + 1))
            }
        }
    }
}

@Composable
fun CPSNavigator.ScreenScope<Screen.Development>.NavContentDevelopmentScreen() {
    screenTitle = ScreenStaticTitleState("develop")

    DevelopScreen()

    bottomBar = developAdditionalBottomBarBuilder()
}

@Composable
private fun NewEntriesCfInfo(
    modifier: Modifier = Modifier
) {
    val context = context

    val state = remember {
        CodeforcesNewEntriesDataStore(context).commonNewEntries.asFlow().map { it.size }
    }.collectAsStateWithLifecycle(initialValue = null)

    state.onNotNull { count ->
        InfoText(
            modifier = modifier,
            text = "cf new entries: $count"
        )
    }
}

@Composable
private fun WorkersEventsInfo(modifier: Modifier = Modifier) {
    val context = context

    val state = remember {
        CPSWorkersDataStore(context).executions.asFlow().map { it.values.sumOf { it.size } }
    }.collectAsStateWithLifecycle(initialValue = null)

    state.onNotNull { count ->
        InfoText(
            modifier = modifier,
            text = "work events: $count"
        )
    }
}

@Composable
private fun InfoText(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        modifier = modifier,
        text = text,
        style = CPSDefaults.MonospaceTextStyle.copy(fontSize = 16.sp)
    )
}

@Composable
private fun ContentLoadingButton(
    text: String,
    block: suspend () -> Unit
) {
    val scope = rememberCoroutineScope()
    var enabled by rememberSaveable { mutableStateOf(true) }
    Button(
        enabled = enabled,
        onClick = {
            enabled = false
            scope.launch(Dispatchers.Default) {
                block()
                enabled = true
            }
        }
    ) {
        Text(text = text)
    }
}

@Composable
private fun TestHandles(
    modifier: Modifier = Modifier
) {
    val managers = remember { ProfileManager.ratedEntries() }

    var selectedPlatform: Platform by rememberSaveable {
        mutableStateOf(codeforces)
    }

    Row(modifier = modifier) {
        HandlesList(
            manager = managers.first { it.platform == selectedPlatform },
            modifier = Modifier.weight(1f)
        )
        Column(
            modifier = Modifier.weight(1f)
        ) {
            managers.forEach { manager ->
                CPSRadioButtonTitled(
                    title = { Text(text = manager.platform.name) },
                    selected = selectedPlatform == manager.platform
                ) {
                    selectedPlatform = manager.platform
                }
            }
        }
    }
}

@Composable
private fun HandlesList(
    manager: RatedProfileManager<*>,
    modifier: Modifier = Modifier
) {
    LazyColumnWithScrollBar(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        items(4000) { rating ->
            Text(
                text = manager.makeRatedSpan(
                    text = rating.toString(),
                    rating = rating,
                    cpsColors = cpsColors
                )
            )
        }
    }
}

