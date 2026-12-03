package com.demich.cps.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier


fun interface SettingsContainerScope {
    @Composable
    fun append(
        modifier: Modifier,
        content: @Composable () -> Unit
    )
}
