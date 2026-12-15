package com.demich.cps.contests

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

@Stable
interface ContestsPager {
    var currentPage: ContestsPage
}

enum class ContestsPage {
    Finished, RunningOrUpcoming
}

@Composable
fun rememberContestsPager(): ContestsPager {
    val state = rememberSaveable {
        mutableStateOf(ContestsPage.RunningOrUpcoming)
    }
    return remember {
        object : ContestsPager {
            override var currentPage by state
        }
    }
}