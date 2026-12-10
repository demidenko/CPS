package com.demich.cps

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavGraphBuilder
import com.demich.cps.community.NavContentCommunityScreen
import com.demich.cps.community.codeforces.NavContentCodeforcesBlog
import com.demich.cps.community.follow.NavContentCommunityFollowListScreen
import com.demich.cps.community.settings.NavContentCommunitySettingsScreen
import com.demich.cps.community.settings.settingsCommunity
import com.demich.cps.contests.NavContentContestsScreen
import com.demich.cps.contests.settings.NavContentContestsSettingsScreen
import com.demich.cps.develop.NavContentDevelopmentScreen
import com.demich.cps.navigation.CPSNavigator
import com.demich.cps.navigation.Screen
import com.demich.cps.navigation.navBarState
import com.demich.cps.navigation.navEntry
import com.demich.cps.navigation.rememberCPSNavigator
import com.demich.cps.profiles.NavContentProfilesExpandedScreen
import com.demich.cps.profiles.NavContentProfilesScreen
import com.demich.cps.profiles.NavContentProfilesSettingsScreen
import com.demich.cps.profiles.managers.CodeforcesProfileManager
import com.demich.cps.ui.CPSScaffold
import com.demich.cps.ui.CPSScaffoldSpecs
import com.demich.cps.ui.settingsUI
import com.demich.cps.ui.theme.CPSTheme
import com.demich.cps.ui.uiSpecs
import com.demich.cps.utils.ProvideBackgroundCoroutineScope
import com.demich.cps.utils.ProvideSystemTimeZone
import com.demich.cps.utils.collectAsStateWithNull
import com.demich.cps.utils.context
import com.demich.cps.utils.onNotNull
import com.demich.cps.workers.enqueueEnabledWorkers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity: ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()

        lifecycleScope.launch(Dispatchers.Default) {
            lifecycle.repeatOnLifecycle(state = CREATED) {
                appStartUp(this@MainActivity)
            }
        }

        setContent {
            CPSStaticProviders {
                CPSSpecsProviders(content = ::CPSContent)
            }
        }
    }
}

@Composable
private fun CPSContent(
    specs: CPSScaffoldSpecs
) {
    val navigator = rememberCPSNavigator()

    val navBuilder = remember { builder(navigator) }

    CPSScaffold(
        specs = specs,
        navBarState = navigator::navBarState,
        onNavigateToScreen = navigator::navigateTo,
        topBarContent = { navigator.TopBarWithStatusBar(modifier = Modifier.fillMaxWidth()) }
    ) {
        navigator.NavHost(builder = navBuilder)
    }
}

private fun builder(navigator: CPSNavigator): NavGraphBuilder.() -> Unit = {
    navigator.navEntry<Screen.Profiles> {
        NavContentProfilesScreen(
            navigateToProfileScreen = { platform ->
                navigator.navigateTo(Screen.ProfileExpanded(platform))
            }
        )
    }

    navigator.navEntry<Screen.ProfileExpanded> {
        NavContentProfilesExpandedScreen(
            navigateToSettings = {
                val platform = screen.platform
                navigator.navigateTo(Screen.ProfileSettings(platform))
            },
            navigateBack = {
                navigator.popBack()
            }
        )
    }

    navigator.navEntry<Screen.ProfileSettings> {
        NavContentProfilesSettingsScreen()
    }

    navigator.navEntry<Screen.Community> {
        NavContentCommunityScreen(
            navigateToSettings = { navigator.navigateTo(Screen.CommunitySettings) },
            navigateToFollowList = { navigator.navigateTo(Screen.CommunityFollowList) }
        )
    }

    navigator.navEntry<Screen.CommunitySettings> {
        NavContentCommunitySettingsScreen()
    }

    navigator.navEntry<Screen.CommunityFollowList> {
        NavContentCommunityFollowListScreen(
            navigateToBlogScreen = { id ->
                navigator.navigateTo(Screen.CommunityCodeforcesBlog(blogId = id))
            }
        )
    }

    navigator.navEntry<Screen.CommunityCodeforcesBlog> {
        NavContentCodeforcesBlog()
    }

    navigator.navEntry<Screen.Contests> {
        NavContentContestsScreen(
            navigateToSettings = { navigator.navigateTo(Screen.ContestsSettings) }
        )
    }

    navigator.navEntry<Screen.ContestsSettings> {
        NavContentContestsSettingsScreen()
    }

    navigator.navEntry<Screen.Development> {
        NavContentDevelopmentScreen()
    }
}

@Composable
private fun CPSSpecsProviders(
    content: @Composable (CPSScaffoldSpecs) -> Unit
) {
    val context = context

    val uiSpecsState = remember { context.settingsUI.uiSpecs }.collectAsStateWithNull()
    uiSpecsState.onNotNull { uiSpecs ->
        CompositionLocalProvider(LocalDevModeEnabled provides uiSpecs.devModeEnabled) {
            CPSTheme(specs = uiSpecs.cpsColorsSpecs) {
                content(CPSScaffoldSpecs(bottomBarSpecs = uiSpecs.bottomBarSpecs))
            }
        }
    }
}

@Composable
private fun CPSStaticProviders(
    content: @Composable () -> Unit
) {
    ProvideSystemTimeZone {
        ProvideBackgroundCoroutineScope {
            CompositionLocalProvider(LocalCodeforcesProfileManager provides CodeforcesProfileManager()) {
                content()
            }
        }
    }
}

val LocalDevModeEnabled = compositionLocalOf { false }

val LocalCodeforcesProfileManager = staticCompositionLocalOf<CodeforcesProfileManager> {
    throw IllegalAccessException()
}

private suspend fun appStartUp(context: Context) {
    //init items with dynamic defaults
    //TODO: not perfect solution, default still can run multiple times
    context.settingsCommunity.codeforcesLocale.update { it }

    //workers
    context.enqueueEnabledWorkers()
}