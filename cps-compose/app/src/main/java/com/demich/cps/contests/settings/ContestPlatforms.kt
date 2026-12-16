package com.demich.cps.contests.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material.ProvideTextStyle
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.demich.cps.contests.database.toContestPlatform
import com.demich.cps.contests.fetching.ContestsFetchSource
import com.demich.cps.platforms.Platform
import com.demich.cps.platforms.api.clist.ClistResource
import com.demich.cps.platforms.utils.clistResourceId
import com.demich.cps.ui.CPSCheckBox
import com.demich.cps.ui.CPSDefaults
import com.demich.cps.ui.CPSIconButton
import com.demich.cps.ui.CPSIcons
import com.demich.cps.ui.PlatformIcon
import com.demich.cps.ui.WordsWithCounterOnOverflow
import com.demich.cps.ui.settings.Expandable
import com.demich.cps.ui.settings.SettingsContainerScope
import com.demich.cps.ui.settings.Subtitle
import com.demich.cps.ui.theme.cpsColors
import com.demich.kotlin_stdlib_boost.toEnumSet

@Composable
context(scope: SettingsContainerScope)
fun ContestPlatformsSettingsItem(
    enabledPlatforms: ContestsCombinedEnabledPlatforms,
    onCheckedChange: (Platform, Boolean) -> Unit,
    onClistCheckedChange: (ClistResource, Boolean) -> Unit
) {
    Expandable(
        title = "Platforms",
        collapsedContent = {
            EnabledPlatformsSubtitle(
                enabledPlatforms = enabledPlatforms
            )
        },
        expandedContent = {
            ContestPlatformsSettingsItemExpandedContent(
                enabledPlatforms = enabledPlatforms,
                onCheckedChange = onCheckedChange,
                onClistCheckedChange = onClistCheckedChange
            )
        }
    )
}

@Composable
context(scope: SettingsContainerScope)
private fun EnabledPlatformsSubtitle(
    enabledPlatforms: ContestsCombinedEnabledPlatforms
) {
    Subtitle(
        selected = remember(enabledPlatforms) {
            buildList {
                enabledPlatforms.platforms.sortedBy { it.ordinal }.forEach { add(it.name) }
                addAll(enabledPlatforms.clistResources.platformNames())
            }
        }
    )
}

@Composable
private fun ContestPlatformsSettingsItemExpandedContent(
    enabledPlatforms: ContestsCombinedEnabledPlatforms,
    onCheckedChange: (Platform, Boolean) -> Unit,
    onClistCheckedChange: (ClistResource, Boolean) -> Unit
) {
    val availableSources = remember {
        Platform.contestPlatforms.associateWith { platform ->
            val platform = platform.toContestPlatform()
            ContestsFetchSource.entries.filter { platform in it.platforms }.toEnumSet()
        }
    }

    Column {
        Platform.contestPlatforms.forEach { platform ->
            PlatformCheckRow(
                platform = platform,
                availableSources = availableSources.getValue(platform),
                isChecked = platform in enabledPlatforms.platforms,
                onCheckedChange = { onCheckedChange(platform, it) }
            )
        }
        ClistAdditionalRow(
            resources = enabledPlatforms.clistResources,
            onCheckedChange = onClistCheckedChange
        )
    }
}

@Composable
private fun PlatformCheckRow(
    platform: Platform,
    availableSources: Set<ContestsFetchSource>,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LeadingIcon(platform = platform)
        Text(
            text = platform.name,
            style = CPSDefaults.MonospaceTextStyle,
            modifier = Modifier.weight(1f)
        )
        if (isChecked && availableSources.size > 1) {
            FetchSourcesSetupButton(
                platform = platform,
                fetchSources = availableSources
            )
        }
        CPSCheckBox(
            checked = isChecked,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun FetchSourcesSetupButton(
    platform: Platform,
    fetchSources: Set<ContestsFetchSource>
) {
    var showDialog by remember { mutableStateOf(false) }
    CPSIconButton(icon = CPSIcons.SetupFetchSources) {
        showDialog = true
    }
    if (showDialog) {
        FetchPriorityListDialog(
            platform = platform,
            availableOptions = fetchSources,
            onDismissRequest = { showDialog = false }
        )
    }
}

@Composable
private fun ClistAdditionalRow(
    resources: List<ClistResource>,
    onCheckedChange: (ClistResource, Boolean) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }

    Row(verticalAlignment = Alignment.CenterVertically) {
        LeadingIcon(platform = clist)
        Column(modifier = Modifier.weight(1f)) {
            Text(text = "clist additional", style = CPSDefaults.MonospaceTextStyle)
            if (resources.isNotEmpty()) {
                ProvideTextStyle(TextStyle(fontSize = 10.sp, color = cpsColors.contentAdditional)) {
                    WordsWithCounterOnOverflow(words = resources.platformNames())
                }
            }
        }
        CPSIconButton(icon = CPSIcons.EditList) {
            showDialog = true
        }
    }

    if (showDialog) {
        ClistAdditionalResourcesDialog(
            selected = resources,
            onCheckedChange = onCheckedChange,
            onDismissRequest = { showDialog = false }
        )
    }
}

@Composable
private fun LeadingIcon(platform: Platform) =
    PlatformIcon(
        platform = platform,
        size = 28.sp,
        color = cpsColors.content,
        modifier = Modifier.padding(end = 8.dp)
    )

private fun Iterable<ClistResource>.platformNames(): List<String> =
    map { resource ->
        val platform = Platform.entries.firstOrNull { it.clistResourceId == resource.id }
        platform?.name ?: resource.name
    }