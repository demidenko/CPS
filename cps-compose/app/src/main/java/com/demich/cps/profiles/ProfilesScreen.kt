package com.demich.cps.profiles

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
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
import com.demich.cps.navigation.CPSNavigator
import com.demich.cps.navigation.Screen
import com.demich.cps.navigation.ScreenStaticTitleState
import com.demich.cps.platforms.Platform
import com.demich.cps.profiles.managers.CListProfileManager
import com.demich.cps.profiles.managers.ProfileManager
import com.demich.cps.profiles.managers.ProfileResultWithManager
import com.demich.cps.profiles.managers.RatedProfileManager
import com.demich.cps.profiles.managers.flowOfEnabledProfiles
import com.demich.cps.profiles.managers.platform
import com.demich.cps.profiles.managers.profileManagerOf
import com.demich.cps.profiles.userinfo.ProfileResult
import com.demich.cps.profiles.userinfo.UserInfo
import com.demich.cps.ui.CPSDefaults
import com.demich.cps.ui.CPSIconButton
import com.demich.cps.ui.CPSIcons
import com.demich.cps.ui.CPSReloadingButton
import com.demich.cps.ui.bottomprogressbar.progressBarsViewModel
import com.demich.cps.ui.lazylist.itemsNotEmpty
import com.demich.cps.ui.theme.cpsColors
import com.demich.cps.utils.backgroundCoroutineScope
import com.demich.cps.utils.collectAsState
import com.demich.cps.utils.context
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch


@Composable
private fun ProfilesScreen(
    profiles: List<ProfileResultWithManager<*>>,
    onExpandProfile: (Platform) -> Unit,
    reorderEnabled: Boolean,
) {
    val context = context
    val viewModel = profilesViewModel()

    val loadingStatuses by viewModel.flowOfLoadingStatuses.collectAsState()

    val profilePlatforms = if (reorderEnabled) profiles.map { it.platform } else null

    LazyColumn(
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(vertical = 10.dp)
    ) {
        itemsNotEmpty(
            items = profiles,
            key = { it.platform },
            onEmptyMessage = { Text(text = "Profiles are not defined") }
        ) {
            ProfilePanel(
                platform = it.platform,
                loadingStatus = loadingStatuses[it.platform] ?: PENDING,
                onReloadRequest = { viewModel.reload(it.manager, context) },
                onExpandRequest = { onExpandProfile(it.platform) },
                visibleOrder = profilePlatforms,
                modifier = Modifier
                    .padding(start = 10.dp)
                    .animateItem(),
                content = { PanelContent(it) }
            )
        }
    }
}

@Composable
private fun <U: UserInfo> PanelContent(it: ProfileResultWithManager<U>) =
    it.manager.PanelContent(it.profileResult)

@Composable
fun CPSNavigator.ScreenScope<Screen.Profiles>.NavContentProfilesScreen(
    navigateToProfileScreen: (Platform) -> Unit
) {
    val context = context
    val profiles by collectAsState { flowOfProfilesOrder(context) }

    var reorderEnabled by rememberSaveable { mutableStateOf(false) }

    screenTitle = ScreenStaticTitleState("profiles")

    menu =
        if (profiles.size > 1) {
            {
                CPSDropdownMenuItem(
                    title = "Reorder",
                    icon = CPSIcons.Reorder,
                    onClick = { reorderEnabled = true }
                )
            }
        } else {
            null
        }

    ProfilesScreen(
        profiles = profiles,
        onExpandProfile = navigateToProfileScreen,
        reorderEnabled = reorderEnabled
    )

    bottomBar = {
        ProfilesBottomBar(
            enabledPlatforms = profiles.map { it.platform },
            reorderEnabled = reorderEnabled,
            onReorderDone = { reorderEnabled = false }
        )
    }
}

@Composable
private fun ProfilesBottomBar(
    enabledPlatforms: List<Platform>,
    reorderEnabled: Boolean,
    onReorderDone: () -> Unit
) {
    if (reorderEnabled) {
        CPSIconButton(
            icon = CPSIcons.ReorderDone,
            onClick = onReorderDone
        )
    } else {
        AddProfileButton(enabledPlatforms = enabledPlatforms)
        ReloadProfilesButton(enabledPlatforms = enabledPlatforms)
    }
}

