package com.demich.cps.contests

interface ContestsPager {
    var currentPage: ContestsPage
}

enum class ContestsPage {
    Finished, RunningOrUpcoming
}