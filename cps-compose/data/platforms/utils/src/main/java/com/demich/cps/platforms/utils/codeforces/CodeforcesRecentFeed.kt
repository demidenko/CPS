package com.demich.cps.platforms.utils.codeforces

data class CodeforcesRecentFeed(
    val blogEntries: List<CodeforcesRecentFeedBlogEntry>,
    val comments: List<CodeforcesWebComment>
)

data class CodeforcesRecentFeedBlogEntry(
    override val id: Int,
    override val title: String,
    override val author: CodeforcesHandle,
    val isLowRated: Boolean
): CodeforcesWebBlogEntryHeader