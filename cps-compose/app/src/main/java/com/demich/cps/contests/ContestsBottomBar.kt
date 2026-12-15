package com.demich.cps.contests

import androidx.compose.runtime.Composable
import com.demich.cps.ui.CPSIconButton
import com.demich.cps.ui.CPSIcons
import com.demich.cps.ui.CPSReloadingButton
import com.demich.cps.ui.filter.FilterIconButton
import com.demich.cps.ui.filter.FilterState
import com.demich.cps.utils.LoadingStatus

@Composable
fun ContestsBottomBar(
    pager: ContestsPager,
    filterState: FilterState,
    anyPlatformEnabled: Boolean,
    loadingStatus: LoadingStatus?,
    onReloadClick: () -> Unit
) {
    if (anyPlatformEnabled) {
        FilterIconButton(filterState = filterState)
    }

    if (anyPlatformEnabled) {
        ContestsPageSwitchButton(
            contestsPage = pager.currentPage,
            onClick = {
                pager.currentPage = it
            }
        )
    }

    CPSReloadingButton(
        loadingStatus = loadingStatus,
        enabled = anyPlatformEnabled,
        onClick = onReloadClick
    )
}

@Composable
private fun ContestsPageSwitchButton(
    contestsPage: ContestsPage,
    onClick: (ContestsPage) -> Unit
) {
    CPSIconButton(
        icon = CPSIcons.Swap,
        onClick = {
            onClick(
                when (contestsPage) {
                    Finished -> RunningOrUpcoming
                    RunningOrUpcoming -> Finished
                }
            )
        }
    )
}