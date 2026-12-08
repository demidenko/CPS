package com.demich.cps.ui.topbar

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.DropdownMenu
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.demich.cps.platforms.Platform
import com.demich.cps.profiles.managers.ProfileManager
import com.demich.cps.profiles.managers.flowOfEnabledProfiles
import com.demich.cps.profiles.managers.platform
import com.demich.cps.profiles.managers.ratedEntries
import com.demich.cps.profiles.managers.sortByPlatformsOrder
import com.demich.cps.profiles.settingsProfiles
import com.demich.cps.ui.CPSCheckBox
import com.demich.cps.ui.CPSDefaults
import com.demich.cps.ui.CPSIconButton
import com.demich.cps.ui.CPSIcons
import com.demich.cps.ui.CombinedRatingColorSpecs
import com.demich.cps.ui.TextButtonsSelectRow
import com.demich.cps.ui.UISettingsDataStore
import com.demich.cps.ui.settingsUI
import com.demich.cps.ui.theme.cpsColors
import com.demich.cps.utils.backgroundCoroutineScope
import com.demich.cps.utils.collectAsStateWithNull
import com.demich.cps.utils.context
import com.demich.cps.utils.onNotNull
import com.demich.datastore_itemized.combine
import com.demich.datastore_itemized.edit
import com.demich.datastore_itemized.saveIn
import com.demich.datastore_itemized.value
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch


@Composable
internal fun StatusBarButtons(
    modifier: Modifier = Modifier
) {
    val context = context
    val settingsUI = remember { context.settingsUI }

    val enabledPlatformsState = remember {
        ProfileManager.ratedEntries().flowOfEnabledProfiles(context)
            .map { it.map { it.platform } }
            .combine(context.settingsProfiles.platformsOrder.asFlow()) { platforms, order ->
                platforms.sortByPlatformsOrder(order) { it }
            }
    }.collectAsState(initial = null)

    val specsState = remember { settingsUI.combinedColorSpecs }.collectAsStateWithNull()

    val scope = backgroundCoroutineScope
    enabledPlatformsState.onNotNull { platforms ->
        if (platforms.isNotEmpty()) {
            specsState.onNotNull { specs ->
                StatusBarButtons(
                    modifier = modifier,
                    coloredStatusBar = specs.enabled,
                    rankSelector = specs.selector,
                    platforms = platforms,
                    disabledPlatforms = specs.disabledPlatforms,
                    onSetEnabled = { settingsUI.coloredStatusBar.saveIn(scope, it) },
                    onSetRankSelector = { settingsUI.statusBarRankSelector.saveIn(scope, it) },
                    onCheckedChange = { platform, checked ->
                        scope.launch {
                            settingsUI.statusBarDisabledPlatforms.edit {
                                if (checked) remove(platform) else add(platform)
                            }
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun StatusBarButtons(
    modifier: Modifier = Modifier,
    coloredStatusBar: Boolean,
    rankSelector: CombinedRatingColorSpecs.RankSelector,
    platforms: List<Platform>,
    disabledPlatforms: Set<Platform>,
    onSetEnabled: (Boolean) -> Unit,
    onSetRankSelector: (CombinedRatingColorSpecs.RankSelector) -> Unit,
    onCheckedChange: (Platform, Boolean) -> Unit
) {
    var showPopup by rememberSaveable { mutableStateOf(false) }
    val noneEnabled = platforms.all { it in disabledPlatforms }

    Row(modifier = modifier) {
        CPSIconButton(
            icon = CPSIcons.StatusBar,
            onState = coloredStatusBar && !noneEnabled,
        ) {
            if (noneEnabled) {
                showPopup = true
            } else {
                onSetEnabled(!coloredStatusBar)
            }
        }

        if (coloredStatusBar) Box {
            CPSIconButton(
                icon = CPSIcons.MoveDown,
                onClick = { showPopup = true }
            )
            StatusBarPlatformsPopup(
                expanded = showPopup,
                rankSelector = rankSelector,
                onSetRankSelector = onSetRankSelector,
                disabledPlatforms = disabledPlatforms,
                onCheckedChange = onCheckedChange,
                platforms = platforms,
                onDismissRequest = { showPopup = false }
            )
        }
    }
}


@Composable
private fun StatusBarPlatformsPopup(
    expanded: Boolean,
    rankSelector: CombinedRatingColorSpecs.RankSelector,
    onSetRankSelector: (CombinedRatingColorSpecs.RankSelector) -> Unit,
    disabledPlatforms: Set<Platform>,
    onCheckedChange: (Platform, Boolean) -> Unit,
    platforms: List<Platform>,
    onDismissRequest: () -> Unit
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.background(cpsColors.backgroundAdditional)
    ) {
        platforms.forEach { platform ->
            Row(modifier = Modifier.padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                CPSCheckBox(
                    checked = platform !in disabledPlatforms,
                    onCheckedChange = { checked -> onCheckedChange(platform, checked) }
                )
                Text(text = platform.name, style = CPSDefaults.MonospaceTextStyle)
            }
        }
        TextButtonsSelectRow(
            values = CombinedRatingColorSpecs.RankSelector.entries,
            selectedValue = rankSelector,
            text = { value ->
                when (value) {
                    Min -> "worst"
                    Max -> "best"
                }
            },
            onSelect = onSetRankSelector,
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .align(Alignment.CenterHorizontally)
        )
    }
}

// TODO: there is CombinedRatingColorSpecs public class
private data class Specs(
    val enabled: Boolean,
    val disabledPlatforms: Set<Platform>,
    val selector: CombinedRatingColorSpecs.RankSelector
)

private val UISettingsDataStore.combinedColorSpecs
    get() = combine {
        Specs(
            enabled = coloredStatusBar.value,
            disabledPlatforms = statusBarDisabledPlatforms.value,
            selector = statusBarRankSelector.value
        )
    }