@Composable
private fun ReloadProfilesButton(
    enabledPlatforms: List<Platform>
) {
    val context = context
    val viewModel = profilesViewModel()

    val loadingStatus by remember(enabledPlatforms) {
        viewModel.flowOfLoadingStatus(enabledPlatforms)
    }.collectAsState(initial = null)

    CPSReloadingButton(
        loadingStatus = loadingStatus,
        enabled = enabledPlatforms.isNotEmpty(),
        onClick = {
            enabledPlatforms.forEach {
                viewModel.reload(profileManagerOf(it), context)
            }
        }
    )
}

@Composable
private fun AddProfileMenuItem(platform: Platform, onSelect: () -> Unit) {
    DropdownMenuItem(
        onClick = onSelect,
        content = {
            Text(
                text = when (platform) {
                    clist -> "import from clist.by"
                    else -> platform.name
                },
                style = CPSDefaults.MonospaceTextStyle
            )
        }
    )
}

@Composable
private fun AddProfileButton(
    enabledPlatforms: List<Platform>
) {
    var showMenu by remember { mutableStateOf(false) }
    var selectedPlatform: Platform? by remember { mutableStateOf(null) }

    val progressBarsViewModel = progressBarsViewModel()
    val clistImportIsRunning by progressBarsViewModel.clistImportIsRunningState()

    Box {
        CPSIconButton(
            icon = CPSIcons.Add,
            enabled = !clistImportIsRunning,
            onClick = { showMenu = true }
        )

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false },
            modifier = Modifier.background(cpsColors.backgroundAdditional)
        ) {
            val platforms: List<Platform> = remember(enabledPlatforms) {
                val all = Platform.profileScreenPlatforms
                all - enabledPlatforms + Platform.clist
            }

            platforms.forEach { platform ->
                AddProfileMenuItem(platform = platform) {
                    showMenu = false
                    selectedPlatform = platform
                }
            }
        }
    }

    selectedPlatform?.let { platform ->
        if (platform == clist) {
            CListImportDialog(
                onDismissRequest = { selectedPlatform = null }
            )
        } else {
            ChangeSavedProfileDialog(
                manager = profileManagerOf(platform),
                initial = null,
                onDismissRequest = { selectedPlatform = null }
            )
        }
    }
}

companion val Platform.profileScreenPlatforms: List<Platform> = [
    codeforces,
    atcoder,
    codechef,
    dmoj,
    acmp,
    timus
]

companion fun ProfileManager.entries(): List<ProfileManager<*>> =
    Platform.profileScreenPlatforms.map { profileManagerOf(it) }

companion fun ProfileManager.ratedEntries(): List<RatedProfileManager<*>> =
    entries().filterIsInstance<RatedProfileManager<*>>()

@Composable
internal fun <U: UserInfo> ChangeSavedProfileDialog(
    manager: ProfileManager<U>,
    initial: ProfileResult<U>?,
    onDismissRequest: () -> Unit
) {
    val context = context
    val scope = backgroundCoroutineScope
    DialogProfileSelector(
        manager = manager,
        initial = initial,
        onDismissRequest = onDismissRequest,
        onResult = { scope.launch { manager.profileStorage(context).saveProfile(it) } }
    )
}

@Composable
private fun CListImportDialog(
    onDismissRequest: () -> Unit
) {
    val context = context
    val profilesViewModel = profilesViewModel()
    val progressBarsViewModel = progressBarsViewModel()
    DialogProfileSelector(
        manager = CListProfileManager(),
        initial = null,
        onDismissRequest = onDismissRequest,
        onResult = {
            if (it is ProfileResult.Success) {
                profilesViewModel.runClistImport(
                    cListUserInfo = it.userInfo,
                    progressBarsViewModel = progressBarsViewModel,
                    context = context
                )
            }
        }
    )
}

fun <T> Collection<T>.sortByPlatformsOrder(order: List<Platform>, block: (T) -> Platform): List<T> =
    sortedBy {
        val platform = block(it)
        val index = order.indexOf(platform)
        // missing should be in the end
        if (index == -1) order.size + platform.ordinal
        else index
    }

private fun flowOfProfilesOrder(context: Context) =
    combine(
        flow = ProfileManager.entries().flowOfEnabledProfiles(context),
        flow2 = context.settingsProfiles.platformsOrder.asFlow()
    ) { profiles, order ->
        profiles.sortByPlatformsOrder(order) { it.platform }
    }