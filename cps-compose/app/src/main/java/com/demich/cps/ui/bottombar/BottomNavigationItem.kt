package com.demich.cps.ui.bottombar

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.material.Icon
import androidx.compose.material.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import com.demich.cps.ui.theme.cpsColors


@Composable
internal fun CPSBottomNavigationItem(
    icon: ImageVector,
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    val fraction by animateFloatAsState(targetValue = if (isSelected) 1f else 0f)

    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = lerp(start = cpsColors.content, stop = cpsColors.accent, fraction),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .wrapContentSize()
            .size(lerp(start = 24.dp, stop = 28.dp, fraction = fraction))
    )
}