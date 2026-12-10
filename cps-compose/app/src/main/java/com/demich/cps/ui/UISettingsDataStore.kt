package com.demich.cps.ui

import android.content.Context
import com.demich.cps.platforms.Platform
import com.demich.cps.ui.bottombar.NavigationLayoutType
import com.demich.cps.ui.theme.DarkLightMode
import com.demich.datastore_itemized.ItemizedDataStore
import com.demich.datastore_itemized.combine
import com.demich.datastore_itemized.dataStoreWrapper
import com.demich.datastore_itemized.value


val Context.settingsUI: UISettingsDataStore
    get() = UISettingsDataStore(this)

class UISettingsDataStore(context: Context): ItemizedDataStore(context.datastore) {
    val devModeEnabled = itemBoolean(name = "develop_enabled", defaultValue = false)

    val darkLightMode = itemEnum<DarkLightMode>(name = "dark_light_mode", defaultValue = SYSTEM)

    val usePlatformColors = itemBoolean(name = "use_platform_colors", defaultValue = false)

    val coloredStatusBar = itemBoolean(name = "use_status_bar", defaultValue = true)
    val statusBarDisabledPlatforms = itemEnumSet<Platform>(name = "status_bar_disabled_platforms")
    val statusBarRankSelector = itemEnum<CombinedRatingColorSpecs.RankSelector>(name = "status_bar_rank_selector", defaultValue = Max)

    val navigationLayoutType = itemEnum<NavigationLayoutType>(name = "navigation_bar_layout", defaultValue = start)
}

private val Context.datastore by dataStoreWrapper("settings_ui")

val UISettingsDataStore.colorsSpecs get() = combine {
    CPSColorsSpecs(
        darkLightMode = darkLightMode.value,
        usePlatformColors = usePlatformColors.value
    )
}

val UISettingsDataStore.bottomNavBarSpecs get() = combine {
    CPSBottomNavBarSpecs(
        layoutType = navigationLayoutType.value
    )
}

val UISettingsDataStore.combinedColorSpecs
    get() = combine {
        if (coloredStatusBar.value) {
            CombinedRatingColorSpecs(
                disabledPlatforms = statusBarDisabledPlatforms.value,
                rankSelector = statusBarRankSelector.value
            )
        } else {
            null
        }
    }

val UISettingsDataStore.uiSpecs get() = combine {
    CPSUiSpecs(
        devModeEnabled = devModeEnabled.value,
        cpsColorsSpecs = colorsSpecs.value,
        bottomBarSpecs = bottomNavBarSpecs.value
    )
}

data class CPSColorsSpecs(
    val darkLightMode: DarkLightMode,
    val usePlatformColors: Boolean
)

data class CPSBottomNavBarSpecs(
    val layoutType: NavigationLayoutType
)

data class CombinedRatingColorSpecs(
    val disabledPlatforms: Set<Platform>,
    val rankSelector: RankSelector
) {
    enum class RankSelector {
        Min, Max
    }
}

data class CPSUiSpecs(
    val devModeEnabled: Boolean,
    val cpsColorsSpecs: CPSColorsSpecs,
    val bottomBarSpecs: CPSBottomNavBarSpecs
)