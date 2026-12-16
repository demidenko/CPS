package com.demich.cps.contests.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.demich.cps.LocalDevModeEnabled
import com.demich.cps.contests.LocalContestsUnitsFactory
import com.demich.cps.contests.database.ContestPlatform
import com.demich.cps.contests.database.toGeneralPlatform
import com.demich.cps.navigation.CPSNavigator
import com.demich.cps.navigation.Screen
import com.demich.cps.navigation.ScreenStaticTitleState
import com.demich.cps.platforms.Platform
import com.demich.cps.platforms.api.clist.ClistApiAccess
import com.demich.cps.ui.settings.SettingsColumn
import com.demich.cps.utils.LaunchedEffectOneTime
import com.demich.cps.utils.backgroundCoroutineScope
import com.demich.cps.utils.onNotNull
import com.demich.datastore_itemized.edit
import com.demich.datastore_itemized.flowOf
import com.demich.datastore_itemized.value
import kotlinx.coroutines.launch
import kotlin.time.Duration

@Composable
private fun ContestsSettingsScreen() {
    val unitsFactory = LocalContestsUnitsFactory.current
    val settingsStorage = remember { unitsFactory.settingsStorage() }

    val scope = backgroundCoroutineScope

    val devModeEnabled = LocalDevModeEnabled.current

    val specsState = remember { settingsStorage.flowOfSpecs() }
        .collectAsState(initial = null)

    SettingsColumn {
        specsState.onNotNull { specs ->
            ContestPlatformsSettingsItem(
                enabledPlatforms = specs.enabledPlatforms,
                onCheckedChange = { platform, checked ->
                    scope.launch {
                        settingsStorage.enabledPlatforms.edit {
                            if (checked) add(platform) else remove(platform)
                        }
                    }
                },
                onClistCheckedChange = { resource, checked ->
                    scope.launch {
                        settingsStorage.clistAdditionalResources.edit {
                            if (checked) add(index = 0, resource) else remove(resource)
                        }
                    }
                }
            )

            DateConstraintsSettingsItem(
                dateConstraints = specs.dateConstraints,
                onChange = {
                    scope.launch {
                        settingsStorage.edit {
                            contestMaxDuration.value = it.maxDuration
                            contestMaxNowToStart.value = it.nowToStartTimeMaxDuration
                            contestMaxEndToNow.value = it.endTimeToNowMaxDuration
                        }
                    }
                }
            )

            ClistApiAccessSettingsItem(
                apiAccess = specs.clistApiAccess,
                onChange = {
                    scope.launch {
                        settingsStorage.edit {
                            clistApiLogin.value = it.login
                            clistApiKey.value = it.key
                        }
                    }
                }
            )

            AutoUpdateSettingsItem(
                selected = specs.autoUpdateInterval,
                onChange = {
                    scope.launch {
                        with(unitsFactory.work()) {
                            if (it == null) stop()
                            settingsStorage.autoUpdateInterval.save(it)
                            if (it != null) enqueueIfEnabled()
                        }
                    }
                }
            )
        }

        if (devModeEnabled) {
            DeletedContestsSettingsItem(item = unitsFactory.infoStorage().ignoredContests)
        }
    }

    LaunchedEffectOneTime {
        val snapshot = settingsStorage.fetchSettingsSnapshot()
        unitsFactory.infoStorage().settingsSnapshot.update {
            // do not override
            it ?: snapshot
        }
    }
}

@Composable
fun CPSNavigator.ScreenScope<Screen.ContestsSettings>.NavContentContestsSettingsScreen() {
    screenTitle = ScreenStaticTitleState("contests", "settings")

    ContestsSettingsScreen()
}

companion val Platform.contestPlatforms: List<Platform> =
    (ContestPlatform.entries - ContestPlatform.unknown).map { it.toGeneralPlatform() }

private data class Specs(
    val enabledPlatforms: ContestsCombinedEnabledPlatforms,
    val dateConstraints: ContestDateRelativeConstraints,
    val clistApiAccess: ClistApiAccess?,
    val autoUpdateInterval: Duration?
)

private fun ContestsSettingsDataStore.flowOfSpecs() = flowOf {
    Specs(
        enabledPlatforms = combinedEnabledPlatforms.value,
        dateConstraints = contestsDateConstraints.value,
        clistApiAccess = clistApiAccess.value,
        autoUpdateInterval = autoUpdateInterval.value
    )
}